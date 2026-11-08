package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.TitleCollection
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
 * What is needed to put everything back as it was before an import. Only the stores the import touched are kept
 * (null = untouched), so undoing a Watch later import never changes Liked or Disliked. Liked and Disliked share one
 * store ([tasteBefore]), so importing into either one keeps both.
 */
data class ImportUndo(
    val tasteBefore: List<TasteEntry>?,
    val watchLaterBefore: List<WatchLaterEntry>?,
    val collectionsBefore: List<TitleCollection>? = null,
)

/** What one collection did in an import, for the result sheet. */
data class CollectionImportResult(val name: String, val created: Boolean, val added: Int, val removed: Int)

/**
 * What an import did: how many titles were added and removed over all lists and collections (for the result screen),
 * what happened to each collection, and how to undo it.
 */
data class ImportOutcome(
    val addedCount: Int,
    val removedCount: Int,
    val undo: ImportUndo,
    val collections: List<CollectionImportResult> = emptyList(),
)

/**
 * Reads the lists and collections for export and writes imported titles through the normal repositories, so the
 * rules stay the same (a title is never Liked and Disliked at once; collection names stay unique).
 */
class ListsTransfer(
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val collections: CollectionRepository,
    private val clock: Clock,
) {
    /** The lists, newest first, TV shows and movies together. */
    suspend fun currentLists(): Map<TransferList, List<Title>> = mapOf(
        TransferList.LIKED to tasteEntries(Taste.LIKED).map { it.title },
        TransferList.WATCH_LATER to watchLaterEntries().map { it.title },
        TransferList.DISLIKED to tasteEntries(Taste.DISLIKED).map { it.title },
    )

    /** Number of titles in each list, for the Export card. */
    suspend fun counts(): Map<TransferList, Int> = currentLists().mapValues { it.value.size }

    /** The collections on this phone, newest created first. */
    suspend fun currentCollections(): List<TitleCollection> = collections.snapshot()

    /** Number of titles in each collection by id (empty ones included), for the Export card. */
    suspend fun collectionCounts(): Map<Long, Int> = currentCollections().associate { it.id to it.entries.size }

    /** The file for the ticked lists and collections. A ticked list or collection that is empty now is left out. */
    suspend fun buildFile(selection: ExportSelection): ListsFile {
        val lists = currentLists().filterKeys { selection.isTicked(it) }.filterValues { it.isNotEmpty() }
        val ticked = selection.tickedCollectionIds.toSet()
        return ListsFile(
            ListsFile.CURRENT_VERSION, lists, exportedAt = clock.instant(),
            collections = collectionFiles(currentCollections().filter { it.id in ticked }),
        )
    }

    /** A file with only collections, for quick share: the collection with [onlyId], or all of them when null. */
    suspend fun buildCollectionsFile(onlyId: Long?): ListsFile = ListsFile(
        ListsFile.CURRENT_VERSION, emptyMap(), exportedAt = clock.instant(),
        collections = collectionFiles(currentCollections().filter { onlyId == null || it.id == onlyId }),
    )

    private fun collectionFiles(from: List<TitleCollection>): List<CollectionFile> =
        from.filter { it.entries.isNotEmpty() }.map { CollectionFile(it.name, it.titles) }

    /** Applies [request] using [file]. Returns the counts and an [ImportUndo]. */
    suspend fun import(file: ListsFile, request: ImportRequest): ImportOutcome {
        val touchesTaste = TransferList.LIKED in request.actions || TransferList.DISLIKED in request.actions
        val undo = ImportUndo(
            tasteBefore = if (touchesTaste) taste.snapshot() else null,
            watchLaterBefore = if (TransferList.WATCH_LATER in request.actions) watchLater.snapshot() else null,
            collectionsBefore = if (request.collections.isNotEmpty()) collections.snapshot() else null,
        )
        var added = 0
        var removed = 0
        request.actions.forEach { (list, action) ->
            val result = importList(list, file.lists[list].orEmpty(), action)
            added += result.first
            removed += result.second
        }
        val collectionResults = file.collections.mapNotNull { fileCollection ->
            val action = request.collections[fileCollection.name] ?: return@mapNotNull null
            importCollection(fileCollection, action)
        }
        return ImportOutcome(
            addedCount = added + collectionResults.sumOf { it.added },
            removedCount = removed + collectionResults.sumOf { it.removed },
            undo = undo,
            collections = collectionResults,
        )
    }

    /** Puts everything back as it was before the import. Safe to call twice. */
    suspend fun undo(undo: ImportUndo) {
        undo.tasteBefore?.let { taste.restore(it) }
        undo.watchLaterBefore?.let { watchLater.restore(it) }
        undo.collectionsBefore?.let { collections.restore(it) }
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
            TransferList.LIKED, TransferList.DISLIKED -> {
                val opinion = if (list == TransferList.LIKED) Taste.LIKED else Taste.DISLIKED
                taste.removeAll(removedIds)
                taste.saveAll(written.map { (title, time) -> TasteEntry(title, opinion, time) })
            }
            TransferList.WATCH_LATER -> {
                watchLater.removeAll(removedIds)
                watchLater.saveAll(written.map { (title, time) -> WatchLaterEntry(title, time) })
            }
        }
        val addedCount = toWrite.count { it.id !in currentIds }
        return addedCount to removedIds.size
    }

    /** Imports one collection by name (ignoring letter case). Returns null when nothing happened. */
    private suspend fun importCollection(fileCollection: CollectionFile, action: ListImportAction): CollectionImportResult? {
        val existing = collections.snapshot().firstOrNull { it.name.equals(fileCollection.name, ignoreCase = true) }
        if (existing == null) {
            val ticked = fileCollection.titles.filter { it.id in action.tickedIds }
            if (ticked.isEmpty()) return null
            val saved = collections.create(fileCollection.name, ticked) as? CollectionResult.Saved ?: return null
            return CollectionImportResult(fileCollection.name, created = true, added = saved.collection.entries.size, removed = 0)
        }
        val insideIds = existing.entries.map { it.title.id }.toSet()
        val fileIds = fileCollection.titles.map { it.id }.toSet()
        val toAdd = when (action.mode) {
            ImportMode.MERGE -> fileCollection.titles.filter { it.id in action.tickedIds }
            ImportMode.REPLACE -> fileCollection.titles
        }
        val toRemove = if (action.mode == ImportMode.REPLACE) insideIds.filter { it !in fileIds } else emptyList()
        toRemove.forEach { collections.removeTitle(existing.id, it) }
        val addedCount = collections.addTitles(existing.id, toAdd)
        if (addedCount == 0 && toRemove.isEmpty()) return null
        return CollectionImportResult(fileCollection.name, created = false, added = addedCount, removed = toRemove.size)
    }

    /**
     * Times for [count] titles that keep the file order (first = newest) and all sit above the newest existing entry,
     * so imported titles appear at the top of the list.
     */
    private fun newestFirstTimes(count: Int, newestExisting: Instant?): List<Instant> {
        val start = listOfNotNull(clock.instant(), newestExisting).max().plus(Duration.ofMillis(count.toLong()))
        return List(count) { index -> start.minusMillis(index.toLong()) }
    }

    private suspend fun tasteEntries(opinion: Taste): List<TasteEntry> =
        taste.snapshot().filter { it.taste == opinion }.sortedByDescending { it.addedAt }

    private suspend fun watchLaterEntries(): List<WatchLaterEntry> = watchLater.snapshot().sortedByDescending { it.addedAt }

    /** (title, time added) of the current entries of [list]. */
    private suspend fun currentEntries(list: TransferList): List<TimedTitle> = when (list) {
        TransferList.LIKED -> tasteEntries(Taste.LIKED).map { TimedTitle(it.title, it.addedAt) }
        TransferList.DISLIKED -> tasteEntries(Taste.DISLIKED).map { TimedTitle(it.title, it.addedAt) }
        TransferList.WATCH_LATER -> watchLaterEntries().map { TimedTitle(it.title, it.addedAt) }
    }

    private data class TimedTitle(val title: Title, val addedAt: Instant)
}
