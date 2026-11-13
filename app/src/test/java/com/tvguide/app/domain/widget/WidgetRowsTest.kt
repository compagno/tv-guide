package com.tvguide.app.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Test

/** Row counts per widget height (dp). Numbers are written out so the rule is not re-computed in the test. */
class WidgetRowsTest {
    @Test
    fun `a 4x2 widget shows 2 rows`() = assertEquals(RowLayout(2, false), WidgetRows.rowsFor(184, totalItems = 2))

    @Test
    fun `a 4x4 widget shows 4 rows`() = assertEquals(RowLayout(4, false), WidgetRows.rowsFor(376, totalItems = 4))

    @Test
    fun `a 4x4 widget with more titles keeps 4 rows and shows the more line`() =
        assertEquals(RowLayout(4, true), WidgetRows.rowsFor(376, totalItems = 6))

    @Test
    fun `the more line takes space from the rows`() =
        assertEquals(RowLayout(1, true), WidgetRows.rowsFor(184, totalItems = 3))

    @Test
    fun `exactly enough height for 2 rows gives 2`() = assertEquals(2, WidgetRows.rowsFor(180, totalItems = 2).rows)

    @Test
    fun `one dp less than 2 rows gives 1`() = assertEquals(1, WidgetRows.rowsFor(179, totalItems = 2).rows)

    @Test
    fun `a very short widget still shows 1 row`() = assertEquals(1, WidgetRows.rowsFor(0, totalItems = 3).rows)

    @Test
    fun `a negative height still shows 1 row`() = assertEquals(1, WidgetRows.rowsFor(-20, totalItems = 3).rows)

    @Test
    fun `a huge widget never shows more than 10 rows`() = assertEquals(RowLayout(10, true), WidgetRows.rowsFor(3000, totalItems = 12))

    @Test
    fun `a huge widget with few titles shows only those`() = assertEquals(RowLayout(3, false), WidgetRows.rowsFor(3000, totalItems = 3))

    @Test
    fun `the row height is the poster plus its padding above and below`() = assertEquals(66, WidgetRows.ROW_DP)

    @Test
    fun `at most 10 rows so one Glance container never gets more than 10 children`() {
        val rows = (0..4000 step 7).maxOf { height -> WidgetRows.rowsFor(height, totalItems = 50).rows }
        assertEquals(10, rows)
    }

    @Test
    fun `no titles needs no rows and no more line`() = assertEquals(RowLayout(0, false), WidgetRows.rowsFor(376, totalItems = 0))
}
