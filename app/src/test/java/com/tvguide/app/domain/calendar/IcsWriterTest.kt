package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.episodesOn
import com.tvguide.app.testutil.movie
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The .ics text (RFC 5545): all-day events, a stable UID per episode so importing the same file again updates the events,
 * no reminders (no VALARM), and no data provider named anywhere.
 */
class IcsWriterTest {
    private val stamp = Instant.parse("2026-11-17T10:00:00Z")
    private val silo = title("tt-silo", "Silo", service = Service.APPLE_TV_PLUS)

    private fun releases(vararg sources: CalendarSource) = ReleaseCalendar.releases(sources.toList(), TitleKind.TV)
    private fun siloSeason3() = releases(CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 21)), Episode(3, 2, LocalDate.of(2026, 12, 3)))))
    private fun lines(text: String) = text.split("\r\n")

    @Test
    fun `the file is a calendar with version, product id and CRLF line endings, and ends with a line break`() {
        val text = IcsWriter.write(siloSeason3(), stamp)
        val all = lines(text)
        assertEquals("BEGIN:VCALENDAR", all.first())
        assertTrue("VERSION:2.0" in all)
        assertTrue(all.any { it.startsWith("PRODID:") })
        assertEquals("END:VCALENDAR", all[all.size - 2])
        assertEquals("", all.last())
        assertFalse(text.replace("\r\n", "").contains('\n'))
    }

    @Test
    fun `there is one event per release`() {
        val all = lines(IcsWriter.write(siloSeason3(), stamp))
        assertEquals(2, all.count { it == "BEGIN:VEVENT" })
        assertEquals(2, all.count { it == "END:VEVENT" })
    }

    @Test
    fun `an event is all day with the end on the next day, because DTEND of a date is exclusive`() {
        val all = lines(IcsWriter.write(siloSeason3(), stamp))
        assertTrue("DTSTART;VALUE=DATE:20261121" in all)
        assertTrue("DTEND;VALUE=DATE:20261122" in all)
    }

    @Test
    fun `an all day event at the end of a month and of a year ends on the 1st of the next one`() {
        val text = IcsWriter.write(releases(CalendarSource(silo, true, listOf(Episode(1, 2, LocalDate.of(2026, 12, 31))))), stamp)
        assertTrue("DTEND;VALUE=DATE:20270101" in lines(text))
    }

    @Test
    fun `the stamp is written in UTC`() {
        assertTrue("DTSTAMP:20261117T100000Z" in lines(IcsWriter.write(siloSeason3(), stamp)))
    }

    @Test
    fun `an episode event is called Show - S3E1 and describes season, episode and service`() {
        val all = lines(IcsWriter.write(siloSeason3(), stamp))
        assertTrue("SUMMARY:Silo - S3E1" in all)
        assertTrue("DESCRIPTION:Season 3\\, Episode 1 - Apple TV+" in all)
    }

    @Test
    fun `a movie event is just the movie name and a service we do not know is called Streaming service`() {
        val dune = movie("tt-dune", "Dune: Part Three", releasedOn = "2026-11-26")
        val text = IcsWriter.write(ReleaseCalendar.releases(listOf(CalendarSource(dune, true)), TitleKind.MOVIE), stamp)
        val all = lines(text)
        assertTrue("SUMMARY:Dune: Part Three" in all)
        assertTrue("DESCRIPTION:Movie - Streaming service" in all)
    }

    @Test
    fun `commas, semicolons, backslashes and line breaks in names are escaped`() {
        val odd = title("odd", "A, B; C\\D\nE")
        val text = IcsWriter.write(releases(CalendarSource(odd, true, episodesOn(LocalDate.of(2026, 11, 21)))), stamp)
        assertTrue("SUMMARY:A\\, B\\; C\\\\D\\nE - S1E1" in lines(text))
    }

    @Test
    fun `long lines are folded at 75 characters and unfold to the original text`() {
        val long = title("long", "x".repeat(200))
        val text = IcsWriter.write(releases(CalendarSource(long, true, episodesOn(LocalDate.of(2026, 11, 21)))), stamp)
        val physical = lines(text)
        assertTrue(physical.all { it.length <= 75 })
        assertTrue(text.replace("\r\n ", "").contains("SUMMARY:" + "x".repeat(200) + " - S1E1"))
    }

    @Test
    fun `folding never splits an emoji between two lines`() {
        val emoji = title("emoji", "\uD83D\uDE00".repeat(60)) // 4 bytes each, so the 75 byte limit falls inside a character often
        val text = IcsWriter.write(releases(CalendarSource(emoji, true, episodesOn(LocalDate.of(2026, 11, 21)))), stamp)
        assertTrue(lines(text).none { hasLoneSurrogate(it) })
        assertTrue(text.replace("\r\n ", "").contains("SUMMARY:" + "\uD83D\uDE00".repeat(60) + " - S1E1"))
    }

    private fun hasLoneSurrogate(line: String): Boolean =
        line.indices.any { i ->
            val c = line[i]
            (Character.isHighSurrogate(c) && (i + 1 >= line.length || !Character.isLowSurrogate(line[i + 1]))) ||
                (Character.isLowSurrogate(c) && (i == 0 || !Character.isHighSurrogate(line[i - 1])))
        }

    @Test
    fun `the file has no reminders`() {
        val text = IcsWriter.write(siloSeason3(), stamp)
        assertFalse(text.contains("VALARM"))
        assertFalse(text.contains("TRIGGER"))
    }

    @Test
    fun `UIDs do not change when the same releases are exported again later`() {
        val first = lines(IcsWriter.write(siloSeason3(), stamp)).filter { it.startsWith("UID:") }
        val later = lines(IcsWriter.write(siloSeason3(), stamp.plusSeconds(86_400))).filter { it.startsWith("UID:") }
        assertEquals(2, first.size)
        assertEquals(first, later)
    }

    @Test
    fun `every episode and every show has its own UID`() {
        val other = title("tt-other", "Other")
        val all = releases(
            CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 21)), Episode(3, 2, LocalDate.of(2026, 11, 28)))),
            CalendarSource(other, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 21)))),
        )
        assertEquals(3, all.map { IcsWriter.uidOf(it) }.toSet().size)
    }

    @Test
    fun `the UID stays the same if the air date of an episode moves, so a re-import moves the event`() {
        val before = releases(CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 21))))).single()
        val after = releases(CalendarSource(silo, true, listOf(Episode(3, 1, LocalDate.of(2026, 11, 28))))).single()
        assertEquals(IcsWriter.uidOf(before), IcsWriter.uidOf(after))
    }

    @Test
    fun `a movie UID differs from an episode UID of another title`() {
        val dune = ReleaseCalendar.releases(listOf(CalendarSource(movie("tt-dune", releasedOn = "2026-11-26"), true)), TitleKind.MOVIE).single()
        assertNotEquals(IcsWriter.uidOf(dune), IcsWriter.uidOf(siloSeason3().first()))
    }

    @Test
    fun `no data provider is named in the file`() {
        val text = IcsWriter.write(siloSeason3(), stamp).lowercase()
        listOf("tvmaze", "cinemeta", "wikidata", "imdb").forEach { assertFalse(it, text.contains(it)) }
    }

    @Test
    fun `no releases still gives a valid empty calendar`() {
        val all = lines(IcsWriter.write(emptyList(), stamp))
        assertEquals(0, all.count { it == "BEGIN:VEVENT" })
        assertEquals("BEGIN:VCALENDAR", all.first())
    }
}
