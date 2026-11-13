package com.tvguide.app.domain.widget

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** The short date on an UPCOMING chip: weekday, day, month, no year, always English. */
class WidgetDateTextTest {
    private val originalLocale = Locale.getDefault()

    @Before
    fun useGermanDevice() = Locale.setDefault(Locale.GERMANY)

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    @Test
    fun `a normal date has weekday, day and month`() {
        assertEquals("Sat 21 Nov", WidgetDateText.chip(LocalDate.of(2026, 11, 21)))
    }

    @Test
    fun `the text is English even when the device language is German`() {
        assertEquals("Tue 3 Mar", WidgetDateText.chip(LocalDate.of(2026, 3, 3)))
    }

    @Test
    fun `a single digit day has no leading zero`() {
        assertEquals("Fri 1 Jan", WidgetDateText.chip(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `the last day of the year keeps its own weekday and month`() {
        assertEquals("Thu 31 Dec", WidgetDateText.chip(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun `a leap day works`() {
        assertEquals("Tue 29 Feb", WidgetDateText.chip(LocalDate.of(2028, 2, 29)))
    }

    @Test
    fun `the year is never shown`() {
        assertEquals(false, WidgetDateText.chip(LocalDate.of(2031, 6, 9)).contains("2031"))
    }
}
