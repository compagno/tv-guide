package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeTitleScanner
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.movie
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The calendar reads SAVED data only: Liked titles (Taste), the saved scan titles and the saved episodes of each show.
 * It never runs a scan and never calls the network.
 */
class SavedCalendarSourcesTest {
    private val clock = MutableClock(Instant.parse("2026-11-17T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val detailsStore = InMemoryTitleDetailsStore()

    private val silo = title("tv1", "Silo")
    private val fallout = title("tv2", "Fallout")
    private val dune = movie("tt-dune", "Dune", releasedOn = "2026-11-26")
    private val hoppers = movie("tt-hoppers", "Hoppers", releasedOn = "2026-11-26")

    private val scanner = FakeTitleScanner(
        saved = { kind -> if (kind == TitleKind.TV) listOf(silo, fallout) else listOf(dune, hoppers) },
        onScan = { _, _ -> error("the calendar must never scan") },
    )
    private val sources = SavedCalendarSources(taste, scanner, detailsStore)

    private suspend fun saveEpisodes(show: com.tvguide.app.domain.model.Title, vararg episodes: Episode) {
        detailsStore.save(SavedTitleDetails(TitleDetails(show, null, null, episodes.toList()), clock.instant()))
    }

    @Test
    fun `saved scan titles are not liked and a liked title is marked liked`() = runTest {
        taste.toggleLike(silo)
        val bySourceId = sources.load(TitleKind.TV).associate { it.title.id to it.isLiked }
        assertEquals(mapOf("tv1" to true, "tv2" to false), bySourceId)
    }

    @Test
    fun `a liked title that is not in the saved scan titles is still included, once`() = runTest {
        val liked = title("tv3", "Severance")
        taste.toggleLike(liked)
        taste.toggleLike(silo)
        val ids = sources.load(TitleKind.TV).map { it.title.id }
        assertEquals(listOf("tv1", "tv2", "tv3"), ids.sorted())
    }

    @Test
    fun `episodes come from the saved details of each show`() = runTest {
        saveEpisodes(silo, Episode(3, 1, LocalDate.of(2026, 11, 21)))
        val bySource = sources.load(TitleKind.TV).associate { it.title.id to it.episodes }
        assertEquals(listOf(Episode(3, 1, LocalDate.of(2026, 11, 21))), bySource["tv1"])
        assertTrue(bySource.getValue("tv2").isEmpty()) // no saved details: no episodes, no crash
    }

    @Test
    fun `movies keep their release date in the title and have no episodes`() = runTest {
        val loaded = sources.load(TitleKind.MOVIE)
        assertEquals(listOf("tt-dune", "tt-hoppers"), loaded.map { it.title.id })
        assertTrue(loaded.all { it.episodes.isEmpty() })
        assertEquals("2026-11-26", loaded.first().title.premiered)
    }

    @Test
    fun `liked movies and liked shows stay in their own section`() = runTest {
        taste.toggleLike(dune)
        taste.toggleLike(silo)
        assertTrue(sources.load(TitleKind.TV).none { it.title.kind == TitleKind.MOVIE })
        assertTrue(sources.load(TitleKind.MOVIE).none { it.title.kind == TitleKind.TV })
    }

    @Test
    fun `nothing saved gives an empty list`() = runTest {
        val empty = SavedCalendarSources(taste, FakeTitleScanner(onScan = { _, _ -> error("no scan") }), detailsStore)
        assertTrue(empty.load(TitleKind.TV).isEmpty())
    }

    @Test
    fun `loading never starts a scan`() = runTest {
        sources.load(TitleKind.TV)
        sources.load(TitleKind.MOVIE)
        assertTrue(scanner.calls.isEmpty())
    }
}
