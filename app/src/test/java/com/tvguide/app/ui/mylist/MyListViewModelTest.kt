package com.tvguide.app.ui.mylist

import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The Liked page and the Watch later page. One ViewModel class, created once per page with the list it shows
 * (`MyListViewModel(list, ...)`). Real repositories and sorter, fakes at the edges (preferences, episode source).
 * "Today" is 2026-11-05.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MyListViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val network = FakeNetwork()
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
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

    private suspend fun add(vararg titles: Title, to: TrackingList) {
        titles.forEach {
            if (to == TrackingList.FAVOURITES) taste.toggleLike(it) else watchLater.toggle(it)
            clock.advance(Duration.ofSeconds(1))
        }
    }

    private fun TestScope.start(
        list: TrackingList = TrackingList.FAVOURITES,
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        episodeSource: FakeEpisodeSource = FakeEpisodeSource(episodes),
    ): MyListViewModel {
        val viewModel = MyListViewModel(list, preferences, taste, watchLater, EpisodeInfoProvider(episodeSource, network, clock), clock)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun MyListViewModel.names() = uiState.value.entries.map { it.item.title.name }

    @Test
    fun `starts on TV shows, empty, and knows which page it is`() = runTest {
        val liked = start(TrackingList.FAVOURITES).uiState.value
        assertEquals(TitleKind.TV, liked.kind)
        assertEquals(TrackingList.FAVOURITES, liked.list)
        assertTrue(liked.entries.isEmpty())
        assertEquals(0, liked.count)

        assertEquals(TrackingList.WATCH_LATER, start(TrackingList.WATCH_LATER).uiState.value.list)
    }

    @Test
    fun `the Liked page is sorted with a new episode first`() = runTest {
        add(oldShow, freshShow, thirdShow, to = TrackingList.FAVOURITES)
        assertEquals(listOf("Fresh show", "Old show", "Third show"), start().names())
    }

    @Test
    fun `the Watch later page uses the same sort`() = runTest {
        add(oldShow, freshShow, thirdShow, to = TrackingList.WATCH_LATER)
        assertEquals(listOf("Fresh show", "Old show", "Third show"), start(TrackingList.WATCH_LATER).names())
    }

    @Test
    fun `each page shows only its own titles`() = runTest {
        add(oldShow, to = TrackingList.FAVOURITES)
        add(freshShow, to = TrackingList.WATCH_LATER)

        assertEquals(listOf("Old show"), start(TrackingList.FAVOURITES).names())
        assertEquals(listOf("Fresh show"), start(TrackingList.WATCH_LATER).names())
    }

    @Test
    fun `the count is the number of titles of this page in the selected section`() = runTest {
        add(oldShow, freshShow, movie, to = TrackingList.FAVOURITES)
        add(thirdShow, to = TrackingList.WATCH_LATER)

        val liked = start(TrackingList.FAVOURITES)
        assertEquals(2, liked.uiState.value.count)
        liked.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(1, liked.uiState.value.count)
        assertEquals(listOf("Coraline"), liked.names())

        assertEquals(1, start(TrackingList.WATCH_LATER).uiState.value.count)
    }

    @Test
    fun `other section count is the same pages titles in the other section`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(movie, to = TrackingList.WATCH_LATER)
        val prefs = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE))

        // Liked + Movies is empty, but two TV shows are liked.
        val liked = start(TrackingList.FAVOURITES, prefs).uiState.value
        assertTrue(liked.entries.isEmpty())
        assertEquals(2, liked.otherSectionCount)

        // Watch later + Movies has the movie; the other section (TV) of Watch later is empty.
        val later = start(TrackingList.WATCH_LATER, prefs).uiState.value
        assertEquals(0, later.otherSectionCount)
    }

    @Test
    fun `selecting a section is saved in the preferences and shared with Home`() = runTest {
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(preferences = preferences)

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(TitleKind.MOVIE, preferences.current.kind)
        assertEquals(TitleKind.MOVIE, viewModel.uiState.value.kind)
    }

    @Test
    fun `a title on both lists carries the hint on both pages`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(oldShow, to = TrackingList.WATCH_LATER)

        val likedView = start(TrackingList.FAVOURITES).uiState.value.entries.associate { it.item.title.name to it.alsoInOtherList }
        assertEquals(mapOf("Fresh show" to false, "Old show" to true), likedView)

        val laterView = start(TrackingList.WATCH_LATER).uiState.value.entries
        assertEquals(listOf(true), laterView.map { it.alsoInOtherList })
    }

    @Test
    fun `filters never hide titles on either page`() = runTest {
        add(oldShow, freshShow, to = TrackingList.WATCH_LATER)
        val preferences = FakeUserPreferencesStore(
            UserPreferences(filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Horror"))),
        )
        assertEquals(2, start(TrackingList.WATCH_LATER, preferences).uiState.value.entries.size)
    }

    @Test
    fun `removing from Watch later leaves Liked alone and can be undone`() = runTest {
        add(oldShow, freshShow, to = TrackingList.FAVOURITES)
        add(oldShow, freshShow, to = TrackingList.WATCH_LATER)
        val later = start(TrackingList.WATCH_LATER)

        later.remove(oldShow)
        advanceUntilIdle()

        assertEquals(listOf("Fresh show"), later.names())
        assertEquals(TrackingList.WATCH_LATER, later.uiState.value.lastChange?.list)
        assertEquals(false, later.uiState.value.lastChange?.added)
        assertEquals("Liked untouched", listOf("Fresh show", "Old show"), start(TrackingList.FAVOURITES).names())

        later.undoLastChange()
        advanceUntilIdle()
        assertEquals(listOf("Fresh show", "Old show"), later.names())
        assertNull(later.uiState.value.lastChange)
    }

    @Test
    fun `removing a liked title is reported as a Liked change, can be undone and dismissing clears it`() = runTest {
        add(oldShow, to = TrackingList.FAVOURITES)
        val liked = start()

        liked.remove(oldShow)
        advanceUntilIdle()
        assertEquals(TrackingList.FAVOURITES, liked.uiState.value.lastChange?.list)
        assertTrue(liked.uiState.value.entries.isEmpty())

        liked.undoLastChange()
        advanceUntilIdle()
        assertEquals(listOf("Old show"), liked.names())

        liked.remove(oldShow)
        advanceUntilIdle()
        liked.dismissChange()
        advanceUntilIdle()
        assertNull(liked.uiState.value.lastChange)
        assertTrue("after dismissing, Undo is no longer possible", liked.uiState.value.entries.isEmpty())
        liked.undoLastChange()
        advanceUntilIdle()
        assertTrue(liked.uiState.value.entries.isEmpty())
    }

    @Test
    fun `removing from the Liked page does not touch Watch later`() = runTest {
        add(oldShow, to = TrackingList.FAVOURITES)
        add(oldShow, to = TrackingList.WATCH_LATER)
        val liked = start()

        liked.remove(oldShow)
        advanceUntilIdle()

        assertEquals(listOf("Old show"), start(TrackingList.WATCH_LATER).names())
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
        start(TrackingList.WATCH_LATER, FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)), source)
        assertTrue(source.asked.isEmpty())
    }
}
