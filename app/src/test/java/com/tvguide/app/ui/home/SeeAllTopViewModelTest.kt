package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.CatalogPageSource
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TopPage
import com.tvguide.app.domain.scan.TopPager
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Page source double keyed by (kind, page). Unscripted pages are empty and last. [gate] holds answers back. */
private class ScriptedPages : CatalogPageSource {
    private val answers = mutableMapOf<Pair<TitleKind, Int>, Result<TopPage>>()
    val calls = mutableListOf<Pair<TitleKind, Int>>()
    val requests = mutableListOf<ScanRequest.Top>()
    var gate: CompletableDeferred<Unit>? = null

    fun page(kind: TitleKind, number: Int, titles: List<Title>, isLast: Boolean = false) {
        answers[kind to number] = Result.success(TopPage(titles, isLast))
    }

    fun fail(kind: TitleKind, number: Int) {
        answers[kind to number] = Result.failure(IOException("offline"))
    }

    override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
        calls += request.kind to page
        requests += request
        gate?.await()
        return (answers[request.kind to page] ?: Result.success(TopPage(emptyList(), isLast = true))).getOrThrow()
    }
}

/** The scan already fetched pages 0 until MAX_PAGES; lazy loading starts right after them. */
private val FIRST = CinemetaTopSource.MAX_PAGES

private fun shows(range: IntRange, kind: TitleKind = TitleKind.TV, genre: String = "Drama") =
    range.map { title("tt$it", kind = kind, genres = listOf(genre)) }

/**
 * The See all (Top) list loads more titles by itself when the screen says it is near the bottom
 * (`onNearBottom`). The ViewModel only decides WHEN to load and what the screen shows; WHAT is loaded is `TopPager`
 * (tested separately, used for real here). The next page number lives in SavedStateHandle ("top_next_page").
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SeeAllTopViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val pages = ScriptedPages()
    private val network = FakeNetwork(onWifi = true)
    private val preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.TV))
    private val cache = InMemoryTitleCache()
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))

    private val taste = TasteRepository(InMemoryTasteStore(), clock)

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        SeeAllTopViewModel(preferences, TopPager(pages, null, cache, network, clock), cache, taste, network, savedState)

    @Test
    fun `nothing is loaded until the screen is near the bottom`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(pages.calls.isEmpty())
        assertEquals(emptyList<Title>(), viewModel.uiState.value.titles)
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.hasMore)
    }

    @Test
    fun `near the bottom the first lazy page follows the pages of the scan and its titles are added`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(listOf(TitleKind.TV to FIRST), pages.calls)
        assertEquals((0..29).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `the skeleton row shows while a page is loading`() = runTest {
        pages.gate = CompletableDeferred()
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoading)
        pages.gate!!.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `scrolling near the bottom again while loading does not start a second load`() = runTest {
        pages.gate = CompletableDeferred()
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        viewModel.onNearBottom()
        advanceUntilIdle()
        pages.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, pages.calls.size)
    }

    @Test
    fun `the second time near the bottom continues with the next page and keeps the first titles`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        pages.page(TitleKind.TV, FIRST + 1, shows(30..59))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(listOf(TitleKind.TV to FIRST, TitleKind.TV to FIRST + 1), pages.calls)
        assertEquals((0..59).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `the next page number is kept in the saved state for rotation and process death`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val savedState = SavedStateHandle()
        val viewModel = viewModel(savedState)
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(FIRST + 1, savedState.get<Int>("top_next_page"))
    }

    @Test
    fun `a restored next page number is used instead of starting at the first lazy page again`() = runTest {
        pages.page(TitleKind.TV, FIRST + 3, shows(100..129))
        val viewModel = viewModel(SavedStateHandle(mapOf("top_next_page" to FIRST + 3)))
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(listOf(TitleKind.TV to FIRST + 3), pages.calls)
    }

    @Test
    fun `titles already saved by the scan are not shown twice`() = runTest {
        cache.replaceAll(TitleKind.TV, shows(0..9))
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals((0..29).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `at the end of the catalog there is no more and near the bottom does nothing`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..9), isLast = true)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.hasMore)
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(1, pages.calls.size)
    }

    @Test
    fun `reaching the page cap also means no more`() = runTest {
        val viewModel = viewModel(SavedStateHandle(mapOf("top_next_page" to TopPager.MAX_PAGES)))
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(pages.calls.isEmpty())
        assertFalse(viewModel.uiState.value.hasMore)
    }

    @Test
    fun `loading the last allowed page sets no more and keeps the page number at the cap`() = runTest {
        pages.page(TitleKind.TV, TopPager.MAX_PAGES - 1, shows(0..29))
        val savedState = SavedStateHandle(mapOf("top_next_page" to TopPager.MAX_PAGES - 1))
        val viewModel = viewModel(savedState)
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(30, viewModel.uiState.value.titles.size)
        assertFalse(viewModel.uiState.value.hasMore)
        assertEquals(TopPager.MAX_PAGES, savedState.get<Int>("top_next_page"))
    }

    @Test
    fun `off Wi-Fi nothing is loaded and the screen is told to show the note`() = runTest {
        network.onWifi = false
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(pages.calls.isEmpty())
        assertTrue(viewModel.uiState.value.offWifi)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.failed)
    }

    @Test
    fun `the Wi-Fi note goes away when Wi-Fi is back`() = runTest {
        network.onWifi = false
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.offWifi)
        network.onWifi = true
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.offWifi)
    }

    @Test
    fun `a failed page shows an error, keeps the titles and Retry asks for the same page`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        pages.fail(TitleKind.TV, FIRST + 1)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.failed)
        assertEquals(30, viewModel.uiState.value.titles.size)

        pages.page(TitleKind.TV, FIRST + 1, shows(30..59))
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(listOf(FIRST, FIRST + 1, FIRST + 1), pages.calls.map { it.second })
        assertFalse(viewModel.uiState.value.failed)
        assertEquals(60, viewModel.uiState.value.titles.size)
    }

    @Test
    fun `after a failure near the bottom does not retry by itself`() = runTest {
        pages.fail(TitleKind.TV, FIRST)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(1, pages.calls.size) // otherwise a broken connection would loop forever
        assertTrue(viewModel.uiState.value.failed)
    }

    @Test
    fun `a filter change does not clear the list or restart lazy loading`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        pages.page(TitleKind.TV, FIRST + 1, shows(30..59))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()

        preferences.setFilters(Filters(genres = setOf("Comedy"))) // See all ignores filters
        advanceUntilIdle()
        assertEquals((0..29).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })

        viewModel.onNearBottom()
        advanceUntilIdle()
        // Loading simply continues with the next page (not back at the first lazy page).
        assertEquals(listOf(FIRST, FIRST + 1), pages.calls.map { it.second })
        assertEquals((0..59).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `loading asks for the general top list whatever the service and genre filters are`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        preferences.setFilters(Filters(services = setOf(Service.NETFLIX), genres = setOf("Comedy", "Horror")))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()

        assertEquals(listOf(ScanRequest.Top(TitleKind.TV, null)), pages.requests)
    }

    @Test
    fun `a section change clears the loaded titles and starts again at the first lazy page of the new section`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        pages.page(TitleKind.MOVIE, FIRST, shows(500..529, TitleKind.MOVIE))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()

        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(emptyList<Title>(), viewModel.uiState.value.titles)

        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(TitleKind.MOVIE to FIRST, pages.calls.last())
        assertEquals((500..529).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `a load still running when the filters change still adds its titles`() = runTest {
        pages.gate = CompletableDeferred()
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()

        preferences.setFilters(Filters(genres = setOf("Comedy")))
        advanceUntilIdle()
        pages.gate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals((0..29).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `titles that do not match the filters are still shown`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29, genre = "Drama") + shows(30..59, genre = "Comedy"), isLast = true)
        preferences.setFilters(Filters(genres = setOf("Comedy")))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals((0..59).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `when Wi-Fi comes back loading waits for the next time near the bottom`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        network.onWifi = false
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        network.onWifi = true
        advanceUntilIdle()
        assertTrue(pages.calls.isEmpty())
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(listOf(TitleKind.TV to FIRST), pages.calls)
    }

    @Test
    fun `retry off Wi-Fi shows the Wi-Fi note and not a failure`() = runTest {
        pages.fail(TitleKind.TV, FIRST)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.failed)
        network.onWifi = false
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(1, pages.calls.size)
        assertTrue(viewModel.uiState.value.offWifi)
        assertFalse(viewModel.uiState.value.failed)
    }

    @Test
    fun `retry when nothing failed does nothing`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.retry()
        advanceUntilIdle()
        assertTrue(pages.calls.isEmpty())
        assertEquals(emptyList<Title>(), viewModel.uiState.value.titles)
    }

    @Test
    fun `a filter change does not clear an earlier failure`() = runTest {
        pages.fail(TitleKind.TV, FIRST)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.failed)
        preferences.setFilters(Filters(genres = setOf("Comedy")))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.failed) // Retry is the only way out, as before
    }

    @Test
    fun `a section change clears an earlier failure`() = runTest {
        pages.fail(TitleKind.TV, FIRST)
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.failed)
    }

    // ---- the full list: scan titles from the cache + lazy extras ----

    @Test
    fun `the state says the saved titles were read, even when there are none`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.savedTitlesLoaded)
        assertTrue(viewModel.uiState.value.titles.isEmpty())
    }

    @Test
    fun `the saved scan titles are shown at once without scrolling, in their order`() = runTest {
        cache.replaceAll(TitleKind.TV, shows(0..9))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals((0..9).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
        assertTrue(pages.calls.isEmpty())
    }

    @Test
    fun `scan titles that are not relevant are hidden but the filters are not applied`() = runTest {
        cache.replaceAll(
            TitleKind.TV,
            listOf(
                title("ok", genres = listOf("Comedy")),
                title("ended", genres = listOf("Comedy"), isEnded = true),
                title("wrong-genre", genres = listOf("Drama")),
            ),
        )
        preferences.setFilters(Filters(genres = setOf("Comedy")))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("ok", "wrong-genre"), viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `lazy extras come after the scan titles`() = runTest {
        cache.replaceAll(TitleKind.TV, shows(0..4))
        pages.page(TitleKind.TV, FIRST, shows(100..129))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals((0..4).map { "tt$it" } + (100..129).map { "tt$it" }, viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `scrolling while the new section is still reading the cache does not load the old section`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowCache = object : com.tvguide.app.domain.scan.TitleCache by cache {
            override suspend fun load(kind: TitleKind): List<Title> {
                if (kind == TitleKind.MOVIE) gate.await()
                return cache.load(kind)
            }
        }
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        pages.page(TitleKind.MOVIE, FIRST, shows(500..529, TitleKind.MOVIE))
        val viewModel = SeeAllTopViewModel(preferences, TopPager(pages, null, cache, network, clock), slowCache, taste, network, SavedStateHandle())
        advanceUntilIdle()

        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle() // the collector now waits for the movie cache
        viewModel.onNearBottom()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(TitleKind.MOVIE to FIRST), pages.calls)
    }

    // ---- disliked titles: same rule as the Top row (DislikeRules.hideDisliked) ----

    @Test
    fun `a disliked lazily loaded title is hidden by default`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        taste.toggleDislike(title("tt5"))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(29, viewModel.uiState.value.titles.size)
        assertFalse("tt5" in viewModel.uiState.value.titles.map { it.id })
    }

    @Test
    fun `a disliked saved scan title is hidden by default`() = runTest {
        cache.replaceAll(TitleKind.TV, shows(0..9))
        taste.toggleDislike(title("tt3"))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertFalse("tt3" in viewModel.uiState.value.titles.map { it.id })
        assertEquals(9, viewModel.uiState.value.titles.size)
    }

    @Test
    fun `with Show disliked on disliked titles are shown and listed as disliked`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        taste.toggleDislike(title("tt5"))
        preferences.setFilters(Filters(showDisliked = true))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertTrue("tt5" in viewModel.uiState.value.titles.map { it.id })
        assertEquals(setOf("tt5"), viewModel.uiState.value.dislikedIds)
    }

    @Test
    fun `toggling Show disliked changes what is shown without starting over`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        taste.toggleDislike(title("tt5"))
        val savedState = SavedStateHandle()
        val viewModel = viewModel(savedState)
        viewModel.onNearBottom()
        advanceUntilIdle()
        assertEquals(29, viewModel.uiState.value.titles.size)

        preferences.setFilters(Filters(showDisliked = true))
        advanceUntilIdle()

        assertEquals(30, viewModel.uiState.value.titles.size)
        assertEquals(FIRST + 1, savedState.get<Int>("top_next_page")) // pagination was not reset
        assertEquals(1, pages.calls.size)
    }

    @Test
    fun `disliking a title while the list is open hides it at once`() = runTest {
        pages.page(TitleKind.TV, FIRST, shows(0..29))
        val viewModel = viewModel()
        viewModel.onNearBottom()
        advanceUntilIdle()
        taste.toggleDislike(title("tt7"))
        advanceUntilIdle()
        assertFalse("tt7" in viewModel.uiState.value.titles.map { it.id })
    }
}
