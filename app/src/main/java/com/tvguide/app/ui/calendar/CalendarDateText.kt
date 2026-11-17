package com.tvguide.app.ui.calendar

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Date words of the calendar. Always English, like the rest of the app, whatever language the phone uses. */
internal object CalendarDateText {
    private val MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val MONTH_NAME = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
    private val DAY_LONG = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val DAY_SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    /** "November 2026". */
    fun monthTitle(month: YearMonth): String = MONTH_TITLE.format(month)

    /** "November". */
    fun monthName(month: YearMonth): String = MONTH_NAME.format(month)

    /** "Sat 21 Nov 2026". */
    fun dayLong(date: LocalDate): String = DAY_LONG.format(date)

    /** "Sat 21 Nov". */
    fun dayShort(date: LocalDate): String = DAY_SHORT.format(date)
}
