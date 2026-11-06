package com.tvguide.app.domain.detail

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * Dates on the detail tiles now include the year (approved design, part 9):
 * Last aired "d MMM yyyy" (12 Mar 2026), Coming soon "EEE d MMM yyyy" (Sat 14 Nov 2026).
 * A [LocalDate] has no time zone, so these tests cannot be hit by "today" or by the zone. The device language is
 * switched to German for the whole class to prove the text is always English, like the rest of the app.
 */
class EpisodeDateTextTest {
    private lateinit var originalLocale: Locale

    @Before
    fun useGermanDevice() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `last aired has day, short month and year without weekday`() {
        assertEquals("12 Mar 2026", EpisodeDateText.lastAired(LocalDate.of(2026, 3, 12)))
    }

    @Test
    fun `coming soon also has the weekday`() {
        // 14 Nov 2026 is a Saturday (2 Nov 2026 is a Monday).
        assertEquals("Sat 14 Nov 2026", EpisodeDateText.comingSoon(LocalDate.of(2026, 11, 14)))
    }

    @Test
    fun `a single digit day has no leading zero`() {
        assertEquals("3 Nov 2026", EpisodeDateText.lastAired(LocalDate.of(2026, 11, 3)))
        assertEquals("Tue 3 Nov 2026", EpisodeDateText.comingSoon(LocalDate.of(2026, 11, 3)))
    }

    @Test
    fun `the year is shown even for last year and for a date far ahead`() {
        assertEquals("31 Dec 2025", EpisodeDateText.lastAired(LocalDate.of(2025, 12, 31)))
        assertEquals("Fri 1 Jan 2027", EpisodeDateText.comingSoon(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `a leap day is formatted`() {
        assertEquals("29 Feb 2028", EpisodeDateText.lastAired(LocalDate.of(2028, 2, 29)))
    }

    @Test
    fun `months are English short names whatever the device language is`() {
        assertEquals("5 Mar 2026", EpisodeDateText.lastAired(LocalDate.of(2026, 3, 5))) // German would say "Mär"
        assertEquals("Thu 8 Oct 2026", EpisodeDateText.comingSoon(LocalDate.of(2026, 10, 8))) // German: "Do", "Okt"
    }
}
