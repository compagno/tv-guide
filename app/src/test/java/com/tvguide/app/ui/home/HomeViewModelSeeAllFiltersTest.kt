package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * See all pages never apply filters: the Home rows obey the filters, but the full list behind "See all" is built
 * WITHOUT the service and genre filters (`HomeUiState.becauseRowsForSeeAll`, `forYouForSeeAll`). Disliked titles
 * stay hidden (that is not a filter). Today = 2026-11-05.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSeeAllFiltersTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val scifiLike = title("l1", "Silo", genres = listOf("Sci-Fi"))
    private val comedyLike = title("l2", "The Bear", genres = listOf("Comedy"))
    private val westernLike = title("l3", "Deadwood", genres = listOf("Western"))
    private val warLike = title("l4", "Band of Brothers", genres = listOf("War"))

    private val netflixScifi = title("c1", "Netflix Sci-Fi", service = Service.NETFLIX, genres = listOf("Sci-Fi"))
    private val hboScifi = title("c2", "HBO Sci-Fi", service = Service.HBO, genres = listOf("Sci-Fi"))
    private val netflixOnly = Filters(services = setOf(Service.NETFLIX))

    private fun TestScope.start(catalog: List<Title>, filters: Filters): HomeViewModel {
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(catalog, ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.TV, filters = filters))
        val viewModel = HomeViewModel(preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private suspend fun like(vararg titles: Title) = titles.forEach {
        taste.toggleLike(it)
        clock.advance(Duration.ofSeconds(1))
    }

    @Test
    fun `the Because row on Home obeys the filter but its See all list does not`() = runTest {
        like(scifiLike)
        val state = start(listOf(netflixScifi, hboScifi), netflixOnly).uiState.value

        assertEquals(listOf("c1"), state.becauseRows.single().titles.map { it.id })
        assertEquals(listOf("c1", "c2"), state.becauseRowsForSeeAll.single().titles.map { it.id }.sorted())
    }

    @Test
    fun `a Because row emptied by the filters still has its full See all list`() = runTest {
        like(scifiLike)
        val state = start(listOf(hboScifi), netflixOnly).uiState.value

        assertTrue(state.becauseRows.isEmpty())
        assertEquals(listOf("c2"), state.becauseRowsForSeeAll.single().titles.map { it.id })
    }

    @Test
    fun `a genre filter does not shrink the See all list either`() = runTest {
        like(scifiLike)
        val comedyShow = title("c3", "Funny", genres = listOf("Sci-Fi", "Comedy"))
        val state = start(listOf(hboScifi, comedyShow), Filters(genres = setOf("Comedy"))).uiState.value

        assertEquals(listOf("c3"), state.becauseRows.single().titles.map { it.id })
        assertEquals(listOf("c2", "c3"), state.becauseRowsForSeeAll.single().titles.map { it.id }.sorted())
    }

    @Test
    fun `without filters the See all list equals the Home row list`() = runTest {
        like(scifiLike)
        val state = start(listOf(netflixScifi, hboScifi), Filters.NONE).uiState.value
        assertEquals(state.becauseRows, state.becauseRowsForSeeAll)
    }

    @Test
    fun `the For you See all list ignores the filters while the Home row obeys them`() = runTest {
        like(scifiLike, comedyLike, westernLike, warLike) // Silo is the oldest like: Sci-Fi gets no Because row
        val state = start(listOf(netflixScifi, hboScifi), netflixOnly).uiState.value

        assertEquals(listOf("c1"), state.forYou.map { it.id })
        assertEquals(listOf("c1", "c2"), state.forYouForSeeAll.map { it.id }.sorted())
    }

    @Test
    fun `See all lists still leave out disliked titles`() = runTest {
        like(scifiLike)
        taste.toggleDislike(hboScifi)
        val state = start(listOf(netflixScifi, hboScifi), netflixOnly).uiState.value

        assertEquals(listOf("c1"), state.becauseRowsForSeeAll.single().titles.map { it.id })
    }

    @Test
    fun `nothing liked means no See all lists`() = runTest {
        val state = start(listOf(netflixScifi), netflixOnly).uiState.value
        assertTrue(state.becauseRowsForSeeAll.isEmpty())
        assertTrue(state.forYouForSeeAll.isEmpty())
    }
}
