package com.tvguide.app.domain.exchange

/**
 * Which lists are ticked on the Export card. [counts] is the number of titles in each list; an empty list cannot
 * be ticked (it is shown as "Empty - nothing to export").
 */
data class ExportSelection(
    private val counts: Map<TransferList, Int>,
    private val ticked: Set<TransferList>,
) {
    /** Number of titles in [list]. */
    fun countOf(list: TransferList): Int = counts[list] ?: 0

    /** True when [list] has titles, so it can be ticked. */
    fun canTick(list: TransferList): Boolean = countOf(list) > 0

    /** True when [list] is ticked. */
    fun isTicked(list: TransferList): Boolean = list in ticked

    /** The ticked lists, always in the same order. */
    val tickedLists: List<TransferList> get() = TransferList.entries.filter { it in ticked }

    /** Titles in all ticked lists, shown on the button ("Export 17 titles and share"). */
    val selectedCount: Int get() = tickedLists.sumOf { countOf(it) }

    /** False when nothing is ticked or there are no titles. */
    val canExport: Boolean get() = selectedCount > 0

    /** Ticks or unticks [list]. An empty list stays as it is. */
    fun toggle(list: TransferList): ExportSelection = when {
        !canTick(list) -> this
        isTicked(list) -> copy(ticked = ticked - list)
        else -> copy(ticked = ticked + list)
    }

    companion object {
        /** Every list that has titles starts ticked. */
        fun initial(counts: Map<TransferList, Int>): ExportSelection =
            ExportSelection(counts, TransferList.entries.filter { (counts[it] ?: 0) > 0 }.toSet())
    }
}
