package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Service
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
import java.time.Instant

/**
 * The one-time hint on the hero Like button and the "rows are ready" flag (design detail-disliked-liked-row part 3).
 * The hint shows while the user never liked anything and never dismissed it; a like or a dismiss ends it for good
 * (stored in the preferences), removing every like later does not bring it back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelLikeHintTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val silo = title("tv1", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"), rating = 8.0)
    private val andor = title("tv2", "Andor", service = Service.DISNEY_PLUS, genres = listOf("Drama", "Sci-Fi"), rating = 8.4)
    private val coraline = title("tt1", "Coraline", kind = TitleKind.MOVIE, genres = listOf("Animation"), rating = 7.5)

    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val preferences = FakeUserPreferencesStore()

    private fun TestScope.start(): HomeViewModel {
        val scanner = FakeTitleScanner { kind, _ -> ScanOutcome(if (kind == TitleKind.TV) listOf(silo, andor) else listOf(coraline), ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val viewModel = HomeViewModel(preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `a new user with nothing liked sees the hint`() = runTest {
        assertTrue(start().uiState.value.showLikeHint)
    }

    @Test
    fun `dismissing the hint hides it and stores that for good`() = runTest {
        val viewModel = start()
        viewModel.dismissLikeHint()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showLikeHint)
        assertTrue(preferences.current.likeHintDone)
    }

    @Test
    fun `after a dismiss a new ViewModel (next app start) does not show the hint`() = runTest {
        start().dismissLikeHint()
        advanceUntilIdle()
        assertFalse(start().uiState.value.showLikeHint)
    }

    @Test
    fun `liking a title from the hero ends the hint for good`() = runTest {
        val viewModel = start()
        viewModel.toggleLike(silo)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showLikeHint)
        assertTrue(preferences.current.likeHintDone)
    }

    @Test
    fun `a like made on another screen ends the hint too`() = runTest {
        val viewModel = start()
        taste.toggleLike(silo) // for example from the detail screen
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showLikeHint)
        assertTrue(preferences.current.likeHintDone)
    }

    @Test
    fun `removing the last like does not bring the hint back`() = runTest {
        val viewModel = start()
        viewModel.toggleLike(silo)
        advanceUntilIdle()
        viewModel.toggleLike(silo) // the like is removed again
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.liked.isEmpty())
        assertFalse(viewModel.uiState.value.showLikeHint)
    }

    @Test
    fun `someone who already liked a title before this version never sees the hint, even after removing it`() = runTest {
        taste.toggleLike(silo)
        val viewModel = start()
        assertFalse(viewModel.uiState.value.showLikeHint)
        taste.toggleLike(silo)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showLikeHint)
    }

    @Test
    fun `a like in the other section counts, the hint is not about one section`() = runTest {
        taste.toggleLike(coraline)
        assertFalse(start().uiState.value.showLikeHint) // starts on TV, the like is a movie
    }

    @Test
    fun `a dislike does not end the hint`() = runTest {
        val viewModel = start()
        viewModel.toggleDislike(silo)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showLikeHint)
        assertFalse(preferences.current.likeHintDone)
    }

    @Test
    fun `the rows are ready once the first build is done, also with nothing liked`() = runTest {
        val state = start().uiState.value
        assertTrue(state.rowsLoaded)
        assertTrue(state.liked.isEmpty())
    }

    @Test
    fun `before the first build is ready there is no hint and the rows are not ready`() = runTest {
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(listOf(silo), ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val viewModel = HomeViewModel(preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        // The test dispatcher has not run anything yet: this is the very first frame of the app.
        assertFalse(viewModel.uiState.value.showLikeHint)
        assertFalse(viewModel.uiState.value.rowsLoaded)
    }

    @Test
    fun `the hint stays on for a section switch while nothing is liked`() = runTest {
        val viewModel = start()
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(TitleKind.MOVIE, viewModel.uiState.value.kind)
        assertTrue(viewModel.uiState.value.showLikeHint)
    }

    @Test
    fun `the state asks for the hint even when the scan found no hero titles, the screen decides about the hero`() = runTest {
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val viewModel = HomeViewModel(preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hero.isEmpty())
        assertTrue(viewModel.uiState.value.showLikeHint)
    }
}
