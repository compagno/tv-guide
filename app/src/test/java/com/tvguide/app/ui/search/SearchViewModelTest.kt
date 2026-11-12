package com.tvguide.app.ui.search

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.SearchRequest
import com.tvguide.app.domain.search.SearchState
import com.tvguide.app.domain.search.TitleSearcher
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Searcher double: every call is recorded; the answer is scripted by the test. */
private class FakeSearcher(
    private val answer: (SearchRequest) -> Flow<SearchState> = { flow { emit(SearchState.Results(emptyList())) } },
) : TitleSearcher {
    val requests = mutableListOf<SearchRequest>()
    override fun search(request: SearchRequest): Flow<SearchState> {
        requests += request
        return answer(request)
    }
}

/**
 * The ViewModel only wires things together: saved text + section + filters + saved titles go into the search,
 * and whatever the search emits is shown. The typing pause (debounce) lives here, the timeout in `TitleSearch`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val savedTv = title("tv1", "Dark Winds")
    private val savedMovie = title("tt1", "Dark City", kind = TitleKind.MOVIE)

    private fun TestScope.start(
        searcher: FakeSearcher = FakeSearcher(),
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        savedState: SavedStateHandle = SavedStateHandle(),
        letTimePass: Boolean = true,
    ): SearchViewModel {
        val cache = InMemoryTitleCache()
        // The cache is filled before the ViewModel exists, like the scan filled it before the user typed.
        kotlinx.coroutines.runBlocking {
            cache.replaceAll(TitleKind.TV, listOf(savedTv))
            cache.replaceAll(TitleKind.MOVIE, listOf(savedMovie))
        }
        val viewModel = SearchViewModel(preferences, cache, TasteRepository(InMemoryTasteStore(), MutableClock(java.time.Instant.EPOCH)), searcher, savedState)
        backgroundScope.launch { viewModel.uiState.collect { } }
        if (letTimePass) advanceUntilIdle() else runCurrent()
        return viewModel
    }

    // ---- basics ----

    @Test
    fun `without a query nothing is searched and the state is idle`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)
        assertEquals(SearchState.Idle, viewModel.uiState.value.state)
        assertTrue(searcher.requests.isEmpty())
    }

    @Test
    fun `typing starts a search for the saved section with its filters and saved titles`() = runTest {
        val searcher = FakeSearcher()
        val filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Drama"))
        val viewModel = start(searcher, FakeUserPreferencesStore(com.tvguide.app.data.local.UserPreferences(TitleKind.TV, filters)))

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(
            listOf(SearchRequest("dark", TitleKind.TV, filters, listOf(savedTv), allowMobileData = false)),
            searcher.requests,
        )
        assertEquals("dark", viewModel.uiState.value.query)
    }

    @Test
    fun `movie searches never carry the service filter`() = runTest {
        val searcher = FakeSearcher()
        val filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Drama"))
        val viewModel = start(searcher, FakeUserPreferencesStore(com.tvguide.app.data.local.UserPreferences(TitleKind.MOVIE, filters)))

        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(Filters(genres = setOf("Drama")), searcher.requests.single().filters)
        assertEquals(listOf(savedMovie), searcher.requests.single().loaded)
    }

    @Test
    fun `the screen shows what the search emits, step by step`() = runTest {
        val steps = MutableSharedFlow<SearchState>()
        val viewModel = start(FakeSearcher { steps })

        viewModel.setQuery("dark")
        advanceUntilIdle()
        steps.emit(SearchState.Loading(emptyList()))
        advanceUntilIdle()
        assertEquals(SearchState.Loading(emptyList()), viewModel.uiState.value.state)

        steps.emit(SearchState.Results(listOf(savedTv)))
        advanceUntilIdle()
        assertEquals(SearchState.Results(listOf(savedTv)), viewModel.uiState.value.state)
    }

    @Test
    fun `clearing the text goes back to idle without a new search`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        viewModel.setQuery("")
        advanceUntilIdle()
        assertEquals(SearchState.Idle, viewModel.uiState.value.state)
        assertEquals(1, searcher.requests.size)
    }

    // ---- latest query wins ----

    @Test
    fun `a late answer of an older query never replaces the answer of the newer query`() = runTest {
        val slowFirst = MutableSharedFlow<SearchState>()
        val searcher = FakeSearcher { request ->
            if (request.query == "da") slowFirst else flow { emit(SearchState.Results(listOf(savedTv))) }
        }
        val viewModel = start(searcher)

        viewModel.setQuery("da")
        advanceUntilIdle()
        viewModel.setQuery("dark")
        advanceUntilIdle()
        slowFirst.emit(SearchState.Failed(emptyList())) // arrives too late
        advanceUntilIdle()

        assertEquals(SearchState.Results(listOf(savedTv)), viewModel.uiState.value.state)
        assertEquals("dark", viewModel.uiState.value.query)
    }

    @Test
    fun `starting a newer search cancels the older one`() = runTest {
        var olderSearchRunning = false
        val searcher = FakeSearcher { request ->
            if (request.query == "da") {
                flow {
                    olderSearchRunning = true
                    emit(SearchState.Loading(emptyList()))
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        olderSearchRunning = false
                    }
                }
            } else {
                flow { emit(SearchState.Results(emptyList())) }
            }
        }
        val viewModel = start(searcher)
        viewModel.setQuery("da")
        advanceUntilIdle()
        assertTrue(olderSearchRunning)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        assertFalse("the older search was cancelled", olderSearchRunning)
    }

    // ---- section and filters ----

    @Test
    fun `switching section searches again with the same text in the new section`() = runTest {
        val searcher = FakeSearcher()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(2, searcher.requests.size)
        val second = searcher.requests.last()
        assertEquals("dark", second.query)
        assertEquals(TitleKind.MOVIE, second.kind)
        assertEquals(listOf(savedMovie), second.loaded)
        assertEquals(TitleKind.MOVIE, viewModel.uiState.value.kind)
    }

    @Test
    fun `changing a filter searches again with the new filters`() = runTest {
        val searcher = FakeSearcher()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        val drama = Filters(genres = setOf("Drama"))
        preferences.setFilters(drama)
        advanceUntilIdle()

        assertEquals(listOf(Filters.NONE, drama), searcher.requests.map { it.filters })
        assertEquals(drama, viewModel.uiState.value.filters)
    }

    @Test
    fun `changing a filter while the query is empty does not search`() = runTest {
        val searcher = FakeSearcher()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences)
        val drama = Filters(genres = setOf("Drama"))
        preferences.setFilters(drama)
        advanceUntilIdle()
        assertTrue(searcher.requests.isEmpty())
        assertEquals(SearchState.Idle, viewModel.uiState.value.state)

        viewModel.setQuery("dark") // the first search already uses the new filters
        advanceUntilIdle()
        assertEquals(listOf(drama), searcher.requests.map { it.filters })
    }

    // ---- rotation ----

    @Test
    fun `after rotation the text comes back and the search runs again`() = runTest {
        val savedState = SavedStateHandle()
        val first = start(FakeSearcher(), savedState = savedState)
        first.setQuery("dark")
        advanceUntilIdle()

        val searcher = FakeSearcher { flow { emit(SearchState.Results(listOf(savedTv))) } }
        val second = start(searcher, savedState = savedState) // same SavedStateHandle = a recreated screen

        assertEquals("dark", second.uiState.value.query)
        assertEquals(listOf("dark"), searcher.requests.map { it.query })
        assertEquals(SearchState.Results(listOf(savedTv)), second.uiState.value.state)
    }

    // ---- mobile data consent: one search only, never remembered ----

    @Test
    fun `consent searches again with mobile data allowed`() = runTest {
        val searcher = FakeSearcher { flow { emit(SearchState.NeedsMobileDataConsent) } }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        viewModel.searchWithMobileData()
        advanceUntilIdle()

        assertEquals(listOf(false, true), searcher.requests.map { it.allowMobileData })
    }

    @Test
    fun `the inline mobile data action works from saved results shown off Wi-Fi`() = runTest {
        val saved = listOf(savedTv)
        val searcher = FakeSearcher { request ->
            flow { emit(if (request.allowMobileData) SearchState.Results(saved) else SearchState.Results(saved, offersMobileData = true)) }
        }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        assertEquals(SearchState.Results(saved, offersMobileData = true), viewModel.uiState.value.state)

        viewModel.searchWithMobileData()
        advanceUntilIdle()

        assertEquals(listOf(false, true), searcher.requests.map { it.allowMobileData })
        assertEquals(SearchState.Results(saved), viewModel.uiState.value.state)
    }

    @Test
    fun `a new text, a filter change or a section change asks again`() = runTest {
        val searcher = FakeSearcher()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        viewModel.searchWithMobileData()
        advanceUntilIdle()

        viewModel.setQuery("darker")
        advanceUntilIdle()
        assertFalse("new text", searcher.requests.last().allowMobileData)

        viewModel.searchWithMobileData()
        advanceUntilIdle()
        preferences.setFilters(Filters(genres = setOf("Drama")))
        advanceUntilIdle()
        assertFalse("filter change", searcher.requests.last().allowMobileData)

        viewModel.searchWithMobileData()
        advanceUntilIdle()
        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertFalse("section change", searcher.requests.last().allowMobileData)
    }

    @Test
    fun `consent is not restored after rotation`() = runTest {
        val savedState = SavedStateHandle()
        val first = start(FakeSearcher(), savedState = savedState)
        first.setQuery("dark")
        advanceUntilIdle()
        first.searchWithMobileData()
        advanceUntilIdle()

        val searcher = FakeSearcher()
        start(searcher, savedState = savedState)

        assertEquals(listOf(false), searcher.requests.map { it.allowMobileData })
    }

    @Test
    fun `cancel keeps the screen on the skipped message without searching`() = runTest {
        val searcher = FakeSearcher { flow { emit(SearchState.NeedsMobileDataConsent) } }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        viewModel.declineMobileData()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mobileDeclined)
        assertEquals(1, searcher.requests.size)
    }

    @Test
    fun `the skipped message goes away with the next text`() = runTest {
        val searcher = FakeSearcher { flow { emit(SearchState.NeedsMobileDataConsent) } }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        viewModel.declineMobileData()
        advanceUntilIdle()

        viewModel.setQuery("darker")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.mobileDeclined)
    }

    // ---- retry ----

    @Test
    fun `retry runs the same search again`() = runTest {
        val searcher = FakeSearcher { flow { emit(SearchState.Failed(emptyList())) } }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, searcher.requests.size)
        assertEquals(searcher.requests[0], searcher.requests[1])
    }

    @Test
    fun `retry without a query does nothing`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)
        viewModel.retry()
        advanceUntilIdle()
        assertTrue(searcher.requests.isEmpty())
    }

    // ---- the search only runs once the user pauses typing ----

    private val pause = SearchViewModel.QUERY_DEBOUNCE_MILLIS

    private fun FakeSearcher.queries() = requests.map { it.query }

    @Test
    fun `the pause is 400 ms`() {
        assertEquals(400L, SearchViewModel.QUERY_DEBOUNCE_MILLIS)
    }

    @Test
    fun `typed text shows at once but nothing is searched before the pause is over`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)

        viewModel.setQuery("dark")
        runCurrent()
        advanceTimeBy(pause - 1)

        assertEquals("dark", viewModel.uiState.value.query)
        assertTrue(searcher.requests.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("dark"), searcher.queries())
    }

    @Test
    fun `rapid keystrokes start one search with the final text`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)

        listOf("d", "da", "dar", "dark").forEach {
            viewModel.setQuery(it)
            advanceTimeBy(100) // faster than the pause
        }
        advanceUntilIdle()

        assertEquals(listOf("dark"), searcher.queries())
    }

    @Test
    fun `every keystroke restarts the wait`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)

        viewModel.setQuery("da")
        advanceTimeBy(pause - 100)
        viewModel.setQuery("dar")
        advanceTimeBy(pause - 100) // 300 ms after the last key: still waiting
        runCurrent()
        assertTrue(searcher.requests.isEmpty())

        advanceTimeBy(100)
        runCurrent()
        assertEquals(listOf("dar"), searcher.queries())
    }

    @Test
    fun `text typed after a finished search waits for its own pause`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        viewModel.setQuery("darkness")
        runCurrent()
        advanceTimeBy(pause - 1)
        assertEquals(listOf("dark"), searcher.queries())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("dark", "darkness"), searcher.queries())
    }

    @Test
    fun `clearing the field goes idle at once without waiting for the pause`() = runTest {
        val searcher = FakeSearcher { flow { emit(SearchState.Results(listOf(savedTv))) } }
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()
        assertEquals(SearchState.Results(listOf(savedTv)), viewModel.uiState.value.state)

        viewModel.setQuery("")
        runCurrent() // no virtual time passes

        assertEquals(SearchState.Idle, viewModel.uiState.value.state)
        assertEquals("", viewModel.uiState.value.query)
        advanceUntilIdle()
        assertEquals(1, searcher.requests.size)
    }

    @Test
    fun `clearing the field during the pause means no search at all`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)

        viewModel.setQuery("dark")
        advanceTimeBy(100)
        viewModel.setQuery("")
        advanceUntilIdle()

        assertTrue(searcher.requests.isEmpty())
        assertEquals(SearchState.Idle, viewModel.uiState.value.state)
    }

    @Test
    fun `the same text typed again does not search again`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        viewModel.setQuery("darks")
        advanceTimeBy(100)
        viewModel.setQuery("dark") // back to what was already searched, inside the pause
        advanceUntilIdle()

        assertEquals(listOf("dark"), searcher.queries())
    }

    @Test
    fun `the same text set twice in a row searches once`() = runTest {
        val searcher = FakeSearcher()
        val viewModel = start(searcher)

        viewModel.setQuery("dark")
        viewModel.setQuery("dark")
        advanceUntilIdle()

        assertEquals(1, searcher.requests.size)
    }

    @Test
    fun `a new section searches at once without a typing pause`() = runTest {
        val searcher = FakeSearcher()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(searcher, preferences)
        viewModel.setQuery("dark")
        advanceUntilIdle()

        preferences.setKind(TitleKind.MOVIE)
        runCurrent() // no virtual time passes

        assertEquals(listOf(TitleKind.TV, TitleKind.MOVIE), searcher.requests.map { it.kind })
    }

    @Test
    fun `a restored text is searched exactly when the pause is over, without any typing`() = runTest {
        val searcher = FakeSearcher()
        start(searcher, savedState = SavedStateHandle(mapOf("search_query" to "dark")), letTimePass = false)

        advanceTimeBy(pause - 1)
        runCurrent()
        assertTrue(searcher.requests.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("dark"), searcher.queries())
    }
}
