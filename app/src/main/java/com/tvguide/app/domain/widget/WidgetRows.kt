package com.tvguide.app.domain.widget

/** How many rows fit and whether the "+N more" line is shown. */
data class RowLayout(val rows: Int, val showMore: Boolean)

/** Pure rule for the row count of a widget of a given height. Text never shrinks; fewer rows are shown instead. */
object WidgetRows {
    // Sizes of what TvGuideWidget draws. They are shared constants so the drawing and the row count cannot drift apart.

    /** Padding around the whole widget. */
    const val OUTER_PADDING_DP = 8

    /** Padding above and below the header text. */
    const val HEADER_PADDING_DP = 4

    /** One header text line (13sp text with its line spacing). The header may wrap to two lines. */
    const val HEADER_LINE_DP = 17

    /** Header at its tallest: two lines, its own padding and the outer padding top and bottom. */
    const val HEADER_DP = 2 * OUTER_PADDING_DP + 2 * HEADER_PADDING_DP + 2 * HEADER_LINE_DP

    /** Height of the poster in a row. */
    const val POSTER_HEIGHT_DP = 54

    /** Padding above and below a row's content. */
    const val ROW_PADDING_DP = 6

    /** One title text line (14sp text with its line spacing). A title may wrap to two lines (and is never cut). */
    const val TITLE_LINE_DP = 18

    /** Space between the title and the chip. */
    const val TITLE_CHIP_GAP_DP = 4

    /** The chip (11sp text plus its padding). */
    const val CHIP_HEIGHT_DP = 20

    /** Title (two lines), gap and chip: taller than the poster, so the text decides the row height. */
    private const val TEXT_BLOCK_DP = 2 * TITLE_LINE_DP + TITLE_CHIP_GAP_DP + CHIP_HEIGHT_DP

    /** One row at its tallest: the text block plus its padding. */
    const val ROW_DP = TEXT_BLOCK_DP + 2 * ROW_PADDING_DP

    /** The "+N more" line. */
    const val MORE_DP = 24

    /**
     * Rows for a widget [heightDp] tall with [totalItems] titles. Rows have priority: as many as fit without the
     * "+N more" line (at least 1, at most [WidgetContent.MAX_ITEMS], never more than [totalItems]). The line is shown
     * only when titles remain AND the height left after the rows still fits it. Text never shrinks; rows are dropped.
     */
    fun rowsFor(heightDp: Int, totalItems: Int): RowLayout {
        if (totalItems <= 0) return RowLayout(0, false)
        val fitting = ((heightDp - HEADER_DP) / ROW_DP).coerceIn(1, WidgetContent.MAX_ITEMS)
        val rows = fitting.coerceAtMost(totalItems)
        val leftoverDp = heightDp - HEADER_DP - rows * ROW_DP
        return RowLayout(rows, showMore = totalItems > rows && leftoverDp >= MORE_DP)
    }
}
