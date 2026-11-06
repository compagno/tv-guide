package com.tvguide.app.ui.mylist

import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryFavouritesStore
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * My List: Favourites | Watch later per section. Real repositories and sorter, fakes at the edges
 * (preferences, episode source). "Today" is 2026-11-05.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MyListViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val network = FakeNetwork()
    private val favourites = FavouritesRepository(InMemoryFavouritesStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val oldShow = title("tt1", "Old show", service = Service.NETFLIX)
    private val freshShow = title("tt2", "Fresh show", service = Service.HBO)
    private val thirdShow = title("tt3", "Third show")
    private val movie = title("tt9", "Coraline", kind = TitleKind.MOVIE)

    /** Fresh show aired 2 days ago (NEW); old show aired in 2020. */
    private val episodes = mapOf(
        "tt1" to listOf(Episode(1, 1, LocalDate.of(2020, 1, 1))),
        "tt2" to listOf(Episode(1, 1, LocalDate.of(2026, 11, 3))),
        "tt3" to listOf(Episode(1, 1, LocalDate.of(2019, 1, 1))),
    )

    private suspend fun add(vararg titles: com.tvguide.app.domain.model.Title, to: TrackingList) {
        titles.forEach {
            if (to == TrackingList.FAVOURITES) favourites.toggle(it) else watchLater.toggle(it)
            clock.advance(Duration.ofSeconds(1))
        }
    }

    private fun TestScope.start(
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        episodeSource: FakeEpisodeSource = FakeEpisodeSource(episodes),
    ): MyListViewModel {
        val viewModel = MyListViewModel(preferences, favourites, watchLater, EpisodeInfoProvider(episodeSource, network, clock), clock)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun MyListViewModel.names() = uiState.value.entries.map { it.item.title.name }

    @Test
    fun `starts on TV shows and Favourites, both empty`() = runTest {
        val viewModel = start()
        val state = viewModel.uiState.value
        assertEquals(TitleKind.TV, state.kind)
        assertEquals(TrackingList.FAVOURITES, state.mode)
        assertTrue(state.entries.isEmpty())
        assertEquals(0, state.favouritesCount)
        assertEquals(0, state.watchLaterCount)
    }

    @Test
    fun `favourites are sorted with a new episode first`() = runTest {
        add(oldShow, freshShow, thirdShow, to = TrackingList.FAVOURITES)
        val viewModel = start()
        assertEquals(listOf("Fresh show", "Old show", "Third show"), viewModel.names())
    }

    @Test
    fun `watch later uses the same sort`() = runTest {
        add(oldShow, freshShow, thirdShow, to = TrackingList.WATCH_LATER)
        val viewModel = start(FakeUserPreferencesStore(UserPreferences(myListMode = TrackingList.WATCH_LATER)))
        assertEquals(listOf("Fresh show", "Old show", "Third show"), viewModel.names())
    }

    @Test
    fun `each list shows only its own titles`() = runTest {
        add(oldShow, to = TrackingList.FAVOURITES)
        add(freshShow, to = TrackingList.WATCH_LATER)
        val viewModel = start()
        assertEquals(listOf("Old show"), viewModel.names())

        viewModel.selectMode(TrackingList.WATCH_LATER)
        advanceUntilIdle()

        assertEquals(listOf("Fresh show"), viewModel.names())
        assertEquals(TrackingList.WATCH_LATER, viewModel.uiState.value.mode)
    }

    @Test
    fun `the chosen list is saved in the preferences and used by the next start`() = runTest {
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(preferences)

        viewModel.selectMode(TrackingList.WATCH_LATER)
        advanceUntilIdle()

        assertEquals(TrackingList.WATCH_LATER, preferences.current.myListMode)
        assertEquals(TrackingList.WATCH_LATER, start(preferences).uiState.value.mode)
    }

    @Test
    fun `counts are for the selected section and cover both lists`() = runTest {
        add(oldShow, freshShow, movie, to = TrackingList.FAVOURITES)
        add(thirdShow, to = TrackingList.WATCH_LATER)
        val viewModel = start()

        assertEquals(2, viewModel.uiState.value.favouritesCount)
        assertEquals(1, viewModel.uiState.value.watchLaterCount)

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.favouritesCount)
        assertEquals(0, viewModel.uiState.value.watchLaterCount)
        assertEquals(listOf("Coraline"), viewModel.names())
    }

    @Test
    fun `other section count tells how many titles of the same list wait in the other section`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(movie, to = TrackingList.WATCH_LATER)
        val viewModel = start(FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))

        // Favourites + Movies is empty, but two TV shows are in Favourites.
        assertTrue(viewModel.uiState.value.entries.isEmpty())
        assertEquals(2, viewModel.uiState.value.otherSectionCount)
    }

    @Test
    fun `a title on both lists carries the hint in both views`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(oldShow, to = TrackingList.WATCH_LATER)
        val viewModel = start()

        val favouritesView = viewModel.uiState.value.entries.associate { it.item.title.name to it.alsoInOtherList }
        assertEquals(mapOf("Fresh show" to false, "Old show" to true), favouritesView)

        viewModel.selectMode(TrackingList.WATCH_LATER)
        advanceUntilIdle()
        assertEquals(listOf(true), viewModel.uiState.value.entries.map { it.alsoInOtherList })
    }

    @Test
    fun `filters never hide My List items`() = runTest {
        add(oldShow, freshShow, to = TrackingList.WATCH_LATER)
        val preferences = FakeUserPreferencesStore(
            UserPreferences(filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Horror")), myListMode = TrackingList.WATCH_LATER),
        )
        val viewModel = start(preferences)
        assertEquals(2, viewModel.uiState.value.entries.size)
    }

    @Test
    fun `removing from watch later leaves favourites alone and can be undone`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(oldShow, freshShow, to = TrackingList.WATCH_LATER)
        val viewModel = start(FakeUserPreferencesStore(UserPreferences(myListMode = TrackingList.WATCH_LATER)))

        viewModel.remove(oldShow)
        advanceUntilIdle()

        assertEquals(listOf("Fresh show"), viewModel.names())
        assertEquals(TrackingList.WATCH_LATER, viewModel.uiState.value.lastChange?.list)
        assertEquals(false, viewModel.uiState.value.lastChange?.added)
        viewModel.selectMode(TrackingList.FAVOURITES)
        advanceUntilIdle()
        assertEquals("favourites untouched", listOf("Fresh show", "Old show"), viewModel.names())

        viewModel.undoLastChange()
        advanceUntilIdle()
        viewModel.selectMode(TrackingList.WATCH_LATER)
        advanceUntilIdle()
        assertEquals(listOf("Fresh show", "Old show"), viewModel.names())
    }

    @Test
    fun `removing a favourite is reported as a favourites change and dismissing clears it`() = runTest {
        add(oldShow, to = TrackingList.FAVOURITES)
        val viewModel = start()

        viewModel.remove(oldShow)
        advanceUntilIdle()
        assertEquals(TrackingList.FAVOURITES, viewModel.uiState.value.lastChange?.list)
        assertTrue(viewModel.uiState.value.entries.isEmpty())

        viewModel.dismissChange()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.lastChange)
    }

    @Test
    fun `a failing episode lookup only affects that title`() = runTest {
        val zed = title("tt4", "Zed")
        val withZedNew = episodes + ("tt4" to listOf(Episode(1, 1, LocalDate.of(2026, 11, 4))))
        add(oldShow, freshShow, zed, to = TrackingList.FAVOURITES)

        val viewModel = start(episodeSource = FakeEpisodeSource(withZedNew, failingIds = setOf("tt4")))

        // Zed would be a NEW episode (first) if its lookup had worked; it stays listed, just without episode info.
        assertEquals(listOf("Fresh show", "Old show", "Zed"), viewModel.names())
    }

    @Test
    fun `off Wi-Fi no episode request is made and the list still shows`() = runTest {
        network.onWifi = false
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        val source = FakeEpisodeSource(episodes)

        val viewModel = start(episodeSource = source)

        assertTrue(source.asked.isEmpty())
        assertEquals(setOf("Old show", "Fresh show"), viewModel.names().toSet())
    }

    @Test
    fun `movies are never looked up for episodes`() = runTest {
        add(movie, to = TrackingList.WATCH_LATER)
        val source = FakeEpisodeSource()
        start(FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE, myListMode = TrackingList.WATCH_LATER)), source)
        assertTrue(source.asked.isEmpty())
    }
}
