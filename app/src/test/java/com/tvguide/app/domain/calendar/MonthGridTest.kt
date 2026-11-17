package com.tvguide.app.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * The month grid: whole weeks, Monday first by default, blank (null) cells before the 1st and after the last day.
 * Dates checked against a real calendar: 1 Nov 2026 is a Sunday, 1 Feb 2027 a Monday, 1 Feb 2028 a Tuesday.
 */
class MonthGridTest {
    private fun cells(month: YearMonth, first: DayOfWeek = DayOfWeek.MONDAY) = MonthGrid.cells(month, first)

    @Test
    fun `a month starting on Sunday has six blank cells before the 1st when weeks start on Monday`() {
        val cells = cells(YearMonth.of(2026, 11))
        assertEquals(List(6) { null }, cells.take(6))
        assertEquals(LocalDate.of(2026, 11, 1), cells[6])
    }

    @Test
    fun `the same month with Sunday first has no blank cells before the 1st`() {
        val cells = cells(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 11, 1), cells.first())
    }

    @Test
    fun `November 2026 needs six rows of seven and ends with blanks after the 30th`() {
        val cells = cells(YearMonth.of(2026, 11))
        assertEquals(42, cells.size)
        assertEquals(LocalDate.of(2026, 11, 30), cells[35])
        assertTrue(cells.drop(36).all { it == null })
    }

    @Test
    fun `a 28 day February starting on Monday is exactly four full rows with no blanks`() {
        val cells = cells(YearMonth.of(2027, 2))
        assertEquals(28, cells.size)
        assertTrue(cells.none { it == null })
    }

    @Test
    fun `leap year February has a 29th and it lands on a Tuesday in the fifth row`() {
        val cells = cells(YearMonth.of(2028, 2))
        assertEquals(35, cells.size)
        assertEquals(LocalDate.of(2028, 2, 29), cells.filterNotNull().last())
        assertEquals(LocalDate.of(2028, 2, 29), cells[4 * 7 + 1]) // row 5, second column (Tuesday)
        assertNull(cells[0])
    }

    @Test
    fun `non leap February stops at the 28th`() {
        assertEquals(LocalDate.of(2027, 2, 28), cells(YearMonth.of(2027, 2)).filterNotNull().last())
    }

    @Test
    fun `every month has all its days once, in order, and a size that is a whole number of weeks`() {
        for (month in 1..12) {
            val ym = YearMonth.of(2026, month)
            val days = cells(ym).filterNotNull()
            assertEquals(ym.lengthOfMonth(), days.size)
            assertEquals(days.sorted(), days)
            assertEquals(0, cells(ym).size % 7)
        }
    }

    @Test
    fun `column headings start with Monday by default`() {
        assertEquals(DayOfWeek.MONDAY, MonthGrid.DEFAULT_FIRST_DAY)
    }
}
