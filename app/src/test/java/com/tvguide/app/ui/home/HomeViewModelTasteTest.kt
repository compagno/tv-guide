package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleScanner
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Liked and Disliked on the Home screen (idea 9). Real repositories, selectors and sorter; fakes only at the edges.
 * Disliked titles are hidden from Top, Suggested and the hero unless the filter "Show disliked" is on; titles that
 * are only related to a disliked one stay in Top but leave Suggested (unless on Watch later). Liked behaves like
 * the old Favourites (My List sort, hero, alerts).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTasteTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 5)

    private val got = title("tv1", "Game of Thrones", service = Service.HBO, genres = listOf("Drama", "Fantasy"), rating = 8.9)
    private val stranger = title("tv2", "Stranger Things", service = Service.NETFLIX, genres = listOf("Drama", "Horror", "Sci-Fi"), rating = 8.4)
    private val silo = title("tv3", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi", "Mystery"), rating = 8.0)
    private val severance = title("tv4", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi", "Mystery"), rating = 7.7)
    private val bear = title("tv5", "The Bear", service = Service.HULU, genres = listOf("Drama", "Comedy"), rating = 7.4)
    private val abbott = title("tv6", "Abbott Elementary", service = Service.HULU, genres = listOf("Comedy"), rating = 6.3)
    private val tvCatalog = listOf(abbott, severance, got, bear, silo, stranger)

    private val tasteRepository = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLaterRepository = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private fun newScanner() = FakeTitleScanner { _, _ -> ScanOutcome(tvCatalog, ScanStatus.Fresh) }

    private fun TestScope.start(
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        episodes: FakeEpisodeSource = FakeEpisodeSource(),
        scanner: FakeTitleScanner = newScanner(),
    ): HomeViewModel {
        val provider = EpisodeInfoProvider(episodes, FakeNetwork(), clock)
        val viewModel = HomeViewModel(preferences, tasteRepository, watchLaterRepository, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun HomeViewModel.state() = uiState.value

    private fun names(titles: List<Title>) = titles.map { it.name }

    private suspend fun like(vararg titles: Title) = titles.forEach {
        tasteRepository.toggleLike(it)
        clock.advance(Duration.ofSeconds(1))
    }

    private suspend fun dislike(vararg titles: Title) = titles.forEach { tasteRepository.toggleDislike(it) }

    // ---- Top ----

    @Test
    fun `a disliked show is not in the Top row`() = runTest {
        dislike(stranger)
        val state = start().state()
        assertFalse("Stranger Things" in names(state.top))
        assertEquals(5, state.top.size)
    }

    @Test
    fun `Show disliked brings the disliked show back into Top and keeps it marked`() = runTest {
        dislike(stranger)
        val state = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true)))).state()
        assertTrue("Stranger Things" in names(state.top))
        assertEquals(setOf("tv2"), state.dislikedIds)
    }

    @Test
    fun `a show related to a disliked show stays in Top`() = runTest {
        dislike(severance)
        assertTrue("Silo" in names(start().state().top)) // shares 3 genres with it, still in Top
    }

    // ---- Suggested ----
    // Related = shares 3 or more genres with the disliked show. Severance and Silo share three (Drama, Sci-Fi, Mystery).

    @Test
    fun `a disliked show and a show sharing 3 genres with it are not suggested`() = runTest {
        like(got)
        dislike(severance)
        val state = start().state()
        // Silo is related (3 shared genres); Stranger Things shares only 2 and The Bear only 1, so they stay.
        assertEquals(listOf("Stranger Things", "The Bear"), names(state.becauseRows.flatMap { it.titles }))
        assertTrue("Silo" in names(state.top))
    }

    @Test
    fun `a related show on Watch later is suggested again`() = runTest {
        like(got)
        dislike(severance)
        watchLaterRepository.toggle(silo)
        val state = start().state()
        assertEquals(listOf("Stranger Things", "Silo", "The Bear"), names(state.becauseRows.flatMap { it.titles }))
    }

    @Test
    fun `Show disliked turns the dislike rules off for Suggested`() = runTest {
        like(got)
        dislike(severance)
        val state = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true)))).state()
        assertEquals(listOf("Stranger Things", "Silo", "Severance", "The Bear"), names(state.becauseRows.flatMap { it.titles }))
    }

    // ---- hero ----

    @Test
    fun `a disliked show and shows related to it leave the hero`() = runTest {
        like(got)
        dislike(severance)
        val episodes = FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today.minusDays(1)))))
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Game of Thrones", "Stranger Things", "The Bear"), names(hero.map { it.title }))
    }

    @Test
    fun `a new Watch later show that is disliked is not in the hero unless Show disliked is on`() = runTest {
        watchLaterRepository.toggle(abbott)
        dislike(abbott)
        val episodes = FakeEpisodeSource(mapOf("tv6" to listOf(Episode(1, 1, today.minusDays(1)))))

        assertFalse("Abbott Elementary" in names(start(episodes = episodes).state().hero.map { it.title }))

        val shown = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true))), episodes).state()
        assertEquals("Abbott Elementary", shown.hero.first().title.name)
    }

    // ---- Liked behaves like the old Favourites ----

    @Test
    fun `the Liked list is sorted by what is most current`() = runTest {
        like(silo, severance, bear, abbott)
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(1))), // Severance: new
                "tv5" to listOf(Episode(2, 2, today.minusDays(60)), Episode(2, 3, today.plusDays(4))), // The Bear: upcoming
                "tv3" to listOf(Episode(1, 1, today.minusDays(100))), // Silo: nothing current
            ),
        )
        val state = start(episodes = episodes).state()
        assertEquals(listOf("Severance", "The Bear", "Silo", "Abbott Elementary"), names(state.liked.map { it.title }))
    }

    @Test
    fun `the Liked list ignores the filters`() = runTest {
        like(abbott)
        val filters = Filters(genres = setOf("Fantasy"))
        val state = start(FakeUserPreferencesStore(UserPreferences(filters = filters))).state()
        assertEquals(listOf("Abbott Elementary"), names(state.liked.map { it.title }))
    }

    @Test
    fun `a disliked show is not in the Liked list`() = runTest {
        dislike(abbott)
        assertTrue(start().state().liked.isEmpty())
    }

    // ---- user actions ----

    @Test
    fun `disliking a liked show moves it out of Liked and out of Top`() = runTest {
        like(severance)
        val viewModel = start()

        viewModel.toggleDislike(severance)
        advanceUntilIdle()

        assertTrue(viewModel.state().liked.isEmpty())
        assertEquals(setOf("tv4"), viewModel.state().dislikedIds)
        assertFalse("Severance" in names(viewModel.state().top))
    }

    @Test
    fun `liking a disliked show clears the dislike and shows it again`() = runTest {
        dislike(severance)
        val viewModel = start()
        assertFalse("Severance" in names(viewModel.state().top))

        viewModel.toggleLike(severance)
        advanceUntilIdle()

        assertTrue(viewModel.state().dislikedIds.isEmpty())
        assertEquals(listOf("Severance"), names(viewModel.state().liked.map { it.title }))
        assertTrue("Severance" in names(viewModel.state().top))
    }

    // ---- the Show disliked filter ----

    @Test
    fun `switching Show disliked on and off changes the Top row and is stored`() = runTest {
        dislike(stranger)
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(preferences)
        assertFalse("Stranger Things" in names(viewModel.state().top))

        viewModel.toggleShowDisliked()
        advanceUntilIdle()
        assertTrue("Stranger Things" in names(viewModel.state().top))
        assertTrue(preferences.current.filters.showDisliked)

        viewModel.toggleShowDisliked()
        advanceUntilIdle()
        assertFalse("Stranger Things" in names(viewModel.state().top))
    }

    @Test
    fun `switching Show disliked never triggers a scan`() = runTest {
        val scanner = newScanner()
        val viewModel = start(scanner = scanner)
        val before = scanner.calls.size

        viewModel.toggleShowDisliked()
        advanceUntilIdle()
        viewModel.toggleShowDisliked()
        advanceUntilIdle()

        assertEquals(1, before)
        assertEquals(before, scanner.calls.size)
    }

    @Test
    fun `the scanner never gets the Show disliked flag but keeps the other filters`() = runTest {
        val scanner = newScanner()
        val saved = Filters(setOf(Service.HULU), setOf("Comedy"), showDisliked = true)
        start(FakeUserPreferencesStore(UserPreferences(filters = saved)), scanner = scanner)

        assertEquals(listOf(TitleKind.TV to Filters(setOf(Service.HULU), setOf("Comedy"))), scanner.calls)
    }

    @Test
    fun `changing a real filter still scans, without the flag`() = runTest {
        val scanner = newScanner()
        val viewModel = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true))), scanner = scanner)

        viewModel.toggleGenre("Comedy")
        advanceUntilIdle()

        assertEquals(listOf(TitleKind.TV to Filters.NONE, TitleKind.TV to Filters(genres = setOf("Comedy"))), scanner.calls)
    }
}
