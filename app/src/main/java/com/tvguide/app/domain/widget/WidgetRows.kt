package com.tvguide.app.domain.widget

/** How many rows fit and whether the "+N more" line is shown. */
data class RowLayout(val rows: Int, val showMore: Boolean)

/** Pure rule for the row count of a widget of a given height. Text never shrinks; fewer rows are shown instead. */
object WidgetRows {
    /** Header (up to two lines) plus the widget padding. */
    const val HEADER_DP = 48

    /** One row: 54dp poster plus its vertical padding. */
    const val ROW_DP = 66

    /** The "+N more" line. */
    const val MORE_DP = 24

    /** Rows for a widget [heightDp] tall with [totalItems] titles: at least 1 (when there are titles), at most [WidgetContent.MAX_ITEMS]. */
    fun rowsFor(heightDp: Int, totalItems: Int): RowLayout = RowLayout(0, false) // stub: red-first
}
