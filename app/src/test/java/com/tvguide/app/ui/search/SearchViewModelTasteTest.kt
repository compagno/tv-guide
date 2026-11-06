package com.tvguide.app.ui.search

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.SearchRequest
import com.tvguide.app.domain.search.SearchState
import com.tvguide.app.domain.search.TitleSearcher
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * Search ignores the dislike marking (owner): disliked titles always show in the results, whatever "Show disliked"
 * says, and are marked so the cards can show it. The marking comes from the shared taste repository.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTasteTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)

    private val darkWinds = title("tt1", "Dark Winds")
    private val darkCity = title("tt2", "Dark City")

    private class ScriptedSearcher(private val results: List<com.tvguide.app.domain.model.Title>) : TitleSearcher {
        val requests = mutableListOf<SearchRequest>()
        override fun search(request: SearchRequest): Flow<SearchState> {
            requests += request
            return flow { emit(SearchState.Results(results)) }
        }
    }

    private fun TestScope.start(
        searcher: ScriptedSearcher,
        filters: Filters = Filters.NONE,
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(UserPreferences(TitleKind.TV, filters)),
    ): SearchViewModel {
        val viewModel = SearchViewModel(
            preferences,
            InMemoryTitleCache(),
            taste,
            searcher,
            SavedStateHandle(),
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `a disliked title is in the results even with Show disliked off`() = runTest {
        taste.toggleDislike(darkWinds)
        val viewModel = start(ScriptedSearcher(listOf(darkWinds, darkCity)))

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(SearchState.Results(listOf(darkWinds, darkCity)), viewModel.uiState.value.state)
    }

    @Test
    fun `the disliked result is marked as disliked and the other is not`() = runTest {
        taste.toggleDislike(darkWinds)
        val viewModel = start(ScriptedSearcher(listOf(darkWinds, darkCity)))

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(setOf("tt1"), viewModel.uiState.value.dislikedIds)
    }

    @Test
    fun `liked results are marked too`() = runTest {
        taste.toggleLike(darkCity)
        val viewModel = start(ScriptedSearcher(listOf(darkWinds, darkCity)))

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(setOf("tt2"), viewModel.uiState.value.likedIds)
        assertTrue(viewModel.uiState.value.dislikedIds.isEmpty())
    }

    @Test
    fun `disliking a result while searching updates the marking without a new search`() = runTest {
        val searcher = ScriptedSearcher(listOf(darkWinds))
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        taste.toggleDislike(darkWinds)
        advanceUntilIdle()

        assertEquals(setOf("tt1"), viewModel.uiState.value.dislikedIds)
        assertEquals(1, searcher.requests.size)
    }

    @Test
    fun `with Show disliked on a disliked result still shows and the genre filter still reaches the search`() = runTest {
        taste.toggleDislike(darkWinds)
        val filters = Filters(genres = setOf("Drama"), showDisliked = true)
        val searcher = ScriptedSearcher(listOf(darkWinds, darkCity))
        val viewModel = start(searcher, filters)

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(SearchState.Results(listOf(darkWinds, darkCity)), viewModel.uiState.value.state)
        assertEquals(setOf("Drama"), searcher.requests.single().filters.genres)
        assertEquals(setOf("tt1"), viewModel.uiState.value.dislikedIds)
    }

    @Test
    fun `with Show disliked off a disliked result still shows and the genre filter still reaches the search`() = runTest {
        taste.toggleDislike(darkWinds)
        val filters = Filters(genres = setOf("Drama"), showDisliked = false)
        val searcher = ScriptedSearcher(listOf(darkWinds, darkCity))
        val viewModel = start(searcher, filters)

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(SearchState.Results(listOf(darkWinds, darkCity)), viewModel.uiState.value.state)
        assertEquals(setOf("Drama"), searcher.requests.single().filters.genres)
        assertEquals(setOf("tt1"), viewModel.uiState.value.dislikedIds)
    }

    @Test
    fun `results are the same whatever Show disliked says`() = runTest {
        taste.toggleDislike(darkWinds)
        val on = start(ScriptedSearcher(listOf(darkWinds, darkCity)), Filters(showDisliked = true))
        on.setQuery("dark")
        advanceUntilIdle()
        val off = start(ScriptedSearcher(listOf(darkWinds, darkCity)), Filters(showDisliked = false))
        off.setQuery("dark")
        advanceUntilIdle()

        assertEquals(off.uiState.value.state, on.uiState.value.state)
    }

    @Test
    fun `toggling Show disliked while a query is typed does not restart the search`() = runTest {
        taste.toggleDislike(darkWinds)
        val searcher = ScriptedSearcher(listOf(darkWinds, darkCity))
        val preferences = FakeUserPreferencesStore(UserPreferences(TitleKind.TV, Filters(genres = setOf("Drama"))))
        val viewModel = start(searcher, preferences = preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        val resultsBefore = viewModel.uiState.value.state

        preferences.setFilters(Filters(genres = setOf("Drama"), showDisliked = true))
        advanceUntilIdle()
        preferences.setFilters(Filters(genres = setOf("Drama"), showDisliked = false))
        advanceUntilIdle()

        assertEquals(1, searcher.requests.size)
        assertEquals(resultsBefore, viewModel.uiState.value.state)
    }

    @Test
    fun `changing a real filter still restarts the search`() = runTest {
        val searcher = ScriptedSearcher(listOf(darkCity))
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences = preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        preferences.setFilters(Filters(genres = setOf("Drama")))
        advanceUntilIdle()

        assertEquals(2, searcher.requests.size)
    }

    @Test
    fun `the search itself is not told about dislikes`() = runTest {
        taste.toggleDislike(darkWinds)
        val searcher = ScriptedSearcher(emptyList())
        val viewModel = start(searcher)

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(Filters.NONE, searcher.requests.single().filters)
    }
}
