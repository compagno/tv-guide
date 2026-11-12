package com.tvguide.app.ui.mylist

import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The Disliked page (`TrackingList.DISLIKED`, design detail-disliked-liked-row part 2): same ViewModel and sorter as the
 * Liked page, lists ALL disliked titles whatever the "Show disliked" filter says. "Today" is 2026-11-07.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DislikedPageViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val network = FakeNetwork()
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val oldShow = title("tt1", "Old show")
    private val freshShow = title("tt2", "Fresh show")
    private val likedShow = title("tt3", "Liked show")
    private val movie = title("tt9", "Cats", kind = TitleKind.MOVIE)

    /** Fresh show aired 2 days ago (NEW, sorts first); old show aired in 2020. */
    private val episodes = mapOf(
        "tt1" to listOf(Episode(1, 1, LocalDate.of(2020, 1, 1))),
        "tt2" to listOf(Episode(1, 1, LocalDate.of(2026, 11, 5))),
    )

    private suspend fun dislike(vararg titles: Title) = titles.forEach {
        taste.toggleDislike(it)
        clock.advance(Duration.ofSeconds(1))
    }

    private fun TestScope.start(preferences: FakeUserPreferencesStore = FakeUserPreferencesStore()): MyListViewModel {
        val provider = EpisodeInfoProvider(FakeEpisodeSource(episodes), network, clock)
        val viewModel = MyListViewModel(TrackingList.DISLIKED, preferences, taste, watchLater, provider, clock, InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun MyListViewModel.names() = uiState.value.entries.map { it.item.title.name }

    @Test
    fun `the page knows it is the Disliked page`() = runTest {
        assertEquals(TrackingList.DISLIKED, start().uiState.value.list)
    }

    @Test
    fun `it lists only disliked titles of the selected section`() = runTest {
        dislike(oldShow, movie)
        taste.toggleLike(likedShow)
        assertEquals(listOf("Old show"), start().names())
    }

    @Test
    fun `it uses the Liked page sort with a new episode first`() = runTest {
        dislike(oldShow, freshShow)
        assertEquals(listOf("Fresh show", "Old show"), start().names())
    }

    @Test
    fun `the Show disliked filter changes nothing, all disliked titles are listed either way`() = runTest {
        dislike(oldShow, freshShow)
        val off = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = false)))).names()
        val on = start(FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true)))).names()
        assertEquals(listOf("Fresh show", "Old show"), off)
        assertEquals(off, on)
    }

    @Test
    fun `service and genre filters do not hide disliked titles on the page`() = runTest {
        dislike(oldShow)
        val filtered = FakeUserPreferencesStore(UserPreferences(filters = Filters(genres = setOf("Horror"))))
        assertEquals(listOf("Old show"), start(filtered).names())
    }

    @Test
    fun `no card is marked, even for a title that is also on Watch later`() = runTest {
        dislike(oldShow, freshShow)
        watchLater.toggle(oldShow)
        assertTrue(start().uiState.value.entries.none { it.alsoInOtherList })
    }

    @Test
    fun `the counts cover the selected section and the other section`() = runTest {
        dislike(oldShow, freshShow, movie)
        val viewModel = start()
        assertEquals(2, viewModel.uiState.value.count)
        assertEquals(1, viewModel.uiState.value.otherSectionCount)
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(listOf("Cats"), viewModel.names())
        assertEquals(1, viewModel.uiState.value.count)
        assertEquals(2, viewModel.uiState.value.otherSectionCount)
    }

    @Test
    fun `removing the last dislike of a section empties it and does not switch the section`() = runTest {
        dislike(oldShow, movie)
        val viewModel = start()
        taste.toggleDislike(oldShow) // tapping Disliked on its detail screen
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.entries.isEmpty())
        assertEquals(TitleKind.TV, viewModel.uiState.value.kind)
        assertEquals(1, viewModel.uiState.value.otherSectionCount)
    }

    @Test
    fun `liking a disliked title takes it off the page`() = runTest {
        dislike(oldShow, freshShow)
        val viewModel = start()
        taste.toggleLike(oldShow)
        advanceUntilIdle()
        assertEquals(listOf("Fresh show"), viewModel.names())
    }

    @Test
    fun `the Liked page does not list disliked titles`() = runTest {
        dislike(oldShow)
        val provider = EpisodeInfoProvider(FakeEpisodeSource(episodes), network, clock)
        val liked = MyListViewModel(TrackingList.FAVOURITES, FakeUserPreferencesStore(), taste, watchLater, provider, clock, InMemoryWatchedEpisodes())
        backgroundScope.launch { liked.uiState.collect { } }
        advanceUntilIdle()
        assertFalse(liked.uiState.value.entries.any { it.item.title.id == "tt1" })
    }
}
