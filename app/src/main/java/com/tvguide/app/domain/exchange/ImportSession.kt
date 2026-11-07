package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.Title

/** How a list is imported: MERGE adds the ticked new titles, REPLACE makes the list equal to the file. */
enum class ImportMode { MERGE, REPLACE }

/**
 * What importing one list would change, compared with the user's list now.
 * [newTitles] are in the file but not in the list, [removedTitles] are in the list but not in the file (a REPLACE
 * removes them), [alreadyHaveCount] titles are in both. [clashCount] is how many new titles are on the opposite
 * opinion list here (Liked <-> Disliked): importing them moves them, because a title cannot be both.
 */
data class ListPreview(
    val list: TransferList,
    val newTitles: List<Title>,
    val alreadyHaveCount: Int,
    val removedTitles: List<Title>,
    val clashCount: Int = 0,
) {
    /** Titles in the file for this list. */
    val fileTitleCount: Int get() = newTitles.size + alreadyHaveCount
}

/**
 * What importing one collection of the file would change. [existingId] is the collection with the same name on this
 * phone (ignoring letter case), or null when the collection is new. For a new collection every title is new.
 */
data class CollectionPreview(
    val name: String,
    val existingId: Long?,
    val newTitles: List<Title>,
    val alreadyHaveCount: Int,
    val removedTitles: List<Title>,
) {
    /** True when no collection of that name exists here yet. */
    val isNew: Boolean get() = existingId == null

    /** Titles in the file for this collection. */
    val fileTitleCount: Int get() = newTitles.size + alreadyHaveCount
}

/** The file compared with the user's lists and collections. Only lists and collections that have titles in the file are offered. */
data class ImportPreview(
    val lists: List<ListPreview>,
    val collections: List<CollectionPreview> = emptyList(),
) {
    /** True when every offered list and collection has nothing new to add. */
    val nothingNew: Boolean get() = lists.all { it.newTitles.isEmpty() } && collections.all { it.newTitles.isEmpty() }

    /** True when the file has no titles at all. */
    val isFileEmpty: Boolean get() = lists.isEmpty() && collections.isEmpty()

    companion object {
        /**
         * Compares [file] with [current] (the user's lists now) and [currentCollections]. Titles are matched by id,
         * collections by name ignoring letter case.
         */
        fun build(
            file: ListsFile,
            current: Map<TransferList, List<Title>>,
            currentCollections: List<TitleCollection> = emptyList(),
        ): ImportPreview {
            val previews = TransferList.entries.mapNotNull { list ->
                val fileTitles = file.lists[list].orEmpty()
                if (fileTitles.isEmpty()) return@mapNotNull null
                val currentTitles = current[list].orEmpty()
                val fileIds = fileTitles.map { it.id }.toSet()
                val currentIds = currentTitles.map { it.id }.toSet()
                val newTitles = fileTitles.filter { it.id !in currentIds }
                ListPreview(
                    list = list,
                    newTitles = newTitles,
                    alreadyHaveCount = fileTitles.count { it.id in currentIds },
                    removedTitles = currentTitles.filter { it.id !in fileIds },
                    clashCount = clashCount(list, newTitles, current),
                )
            }
            val collectionPreviews = file.collections.filter { it.titles.isNotEmpty() }.map { fileCollection ->
                val existing = currentCollections.firstOrNull { it.name.equals(fileCollection.name, ignoreCase = true) }
                val currentTitles = existing?.titles.orEmpty()
                val currentIds = currentTitles.map { it.id }.toSet()
                val fileIds = fileCollection.titles.map { it.id }.toSet()
                CollectionPreview(
                    name = fileCollection.name,
                    existingId = existing?.id,
                    newTitles = fileCollection.titles.filter { it.id !in currentIds },
                    alreadyHaveCount = fileCollection.titles.count { it.id in currentIds },
                    removedTitles = currentTitles.filter { it.id !in fileIds },
                )
            }
            return ImportPreview(previews, collectionPreviews)
        }

        /** New Liked titles that are Disliked here, and the other way round. Watch later has no clash. */
        private fun clashCount(list: TransferList, newTitles: List<Title>, current: Map<TransferList, List<Title>>): Int {
            val opposite = when (list) {
                TransferList.LIKED -> TransferList.DISLIKED
                TransferList.DISLIKED -> TransferList.LIKED
                TransferList.WATCH_LATER -> return 0
            }
            val oppositeIds = current[opposite].orEmpty().map { it.id }.toSet()
            return newTitles.count { it.id in oppositeIds }
        }
    }
}

/** What to do with one list or collection: its [mode] and, for MERGE, the ids of the new titles the user left ticked. */
data class ListImportAction(val mode: ImportMode, val tickedIds: Set<String>)

/**
 * The final choices handed to [ListsTransfer.import]. Lists that are switched off are not in it. [collections] is keyed
 * by the collection name exactly as the file has it (already trimmed by the file reader).
 */
data class ImportRequest(
    val actions: Map<TransferList, ListImportAction>,
    val collections: Map<String, ListImportAction> = emptyMap(),
)

/**
 * The state of the Import sheet: for each list and each collection a switch, Merge | Replace, and the ticked new
 * titles. Immutable: every change returns a new session.
 */
data class ImportSession(
    val preview: ImportPreview,
    private val enabled: Map<TransferList, Boolean>,
    private val modes: Map<TransferList, ImportMode>,
    private val ticked: Map<TransferList, Set<String>>,
    private val collectionEnabled: Map<String, Boolean> = emptyMap(),
    private val collectionModes: Map<String, ImportMode> = emptyMap(),
    private val collectionTicked: Map<String, Set<String>> = emptyMap(),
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

    // --- collections (name = the collection name of the file, as in the preview) ---

    /** True when the collection is switched on. */
    fun isCollectionEnabled(name: String): Boolean = collectionEnabled[name] == true

    /** The chosen mode of a collection. A new collection has no Replace, so it is always MERGE. */
    fun collectionModeOf(name: String): ImportMode =
        if (collectionPreview(name)?.isNew != false) ImportMode.MERGE else collectionModes[name] ?: ImportMode.MERGE

    /** True when the new title [id] is ticked in the collection. */
    fun isCollectionTitleTicked(name: String, id: String): Boolean = id in collectionTicked[name].orEmpty()

    /** Number of new titles ticked in the collection. */
    fun collectionTickedCount(name: String): Int = collectionTicked[name].orEmpty().size

    /** Switches one collection on or off. Unknown names are ignored. */
    fun setCollectionEnabled(name: String, on: Boolean): ImportSession =
        if (collectionPreview(name) == null) this else copy(collectionEnabled = collectionEnabled + (name to on))

    /** Chooses Merge or Replace. Ignored for new and unknown collections. */
    fun setCollectionMode(name: String, mode: ImportMode): ImportSession =
        if (collectionPreview(name)?.isNew != false) this else copy(collectionModes = collectionModes + (name to mode))

    /** Ticks or unticks a new title of a collection. Ids that are not new titles of it are ignored. */
    fun toggleCollectionTitle(name: String, id: String): ImportSession {
        val preview = collectionPreview(name) ?: return this
        if (preview.newTitles.none { it.id == id }) return this
        val now = collectionTicked[name].orEmpty()
        return copy(collectionTicked = collectionTicked + (name to if (id in now) now - id else now + id))
    }

    /** Ticks every new title of a collection. */
    fun selectAllCollectionTitles(name: String): ImportSession {
        val preview = collectionPreview(name) ?: return this
        return copy(collectionTicked = collectionTicked + (name to preview.newTitles.map { it.id }.toSet()))
    }

    /** Unticks every new title of a collection. */
    fun selectNoCollectionTitles(name: String): ImportSession =
        if (collectionPreview(name) == null) this else copy(collectionTicked = collectionTicked + (name to emptySet()))

    /** State of the single "Collections" parent switch. */
    val collectionsState: TickState
        get() {
            val names = preview.collections.map { it.name }
            val on = names.count { isCollectionEnabled(it) }
            return when {
                on == 0 -> TickState.NONE
                on == names.size -> TickState.ALL
                else -> TickState.SOME
            }
        }

    /** The parent switch: all on becomes all off; anything else becomes all on. */
    fun toggleAllCollections(): ImportSession {
        val target = collectionsState != TickState.ALL
        return copy(collectionEnabled = preview.collections.associate { it.name to target })
    }

    // --- totals ---

    /** Titles that would be added over all switched-on lists and collections (MERGE: the ticked ones; REPLACE: all new ones). */
    val addCount: Int
        get() = activeLists().sumOf { if (modeOf(it.list) == ImportMode.MERGE) tickedCount(it.list) else it.newTitles.size } +
            activeCollections().sumOf { if (collectionModeOf(it.name) == ImportMode.MERGE) collectionTickedCount(it.name) else it.newTitles.size }

    /** Titles that would be removed: only REPLACE removes, and only titles that are not in the file. */
    val removeCount: Int
        get() = activeLists().filter { modeOf(it.list) == ImportMode.REPLACE }.sumOf { it.removedTitles.size } +
            activeCollections().filter { collectionModeOf(it.name) == ImportMode.REPLACE }.sumOf { it.removedTitles.size }

    /** Collections that would be created: switched on, new, and with at least one ticked title. */
    val createdCount: Int get() = activeCollections().count { it.isNew && collectionTickedCount(it.name) > 0 }

    /** True when the confirm button can do something. */
    val canConfirm: Boolean get() = addCount + removeCount > 0

    /** The choices for [ListsTransfer.import]: only switched-on lists and collections. */
    fun toRequest(): ImportRequest = ImportRequest(
        actions = activeLists().associate { it.list to ListImportAction(modeOf(it.list), ticked[it.list].orEmpty()) },
        collections = activeCollections().associate {
            it.name to ListImportAction(collectionModeOf(it.name), collectionTicked[it.name].orEmpty())
        },
    )

    private fun activeLists(): List<ListPreview> = preview.lists.filter { isEnabled(it.list) }

    private fun activeCollections(): List<CollectionPreview> = preview.collections.filter { isCollectionEnabled(it.name) }

    private fun collectionPreview(name: String): CollectionPreview? = preview.collections.firstOrNull { it.name == name }

    private fun newIds(list: TransferList): List<String> =
        preview.lists.firstOrNull { it.list == list }?.newTitles?.map { it.id }.orEmpty()

    companion object {
        /** Everything offered switched on, in MERGE mode, all new titles ticked. */
        fun start(preview: ImportPreview): ImportSession = ImportSession(
            preview = preview,
            enabled = preview.lists.associate { it.list to true },
            modes = preview.lists.associate { it.list to ImportMode.MERGE },
            ticked = preview.lists.associate { it.list to it.newTitles.map { title -> title.id }.toSet() },
            collectionEnabled = preview.collections.associate { it.name to true },
            collectionModes = preview.collections.associate { it.name to ImportMode.MERGE },
            collectionTicked = preview.collections.associate { it.name to it.newTitles.map { title -> title.id }.toSet() },
        )
    }
}
