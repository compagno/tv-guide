package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.episodesOn
import com.tvguide.app.testutil.movie
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Building releases from saved titles, grouping a day, filters, markers and month navigation. "Today" is 2026-11-17. */
class ReleaseCalendarTest {
    private val today = LocalDate.of(2026, 11, 17)
    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    private val silo = title("tt-silo", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"))
    private val fallout = title("tt-fallout", "Fallout", service = Service.PRIME_VIDEO, genres = listOf("Action"))
    private val ripley = title("tt-ripley", "Ripley", service = Service.NETFLIX, genres = listOf("Crime"))

    private fun liked(t: Title, episodes: List<Episode>) = CalendarSource(t, isLiked = true, episodes = episodes)
    private fun other(t: Title, episodes: List<Episode>) = CalendarSource(t, isLiked = false, episodes = episodes)

    // --- building releases ---

    @Test
    fun `each dated episode of a show becomes one release on its air date`() {
        val sources = listOf(liked(silo, episodesOn(day(11, 21), day(11, 28), season = 3)))
        val releases = ReleaseCalendar.releases(sources, TitleKind.TV)
        assertEquals(listOf(day(11, 21), day(11, 28)), releases.map { it.date })
        assertEquals(listOf(EpisodeRef(3, 1), EpisodeRef(3, 2)), releases.map { it.episode })
    }

    @Test
    fun `an episode without an air date is not on the calendar`() {
        val sources = listOf(liked(silo, listOf(Episode(1, 1, null), Episode(1, 2, day(11, 21)))))
        assertEquals(listOf(EpisodeRef(1, 2)), ReleaseCalendar.releases(sources, TitleKind.TV).map { it.episode })
    }

    @Test
    fun `episode one of season one is marked as a new series and later episodes are plain episodes`() {
        val sources = listOf(other(ripley, episodesOn(day(11, 21), day(11, 28))))
        assertEquals(listOf(ReleaseKind.NEW_SERIES, ReleaseKind.EPISODE), ReleaseCalendar.releases(sources, TitleKind.TV).map { it.kind })
    }

    @Test
    fun `episode one of a later season is a plain episode, not a new series`() {
        val sources = listOf(other(ripley, listOf(Episode(2, 1, day(11, 21)))))
        assertEquals(ReleaseKind.EPISODE, ReleaseCalendar.releases(sources, TitleKind.TV).single().kind)
    }

    @Test
    fun `a movie is released on its premiere date and has no episode`() {
        val dune = movie("tt-dune", "Dune: Part Three", releasedOn = "2026-11-26")
        val release = ReleaseCalendar.releases(listOf(liked(dune, emptyList())), TitleKind.MOVIE).single()
        assertEquals(day(11, 26), release.date)
        assertEquals(ReleaseKind.MOVIE, release.kind)
        assertNull(release.episode)
    }

    @Test
    fun `a movie without a release date, or with unreadable text, is left out`() {
        val sources = listOf(
            other(movie("m1", releasedOn = null), emptyList()),
            other(movie("m2", releasedOn = "soon"), emptyList()),
        )
        assertTrue(ReleaseCalendar.releases(sources, TitleKind.MOVIE).isEmpty())
    }

    @Test
    fun `the TV section never shows movies and the Movies section never shows shows`() {
        val dune = movie("tt-dune", releasedOn = "2026-11-26")
        val sources = listOf(liked(silo, episodesOn(day(11, 21))), liked(dune, emptyList()))
        assertEquals(listOf("tt-silo"), ReleaseCalendar.releases(sources, TitleKind.TV).map { it.title.id })
        assertEquals(listOf("tt-dune"), ReleaseCalendar.releases(sources, TitleKind.MOVIE).map { it.title.id })
    }

    @Test
    fun `the release remembers whether its title is liked`() {
        val sources = listOf(liked(silo, episodesOn(day(11, 21))), other(fallout, episodesOn(day(11, 21))))
        val byId = ReleaseCalendar.releases(sources, TitleKind.TV).associate { it.title.id to it.isLiked }
        assertEquals(mapOf("tt-silo" to true, "tt-fallout" to false), byId)
    }

    @Test
    fun `no saved titles gives no releases`() {
        assertTrue(ReleaseCalendar.releases(emptyList(), TitleKind.TV).isEmpty())
    }

    @Test
    fun `a release is out on its own day and after, not the day before it`() {
        val release = ReleaseCalendar.releases(listOf(liked(silo, episodesOn(day(11, 17)))), TitleKind.TV).single()
        assertTrue(release.isOut(today))
        assertTrue(release.isOut(day(11, 18)))
        assertFalse(release.isOut(day(11, 16)))
    }

    // --- one day: Liked vs More to watch ---

    @Test
    fun `a day lists Liked titles and other titles in separate groups`() {
        val sources = listOf(liked(silo, episodesOn(day(11, 21))), other(fallout, episodesOn(day(11, 21))), other(ripley, episodesOn(day(11, 22))))
        val shown = ReleaseCalendar.visible(ReleaseCalendar.releases(sources, TitleKind.TV), Filters.NONE)
        val group = ReleaseCalendar.onDay(shown, day(11, 21))
        assertEquals(listOf("tt-silo"), group.liked.map { it.title.id })
        assertEquals(listOf("tt-fallout"), group.moreToWatch.map { it.title.id })
        assertEquals(2, group.total)
    }

    @Test
    fun `titles inside a group are sorted by name, ignoring case`() {
        val sources = listOf(other(title("1", "bravo"), episodesOn(day(11, 21))), other(title("2", "Alpha"), episodesOn(day(11, 21))))
        val group = ReleaseCalendar.onDay(ReleaseCalendar.releases(sources, TitleKind.TV), day(11, 21))
        assertEquals(listOf("Alpha", "bravo"), group.moreToWatch.map { it.title.name })
    }

    @Test
    fun `an empty day has two empty groups and a total of zero`() {
        val group = ReleaseCalendar.onDay(emptyList(), day(11, 18))
        assertTrue(group.liked.isEmpty() && group.moreToWatch.isEmpty())
        assertEquals(0, group.total)
    }

    // --- filters: only narrow More to watch ---

    private fun groupWith(filters: Filters): DayReleases {
        val sources = listOf(liked(ripley, episodesOn(day(11, 21))), other(fallout, episodesOn(day(11, 21))), other(silo, episodesOn(day(11, 21))))
        return ReleaseCalendar.onDay(ReleaseCalendar.visible(ReleaseCalendar.releases(sources, TitleKind.TV), filters), day(11, 21))
    }

    @Test
    fun `a service filter hides other titles but never a Liked title`() {
        val group = groupWith(Filters(services = setOf(Service.APPLE_TV_PLUS)))
        assertEquals(listOf("tt-ripley"), group.liked.map { it.title.id }) // Netflix, but liked: stays
        assertEquals(listOf("tt-silo"), group.moreToWatch.map { it.title.id })
    }

    @Test
    fun `a genre filter hides other titles but never a Liked title`() {
        val group = groupWith(Filters(genres = setOf("drama")))
        assertEquals(listOf("tt-ripley"), group.liked.map { it.title.id })
        assertEquals(listOf("tt-silo"), group.moreToWatch.map { it.title.id })
    }

    @Test
    fun `the service filter is ignored in the Movies section because movies have no service`() {
        val sources = listOf(other(movie("m1", releasedOn = "2026-11-26"), emptyList()))
        val shown = ReleaseCalendar.visible(ReleaseCalendar.releases(sources, TitleKind.MOVIE), Filters(services = setOf(Service.HULU)))
        assertEquals(1, shown.size)
    }

    @Test
    fun `the genre filter still narrows More to watch in the Movies section`() {
        val sources = listOf(
            other(movie("m1", releasedOn = "2026-11-26", genres = listOf("Comedy")), emptyList()),
            other(movie("m2", releasedOn = "2026-11-26", genres = listOf("Action")), emptyList()),
        )
        val shown = ReleaseCalendar.visible(ReleaseCalendar.releases(sources, TitleKind.MOVIE), Filters(genres = setOf("Comedy")))
        assertEquals(listOf("m1"), shown.map { it.title.id })
    }

    @Test
    fun `hidden count says how many releases of the day the filters removed`() {
        val sources = listOf(other(fallout, episodesOn(day(11, 21))), other(ripley, episodesOn(day(11, 21))), other(silo, episodesOn(day(11, 21))))
        val all = ReleaseCalendar.releases(sources, TitleKind.TV)
        val filters = Filters(services = setOf(Service.APPLE_TV_PLUS))
        assertEquals(2, ReleaseCalendar.hiddenCount(all, filters, day(11, 21)))
        assertEquals(0, ReleaseCalendar.hiddenCount(all, Filters.NONE, day(11, 21)))
        assertEquals(0, ReleaseCalendar.hiddenCount(all, filters, day(11, 22)))
    }

    // --- markers on a grid cell ---

    private fun markersFor(sources: List<CalendarSource>, date: LocalDate) =
        ReleaseCalendar.markers(ReleaseCalendar.releases(sources, TitleKind.TV), date, today)

    @Test
    fun `a Liked release gets an accent dot and another title a secondary dot, Liked first`() {
        val markers = markersFor(listOf(other(fallout, episodesOn(day(11, 21))), liked(silo, episodesOn(day(11, 21)))), day(11, 21))
        assertEquals(listOf(true, false), markers.dots.map { it.isLiked })
        assertEquals(0, markers.extra)
    }

    @Test
    fun `dots of releases that are already out are marked as out`() {
        val past = markersFor(listOf(liked(silo, episodesOn(day(11, 10)))), day(11, 10))
        val todayDot = markersFor(listOf(liked(silo, episodesOn(day(11, 17)))), day(11, 17))
        val future = markersFor(listOf(liked(silo, episodesOn(day(11, 18)))), day(11, 18))
        assertTrue(past.dots.single().isOut)
        assertTrue(todayDot.dots.single().isOut)
        assertFalse(future.dots.single().isOut)
    }

    @Test
    fun `exactly three releases show three dots and no plus`() {
        val sources = listOf(silo, fallout, ripley).map { other(it, episodesOn(day(11, 21))) }
        val markers = markersFor(sources, day(11, 21))
        assertEquals(3, markers.dots.size)
        assertEquals(0, markers.extra)
    }

    @Test
    fun `five releases show three dots and plus two`() {
        val sources = (1..5).map { other(title("t$it", "T$it"), episodesOn(day(11, 21))) }
        val markers = markersFor(sources, day(11, 21))
        assertEquals(3, markers.dots.size)
        assertEquals(2, markers.extra)
    }

    @Test
    fun `with many releases the Liked ones get the dots first`() {
        val sources = (1..4).map { other(title("o$it", "O$it"), episodesOn(day(11, 21))) } + liked(silo, episodesOn(day(11, 21)))
        assertTrue(markersFor(sources, day(11, 21)).dots.first().isLiked)
    }

    @Test
    fun `a day without releases has no dots`() {
        val markers = markersFor(emptyList(), day(11, 21))
        assertTrue(markers.dots.isEmpty())
        assertEquals(0, markers.extra)
    }

    // --- month range and "next month with releases" ---

    @Test
    fun `you can go back six months from this month and not further`() {
        assertEquals(YearMonth.of(2026, 5), ReleaseCalendar.earliestMonth(today))
        assertFalse(ReleaseCalendar.canGoPrevious(YearMonth.of(2026, 5), today))
        assertTrue(ReleaseCalendar.canGoPrevious(YearMonth.of(2026, 6), today))
    }

    @Test
    fun `six months back crosses the year boundary`() {
        assertEquals(YearMonth.of(2025, 12), ReleaseCalendar.earliestMonth(day(6, 30)))
        assertEquals(YearMonth.of(2025, 8), ReleaseCalendar.earliestMonth(day(2, 1)))
    }

    @Test
    fun `next month with releases skips empty months and returns the first month after the shown one`() {
        val releases = ReleaseCalendar.releases(listOf(liked(silo, episodesOn(day(1, 5, 2027), day(3, 2, 2027)))), TitleKind.TV)
        assertEquals(YearMonth.of(2027, 1), ReleaseCalendar.nextMonthWithReleases(releases, YearMonth.of(2026, 11)))
        assertEquals(YearMonth.of(2027, 3), ReleaseCalendar.nextMonthWithReleases(releases, YearMonth.of(2027, 1)))
    }

    @Test
    fun `next month with releases is null when nothing later is known`() {
        val releases = ReleaseCalendar.releases(listOf(liked(silo, episodesOn(day(11, 21)))), TitleKind.TV)
        assertNull(ReleaseCalendar.nextMonthWithReleases(releases, YearMonth.of(2026, 11)))
        assertNull(ReleaseCalendar.nextMonthWithReleases(emptyList(), YearMonth.of(2026, 11)))
    }

    @Test
    fun `next month with releases only counts releases that the filters leave visible`() {
        val all = ReleaseCalendar.releases(listOf(other(fallout, episodesOn(day(12, 3)))), TitleKind.TV)
        val visible = ReleaseCalendar.visible(all, Filters(services = setOf(Service.HULU)))
        assertNull(ReleaseCalendar.nextMonthWithReleases(visible, YearMonth.of(2026, 11)))
    }
}
