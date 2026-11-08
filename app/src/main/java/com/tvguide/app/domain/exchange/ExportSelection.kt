package com.tvguide.app.domain.exchange

/**
 * What is ticked on the Export card: the lists and the collections. [counts] is the number of titles in each list and
 * [collectionCounts] the number in each collection (by id). An empty list or collection cannot be ticked.
 */
data class ExportSelection(
    private val counts: Map<TransferList, Int>,
    private val ticked: Set<TransferList>,
    private val collectionCounts: Map<Long, Int> = emptyMap(),
    private val tickedCollections: Set<Long> = emptySet(),
) {
    /** Number of titles in [list]. */
    fun countOf(list: TransferList): Int = counts[list] ?: 0

    /** True when [list] has titles, so it can be ticked. */
    fun canTick(list: TransferList): Boolean = countOf(list) > 0

    /** True when [list] is ticked. */
    fun isTicked(list: TransferList): Boolean = list in ticked

    /** The ticked lists, always in the same order. */
    val tickedLists: List<TransferList> get() = TransferList.entries.filter { it in ticked }

    /** Number of ticked lists (for the "3 lists and 2 collections selected" line). */
    val tickedListCount: Int get() = tickedLists.size

    /** Titles in all ticked lists and collections, shown on the button. */
    val selectedCount: Int
        get() = tickedLists.sumOf { countOf(it) } + tickedCollectionIds.sumOf { collectionCounts[it] ?: 0 }

    /** False when nothing is ticked or there are no titles. */
    val canExport: Boolean get() = selectedCount > 0

    /** Ticks or unticks [list]. An empty list stays as it is. */
    fun toggle(list: TransferList): ExportSelection = when {
        !canTick(list) -> this
        isTicked(list) -> copy(ticked = ticked - list)
        else -> copy(ticked = ticked + list)
    }

    // --- collections ---

    /** True when the collection has titles, so it can be ticked. */
    fun canTickCollection(id: Long): Boolean = (collectionCounts[id] ?: 0) > 0

    /** True when the collection is ticked. */
    fun isCollectionTicked(id: Long): Boolean = id in tickedCollections

    /** Ids of the ticked collections, in ascending order. */
    val tickedCollectionIds: List<Long> get() = tickedCollections.sorted()

    /** The ids of all collections that can be ticked (they have titles). */
    private val tickableCollections: Set<Long> get() = collectionCounts.filterValues { it > 0 }.keys

    /** State of the single "Collections" parent row. Without tickable collections it is NONE. */
    val collectionsState: TickState
        get() {
            val tickable = tickableCollections
            val on = tickedCollections.count { it in tickable }
            return when {
                on == 0 -> TickState.NONE
                on == tickable.size -> TickState.ALL
                else -> TickState.SOME
            }
        }

    /** Ticks or unticks one collection. Empty and unknown collections stay as they are. */
    fun toggleCollection(id: Long): ExportSelection = when {
        !canTickCollection(id) -> this
        isCollectionTicked(id) -> copy(tickedCollections = tickedCollections - id)
        else -> copy(tickedCollections = tickedCollections + id)
    }

    /** The parent row: everything ticked becomes unticked; anything else becomes fully ticked. */
    fun toggleAllCollections(): ExportSelection = when {
        tickableCollections.isEmpty() -> this
        collectionsState == TickState.ALL -> copy(tickedCollections = emptySet())
        else -> copy(tickedCollections = tickableCollections)
    }

    /**
     * The same selection after the numbers changed: what the user switched off stays off, everything new that has
     * titles starts ticked.
     */
    fun refreshedWith(newCounts: Map<TransferList, Int>, newCollectionCounts: Map<Long, Int>): ExportSelection {
        val fresh = initial(newCounts, newCollectionCounts)
        val keptOffLists = TransferList.entries.filter { canTick(it) && !isTicked(it) }
        val keptOffCollections = collectionCounts.keys.filter { canTickCollection(it) && !isCollectionTicked(it) }
        val withLists = keptOffLists.fold(fresh) { selection, list -> if (selection.isTicked(list)) selection.toggle(list) else selection }
        return keptOffCollections.fold(withLists) { selection, id ->
            if (selection.isCollectionTicked(id)) selection.toggleCollection(id) else selection
        }
    }

    companion object {
        /** Every list and collection that has titles starts ticked. */
        fun initial(counts: Map<TransferList, Int>, collectionCounts: Map<Long, Int> = emptyMap()): ExportSelection =
            ExportSelection(
                counts = counts,
                ticked = TransferList.entries.filter { (counts[it] ?: 0) > 0 }.toSet(),
                collectionCounts = collectionCounts,
                tickedCollections = collectionCounts.filterValues { it > 0 }.keys,
            )
    }
}
