package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterEntry
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * What is needed to put the lists back as they were before an import. Only the stores the import touched are kept
 * (null = untouched), so undoing a Watch later import never changes Liked or Disliked.
 */
data class ImportUndo(
    val tasteBefore: List<TasteEntry>?,
    val watchLaterBefore: List<WatchLaterEntry>?,
)

/** What an import did: how many titles were added and removed (for the result screen), and how to undo it. */
data class ImportOutcome(val addedCount: Int, val removedCount: Int, val undo: ImportUndo)

/**
 * Reads the Liked and Watch later lists for export and writes imported titles through the normal repositories,
 * so the rules stay the same (a title is never Liked and Disliked at once). Disliked is never exported or replaced.
 */
class ListsTransfer(
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val clock: Clock,
) {
    /** Both lists, newest first, TV shows and movies together. */
    suspend fun currentLists(): Map<TransferList, List<Title>> = mapOf(
        TransferList.LIKED to likedEntries().map { it.title },
        TransferList.WATCH_LATER to watchLaterEntries().map { it.title },
    )

    /** Number of titles in each list, for the Export card. */
    suspend fun counts(): Map<TransferList, Int> = currentLists().mapValues { it.value.size }

    /** The file for the ticked lists. A ticked list that is empty now is left out. */
    suspend fun buildFile(selection: ExportSelection): ListsFile {
        val lists = currentLists().filterKeys { selection.isTicked(it) }.filterValues { it.isNotEmpty() }
        return ListsFile(ListsFile.CURRENT_VERSION, lists, exportedAt = clock.instant())
    }

    /** Applies [request] using [file]. Returns the counts and an [ImportUndo]. */
    suspend fun import(file: ListsFile, request: ImportRequest): ImportOutcome {
        val undo = ImportUndo(
            tasteBefore = if (TransferList.LIKED in request.actions) taste.snapshot() else null,
            watchLaterBefore = if (TransferList.WATCH_LATER in request.actions) watchLater.snapshot() else null,
        )
        var added = 0
        var removed = 0
        request.actions.forEach { (list, action) ->
            val result = importList(list, file.lists[list].orEmpty(), action)
            added += result.first
            removed += result.second
        }
        return ImportOutcome(added, removed, undo)
    }

    /** Puts the lists back as they were before the import. Safe to call twice. */
    suspend fun undo(undo: ImportUndo) {
        undo.tasteBefore?.let { taste.restore(it) }
        undo.watchLaterBefore?.let { watchLater.restore(it) }
    }

    /** Imports one list. Returns (added, removed). */
    private suspend fun importList(list: TransferList, fileTitles: List<Title>, action: ListImportAction): Pair<Int, Int> {
        val current = currentEntries(list)
        val currentIds = current.map { it.title.id }.toSet()
        val fileIds = fileTitles.map { it.id }.toSet()

        val toWrite: List<Title>
        var removedIds = emptyList<String>()
        when (action.mode) {
            ImportMode.MERGE -> toWrite = fileTitles.filter { it.id in action.tickedIds && it.id !in currentIds }
            ImportMode.REPLACE -> {
                toWrite = fileTitles
                removedIds = current.map { it.title.id }.filter { it !in fileIds }
            }
        }
        val times = newestFirstTimes(toWrite.size, newestExisting = current.maxOfOrNull { it.addedAt })
        val written = toWrite.zip(times)
        when (list) {
            TransferList.LIKED -> {
                taste.removeAll(removedIds)
                taste.saveAll(written.map { (title, time) -> TasteEntry(title, Taste.LIKED, time) })
            }
            TransferList.WATCH_LATER -> {
                watchLater.removeAll(removedIds)
                watchLater.saveAll(written.map { (title, time) -> WatchLaterEntry(title, time) })
            }
        }
        val addedCount = toWrite.count { it.id !in currentIds }
        return addedCount to removedIds.size
    }

    /**
     * Times for [count] titles that keep the file order (first = newest) and all sit above the newest existing entry,
     * so imported titles appear at the top of the list.
     */
    private fun newestFirstTimes(count: Int, newestExisting: Instant?): List<Instant> {
        val start = listOfNotNull(clock.instant(), newestExisting).max().plus(Duration.ofMillis(count.toLong()))
        return List(count) { index -> start.minusMillis(index.toLong()) }
    }

    private suspend fun likedEntries(): List<TasteEntry> =
        taste.snapshot().filter { it.taste == Taste.LIKED }.sortedByDescending { it.addedAt }

    private suspend fun watchLaterEntries(): List<WatchLaterEntry> = watchLater.snapshot().sortedByDescending { it.addedAt }

    /** (title, time added) of the current entries of [list]. */
    private suspend fun currentEntries(list: TransferList): List<TimedTitle> = when (list) {
        TransferList.LIKED -> likedEntries().map { TimedTitle(it.title, it.addedAt) }
        TransferList.WATCH_LATER -> watchLaterEntries().map { TimedTitle(it.title, it.addedAt) }
    }

    private data class TimedTitle(val title: Title, val addedAt: Instant)
}
