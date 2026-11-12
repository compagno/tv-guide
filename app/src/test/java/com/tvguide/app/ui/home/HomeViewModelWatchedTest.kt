package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleScanner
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
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The "Your picks" row on Home has the same order as the Liked page: a show whose new episode is watched moves
 * behind the unwatched new shows. Today = 2026-11-05.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelWatchedTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val older = title("tt1", "Older new", service = Service.NETFLIX)
    private val newest = title("tt2", "Newest new", service = Service.HBO)
    private val episodes = mapOf(
        "tt1" to listOf(Episode(1, 2, LocalDate.of(2026, 11, 2))),
        "tt2" to listOf(Episode(4, 9, LocalDate.of(2026, 11, 4))),
    )

    private fun TestScope.start(watched: InMemoryWatchedEpisodes): HomeViewModel {
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(episodes), FakeNetwork(), clock)
        val viewModel = HomeViewModel(FakeUserPreferencesStore(), taste, watchLater, scanner, provider, clock, SavedStateHandle(), watched)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private suspend fun likeBoth() {
        taste.toggleLike(older)
        clock.advance(Duration.ofSeconds(1))
        taste.toggleLike(newest)
    }

    private fun HomeViewModel.likedNames() = uiState.value.liked.map { it.title.name }

    @Test
    fun `unwatched new episodes are sorted newest first`() = runTest {
        likeBoth()
        assertEquals(listOf("Newest new", "Older new"), start(InMemoryWatchedEpisodes()).likedNames())
    }

    @Test
    fun `a watched new episode moves its show behind the unwatched one`() = runTest {
        likeBoth()
        val viewModel = start(InMemoryWatchedEpisodes(mapOf("tt2" to EpisodeRef(4, 9))))
        assertEquals(listOf("Older new", "Newest new"), viewModel.likedNames())
    }

    @Test
    fun `a mark for another episode number does not count`() = runTest {
        likeBoth()
        val viewModel = start(InMemoryWatchedEpisodes(mapOf("tt2" to EpisodeRef(4, 8))))
        assertEquals(listOf("Newest new", "Older new"), viewModel.likedNames())
    }

    @Test
    fun `marking while Home is open reorders the row`() = runTest {
        likeBoth()
        val watched = InMemoryWatchedEpisodes()
        val viewModel = start(watched)

        watched.mark("tt2", EpisodeRef(4, 9))
        advanceUntilIdle()

        assertEquals(listOf("Older new", "Newest new"), viewModel.likedNames())
    }
}
