package com.tvguide.app.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Lays a month out as whole weeks for the calendar grid. */
object MonthGrid {
    /** Weeks start on Monday (owner's choice, as in the design). */
    val DEFAULT_FIRST_DAY: DayOfWeek = DayOfWeek.MONDAY

    private const val DAYS_IN_WEEK = 7

    /**
     * The cells of [month], row by row, [DAYS_IN_WEEK] per row. A null cell is blank: it lies before the 1st or after the
     * last day. The list always holds a whole number of weeks.
     */
    fun cells(month: YearMonth, firstDayOfWeek: DayOfWeek = DEFAULT_FIRST_DAY): List<LocalDate?> {
        val blanksBefore = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + DAYS_IN_WEEK) % DAYS_IN_WEEK
        val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
        val blanksAfter = (DAYS_IN_WEEK - (blanksBefore + days.size) % DAYS_IN_WEEK) % DAYS_IN_WEEK
        return List(blanksBefore) { null } + days + List(blanksAfter) { null }
    }
}
