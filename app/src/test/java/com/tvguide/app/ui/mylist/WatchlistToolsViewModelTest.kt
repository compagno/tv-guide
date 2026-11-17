package com.tvguide.app.ui.mylist

import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.domain.watchlist.RuntimeBackfill
import com.tvguide.app.domain.watchlist.WatchlistSort
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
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

/** Sort and Genre tools of the Watch later and Liked pages: state building, persistence and the runtime top-up trigger. */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistToolsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-17T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val drama = title("tt1", "Drama show", genres = listOf("Drama"), rating = 7.0, year = 2020, runtimeMinutes = 60)
    private val comedy = title("tt2", "Comedy show", genres = listOf("Comedy"), rating = 9.0, year = 2018, runtimeMinutes = 25)
    private val both = title("tt3", "Both show", genres = listOf("Drama", "Comedy"), rating = 8.0, year = 2022)
    private val horrorMovie = title("tt9", "Scary", kind = TitleKind.MOVIE, genres = listOf("Horror"), rating = 6.0, year = 2001)

    private suspend fun addWatchLater(vararg titles: Title) = titles.forEach {
        watchLater.toggle(it)
        clock.advance(Duration.ofSeconds(1))
    }

    private fun TestScope.start(
        list: TrackingList = TrackingList.WATCH_LATER,
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        backfill: RuntimeBackfill = RuntimeBackfill.None,
    ): MyListViewModel {
        val provider = EpisodeInfoProvider(FakeEpisodeSource(emptyMap()), FakeNetwork(), clock)
        val viewModel = MyListViewModel(list, preferences, taste, watchLater, provider, clock, InMemoryWatchedEpisodes(), backfill)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun MyListViewModel.names() = uiState.value.entries.map { it.item.title.name }

    @Test
    fun `genre filter is applied first, then the sort`() = runTest {
        addWatchLater(drama, comedy, both)
        val vm = start()
        vm.toggleGenre("Drama")
        vm.selectSort(WatchlistSort.RATING_HIGHEST)
        advanceUntilIdle()
        // Comedy show (9.0) is filtered out; of the Drama titles Both (8.0) beats Drama (7.0).
        assertEquals(listOf("Both show", "Drama show"), vm.names())
        assertEquals(3, vm.uiState.value.count)
    }

    @Test
    fun `genre options only list the genres of the shown section`() = runTest {
        addWatchLater(drama, horrorMovie)
        val vm = start()
        assertEquals(listOf("Drama"), vm.uiState.value.genreOptions.map { it.name })
        vm.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(listOf("Horror"), vm.uiState.value.genreOptions.map { it.name })
    }

    @Test
    fun `each section keeps its own genre selection, the sort is shared`() = runTest {
        addWatchLater(drama, horrorMovie)
        val vm = start()
        vm.toggleGenre("Drama")
        vm.selectSort(WatchlistSort.YEAR_NEWEST)
        advanceUntilIdle()
        vm.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(emptySet<String>(), vm.uiState.value.selectedGenres)
        assertEquals(WatchlistSort.YEAR_NEWEST, vm.uiState.value.sort)
        vm.selectKind(TitleKind.TV)
        advanceUntilIdle()
        assertEquals(setOf("Drama"), vm.uiState.value.selectedGenres)
    }

    @Test
    fun `a stored genre that no title has any more is dropped`() = runTest {
        addWatchLater(drama)
        val prefs = FakeUserPreferencesStore()
        prefs.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV, setOf("Horror", "drama"))
        val vm = start(preferences = prefs)
        assertEquals(setOf("Drama"), vm.uiState.value.selectedGenres)
        assertEquals(listOf("Drama show"), vm.names())
    }

    @Test
    fun `toggling a selected genre again removes it, and clear empties the section`() = runTest {
        addWatchLater(drama, comedy)
        val prefs = FakeUserPreferencesStore()
        val vm = start(preferences = prefs)
        vm.toggleGenre("Drama")
        vm.toggleGenre("Comedy")
        advanceUntilIdle()
        assertEquals(setOf("Drama", "Comedy"), prefs.current.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV))
        vm.toggleGenre("Drama")
        advanceUntilIdle()
        assertEquals(setOf("Comedy"), prefs.current.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV))
        vm.clearGenres()
        advanceUntilIdle()
        assertEquals(emptySet<String>(), prefs.current.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV))
    }

    @Test
    fun `reset goes back to smart order and clears this section only`() = runTest {
        addWatchLater(drama, horrorMovie)
        val prefs = FakeUserPreferencesStore()
        prefs.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.MOVIE, setOf("Horror"))
        val vm = start(preferences = prefs)
        vm.toggleGenre("Drama")
        vm.selectSort(WatchlistSort.RUNTIME_LONGEST)
        advanceUntilIdle()
        vm.reset()
        advanceUntilIdle()
        assertEquals(WatchlistSort.SMART, vm.uiState.value.sort)
        assertEquals(emptySet<String>(), vm.uiState.value.selectedGenres)
        assertEquals(setOf("Horror"), prefs.current.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.MOVIE))
    }

    @Test
    fun `the cards carry the sorted value and the missing count`() = runTest {
        addWatchLater(drama, both)
        val vm = start()
        vm.selectSort(WatchlistSort.RUNTIME_SHORTEST)
        advanceUntilIdle()
        assertEquals(listOf("60 min", null), vm.uiState.value.entries.map { it.sortValue })
        assertEquals(1, vm.uiState.value.missingValueCount)
    }

    @Test
    fun `the Liked and Watch later sorts are separate`() = runTest {
        val prefs = FakeUserPreferencesStore()
        val liked = start(TrackingList.FAVOURITES, prefs)
        val later = start(TrackingList.WATCH_LATER, prefs)
        liked.selectSort(WatchlistSort.YEAR_OLDEST)
        advanceUntilIdle()
        assertEquals(WatchlistSort.YEAR_OLDEST, liked.uiState.value.sort)
        assertEquals(WatchlistSort.SMART, later.uiState.value.sort)
    }

    @Test
    fun `the Disliked page has no tools and ignores any stored sort`() = runTest {
        taste.toggleDislike(drama)
        taste.toggleDislike(comedy)
        val prefs = FakeUserPreferencesStore()
        prefs.setWatchlistSort(TrackingList.DISLIKED, WatchlistSort.RATING_HIGHEST)
        val state = start(TrackingList.DISLIKED, prefs).uiState.value
        assertFalse(state.showTools)
        assertEquals(WatchlistSort.SMART, state.sort)
        assertTrue(state.genreOptions.isEmpty())
    }

    @Test
    fun `Liked and Watch later start the runtime top-up once, Disliked does not`() = runTest {
        var started = 0
        val counting = RuntimeBackfill { started++ }
        start(TrackingList.FAVOURITES, backfill = counting)
        assertEquals(1, started)
        start(TrackingList.DISLIKED, backfill = counting)
        assertEquals(1, started)
    }
}
