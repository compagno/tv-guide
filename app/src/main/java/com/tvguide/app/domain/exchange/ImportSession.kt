package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Title

/** How a list is imported: MERGE adds the ticked new titles, REPLACE makes the list equal to the file. */
enum class ImportMode { MERGE, REPLACE }

/**
 * What importing one list would change, compared with the user's list now.
 * [newTitles] are in the file but not in the list, [removedTitles] are in the list but not in the file (a REPLACE
 * removes them), [alreadyHaveCount] titles are in both.
 */
data class ListPreview(
    val list: TransferList,
    val newTitles: List<Title>,
    val alreadyHaveCount: Int,
    val removedTitles: List<Title>,
) {
    /** Titles in the file for this list. */
    val fileTitleCount: Int get() = newTitles.size + alreadyHaveCount
}

/** The file compared with the user's lists. Only lists that have titles in the file are offered. */
data class ImportPreview(val lists: List<ListPreview>) {
    /** True when every offered list has nothing new to add. */
    val nothingNew: Boolean get() = lists.all { it.newTitles.isEmpty() }

    /** True when the file has no titles at all. */
    val isFileEmpty: Boolean get() = lists.isEmpty()

    companion object {
        /** Compares [file] with [current] (the user's lists now). Titles are matched by id, never by name. */
        fun build(file: ListsFile, current: Map<TransferList, List<Title>>): ImportPreview {
            val previews = TransferList.entries.mapNotNull { list ->
                val fileTitles = file.lists[list].orEmpty()
                if (fileTitles.isEmpty()) return@mapNotNull null
                val currentTitles = current[list].orEmpty()
                val fileIds = fileTitles.map { it.id }.toSet()
                val currentIds = currentTitles.map { it.id }.toSet()
                ListPreview(
                    list = list,
                    newTitles = fileTitles.filter { it.id !in currentIds },
                    alreadyHaveCount = fileTitles.count { it.id in currentIds },
                    removedTitles = currentTitles.filter { it.id !in fileIds },
                )
            }
            return ImportPreview(previews)
        }
    }
}

/** What to do with one list: its [mode] and, for MERGE, the ids of the new titles the user left ticked. */
data class ListImportAction(val mode: ImportMode, val tickedIds: Set<String>)

/** The final choices handed to [ListsTransfer.import]. Lists that are switched off are not in it. */
data class ImportRequest(val actions: Map<TransferList, ListImportAction>)

/**
 * The state of the Import sheet: for each list a switch, Merge | Replace, and the ticked new titles.
 * Immutable: every change returns a new session.
 */
data class ImportSession(
    val preview: ImportPreview,
    private val enabled: Map<TransferList, Boolean>,
    private val modes: Map<TransferList, ImportMode>,
    private val ticked: Map<TransferList, Set<String>>,
) {
    /** True when [list] is switched on. */
    fun isEnabled(list: TransferList): Boolean = enabled[list] == true

    /** The chosen mode of [list] (MERGE until changed). */
    fun modeOf(list: TransferList): ImportMode = modes[list] ?: ImportMode.MERGE

    /** True when the new title [id] is ticked in [list]. */
    fun isTicked(list: TransferList, id: String): Boolean = id in ticked[list].orEmpty()

    /** Number of new titles ticked in [list]. */
    fun tickedCount(list: TransferList): Int = ticked[list].orEmpty().size

    fun setEnabled(list: TransferList, on: Boolean): ImportSession = copy(enabled = enabled + (list to on))

    fun setMode(list: TransferList, mode: ImportMode): ImportSession = copy(modes = modes + (list to mode))

    /** Ticks or unticks a new title. Ids that are not new titles of [list] are ignored. */
    fun toggleTitle(list: TransferList, id: String): ImportSession {
        if (newIds(list).none { it == id }) return this
        val now = ticked[list].orEmpty()
        return copy(ticked = ticked + (list to if (id in now) now - id else now + id))
    }

    fun selectAll(list: TransferList): ImportSession = copy(ticked = ticked + (list to newIds(list).toSet()))

    fun selectNone(list: TransferList): ImportSession = copy(ticked = ticked + (list to emptySet()))

    /** Titles that would be added over all switched-on lists (MERGE: the ticked ones; REPLACE: all new ones). */
    val addCount: Int get() = activeLists().sumOf { if (modeOf(it.list) == ImportMode.MERGE) tickedCount(it.list) else it.newTitles.size }

    /** Titles that would be removed: only REPLACE removes, and only titles that are not in the file. */
    val removeCount: Int get() = activeLists().filter { modeOf(it.list) == ImportMode.REPLACE }.sumOf { it.removedTitles.size }

    /** True when the confirm button can do something. */
    val canConfirm: Boolean get() = addCount + removeCount > 0

    /** The choices for [ListsTransfer.import]: only switched-on lists. */
    fun toRequest(): ImportRequest = ImportRequest(
        activeLists().associate { it.list to ListImportAction(modeOf(it.list), ticked[it.list].orEmpty()) },
    )

    private fun activeLists(): List<ListPreview> = preview.lists.filter { isEnabled(it.list) }

    private fun newIds(list: TransferList): List<String> =
        preview.lists.firstOrNull { it.list == list }?.newTitles?.map { it.id }.orEmpty()

    companion object {
        /** Every offered list switched on, in MERGE mode, all new titles ticked. */
        fun start(preview: ImportPreview): ImportSession = ImportSession(
            preview = preview,
            enabled = preview.lists.associate { it.list to true },
            modes = preview.lists.associate { it.list to ImportMode.MERGE },
            ticked = preview.lists.associate { it.list to it.newTitles.map { title -> title.id }.toSet() },
        )
    }
}
