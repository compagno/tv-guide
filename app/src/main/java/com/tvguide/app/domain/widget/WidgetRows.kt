package com.tvguide.app.domain.widget

/** How many rows fit and whether the "+N more" line is shown. */
data class RowLayout(val rows: Int, val showMore: Boolean)

/** Pure rule for the row count of a widget of a given height. Text never shrinks; fewer rows are shown instead. */
object WidgetRows {
    /** Header (up to two lines) plus the widget padding. */
    const val HEADER_DP = 48

    /** Height of the poster in a row. The widget draws the poster with this size, so the row height follows it. */
    const val POSTER_HEIGHT_DP = 54

    /** Padding above and below a row's content. */
    const val ROW_PADDING_DP = 6

    /** One row: the poster plus its padding. */
    const val ROW_DP = POSTER_HEIGHT_DP + 2 * ROW_PADDING_DP

    /** The "+N more" line. */
    const val MORE_DP = 24

    /**
     * Rows for a widget [heightDp] tall with [totalItems] titles: at least 1 (when there are titles), at most
     * [WidgetContent.MAX_ITEMS]. When not everything fits, the "+N more" line takes its space from the rows.
     */
    fun rowsFor(heightDp: Int, totalItems: Int): RowLayout {
        if (totalItems <= 0) return RowLayout(0, false)
        val fitsWithoutMore = rowsThatFit(heightDp - HEADER_DP)
        if (totalItems <= WidgetContent.MAX_ITEMS && totalItems <= fitsWithoutMore) return RowLayout(totalItems, false)
        val fitsWithMore = rowsThatFit(heightDp - HEADER_DP - MORE_DP)
        return RowLayout(fitsWithMore.coerceAtMost(WidgetContent.MAX_ITEMS).coerceAtMost(totalItems), true)
    }

    private fun rowsThatFit(spaceDp: Int): Int = (spaceDp / ROW_DP).coerceAtLeast(1)
}
