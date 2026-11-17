package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.movie
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What the per-row "add to calendar" button hands to the calendar app: the same wording as the .ics events. */
class CalendarEventDataTest {
    private val silo = title("tt-silo", "Silo", service = Service.APPLE_TV_PLUS)

    @Test
    fun `an episode gives the title, description and the all day span of its air date`() {
        val release = ReleaseCalendar.releases(
            listOf(CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 12, 31))))), TitleKind.TV,
        ).single()
        val data = CalendarEventData.of(release)
        assertEquals("Silo - S3E1", data.title)
        assertEquals("Season 3, Episode 1 - Apple TV+", data.description) // plain text: no .ics escaping here
        assertEquals(LocalDate.of(2026, 12, 31), data.firstDay)
        assertEquals(LocalDate.of(2027, 1, 1), data.dayAfterLast)
        assertTrue(data.isAllDay)
    }

    @Test
    fun `a movie gives just its name and the Movie description`() {
        val release = ReleaseCalendar.releases(
            listOf(CalendarSource(movie("tt-dune", "Dune: Part Three", releasedOn = "2026-11-26"), true)), TitleKind.MOVIE,
        ).single()
        val data = CalendarEventData.of(release)
        assertEquals("Dune: Part Three", data.title)
        assertEquals("Movie - Streaming service", data.description)
        assertEquals(LocalDate.of(2026, 11, 26), data.firstDay)
    }

    @Test
    fun `the event text of the file and of the insert button agree`() {
        val release = ReleaseCalendar.releases(
            listOf(CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 21))))), TitleKind.TV,
        ).single()
        val file = IcsWriter.write(listOf(release), java.time.Instant.parse("2026-11-17T10:00:00Z"))
        assertTrue(file.contains("SUMMARY:" + CalendarEventData.of(release).title))
    }
}
