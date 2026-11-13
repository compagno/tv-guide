package com.tvguide.app.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Row counts per widget height (dp). Numbers are written out so the rule is not re-computed in the test.
 * Real layout: header 58dp (2 lines), row 72dp (2-line title + chip), "+N more" line 24dp. Rows have priority:
 * the more line only appears when the height left after the rows still fits it.
 */
class WidgetRowsTest {
    @Test
    fun `the header covers two lines plus the paddings`() = assertEquals(58, WidgetRows.HEADER_DP)

    @Test
    fun `a row fits a two line title, the gap and the chip`() = assertEquals(72, WidgetRows.ROW_DP)

    @Test
    fun `a row is never lower than its poster with padding`() =
        assertTrue(WidgetRows.ROW_DP >= WidgetRows.POSTER_HEIGHT_DP + 2 * WidgetRows.ROW_PADDING_DP)

    @Test
    fun `a 150dp widget shows one row and no more line because the rest is too small`() =
        assertEquals(RowLayout(1, false), WidgetRows.rowsFor(150, totalItems = 3))

    @Test
    fun `a 184dp widget shows one row and the more line in the 54dp left over`() =
        assertEquals(RowLayout(1, true), WidgetRows.rowsFor(184, totalItems = 3))

    @Test
    fun `exactly enough height for 2 rows gives 2 rows and no more line`() =
        assertEquals(RowLayout(2, false), WidgetRows.rowsFor(202, totalItems = 3))

    @Test
    fun `one dp less than 2 rows gives 1 row`() = assertEquals(1, WidgetRows.rowsFor(201, totalItems = 3).rows)

    @Test
    fun `the more line appears when the height left after the rows fits it exactly`() =
        assertEquals(RowLayout(2, true), WidgetRows.rowsFor(226, totalItems = 3))

    @Test
    fun `one dp short of room for the more line leaves it out`() =
        assertEquals(RowLayout(2, false), WidgetRows.rowsFor(225, totalItems = 3))

    @Test
    fun `a 4x4 widget shows 4 rows and the more line when titles remain`() =
        assertEquals(RowLayout(4, true), WidgetRows.rowsFor(376, totalItems = 6))

    @Test
    fun `a 4x4 widget with exactly 4 titles shows 4 rows and no more line`() =
        assertEquals(RowLayout(4, false), WidgetRows.rowsFor(376, totalItems = 4))

    @Test
    fun `fewer titles than rows shows only those`() = assertEquals(RowLayout(2, false), WidgetRows.rowsFor(376, totalItems = 2))

    @Test
    fun `a very short widget still shows 1 row without the more line`() =
        assertEquals(RowLayout(1, false), WidgetRows.rowsFor(0, totalItems = 3))

    @Test
    fun `a negative height still shows 1 row`() = assertEquals(1, WidgetRows.rowsFor(-20, totalItems = 3).rows)

    @Test
    fun `a huge widget never shows more than 10 rows`() = assertEquals(RowLayout(10, true), WidgetRows.rowsFor(3000, totalItems = 12))

    @Test
    fun `a huge widget with few titles shows only those`() = assertEquals(RowLayout(3, false), WidgetRows.rowsFor(3000, totalItems = 3))

    @Test
    fun `at most 10 rows so one Glance container never gets more than 10 children`() {
        val rows = (0..4000 step 7).maxOf { height -> WidgetRows.rowsFor(height, totalItems = 50).rows }
        assertEquals(10, rows)
    }

    @Test
    fun `no titles needs no rows and no more line`() = assertEquals(RowLayout(0, false), WidgetRows.rowsFor(376, totalItems = 0))
}
