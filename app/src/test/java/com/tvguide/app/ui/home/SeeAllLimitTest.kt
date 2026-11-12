package com.tvguide.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.CatalogPageSource
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TopPage
import com.tvguide.app.domain.scan.TopPager
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

private fun numbered(range: IntRange): List<Title> = range.map { title("tt$it", "Title $it") }

/** Pure rule: every See all list shows at most 500 titles (owner 2026-11-08). */
class SeeAllLimitRuleTest {
    @Test
    fun `the limit is 500`() {
        assertEquals(500, SeeAllLimit.MAX_TITLES)
    }

    @Test
    fun `a longer list is cut to the first 500 in order`() {
        val result = SeeAllLimit.cap(numbered(0 until 650))
        assertEquals(500, result.size)
        assertEquals("tt0", result.first().id)
        assertEquals("tt499", result.last().id)
    }

    @Test
    fun `exactly 500, fewer and none are left alone`() {
        assertEquals(500, SeeAllLimit.cap(numbered(0 until 500)).size)
        assertEquals(499, SeeAllLimit.cap(numbered(0 until 499)).size)
        assertEquals(0, SeeAllLimit.cap(emptyList<Title>()).size)
    }
}

/** The lazily loading Top list stops at the limit: nothing more is requested once 500 titles are there. */
@OptIn(ExperimentalCoroutinesApi::class)
class SeeAllTopLimitTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private class CountingPages(private val answer: List<Title> = emptyList()) : CatalogPageSource {
        var calls = 0
        override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
            calls++
            return TopPage(answer, isLast = answer.isEmpty())
        }
    }

    private var pages = CountingPages()
    private val network = FakeNetwork(onWifi = true)
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))

    private suspend fun viewModelWithSaved(count: Int): SeeAllTopViewModel {
        val cache = InMemoryTitleCache()
        cache.replaceAll(TitleKind.TV, numbered(0 until count))
        return SeeAllTopViewModel(
            FakeUserPreferencesStore(UserPreferences(kind = TitleKind.TV)),
            TopPager(pages, null, cache, network, clock),
            cache,
            TasteRepository(InMemoryTasteStore(), clock),
            network,
            SavedStateHandle(),
        )
    }

    @Test
    fun `more than 500 saved titles are cut to 500 and nothing more is loaded`() = runTest {
        val viewModel = viewModelWithSaved(540)
        advanceUntilIdle()

        viewModel.onNearBottom()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(500, state.titles.size)
        assertEquals("tt499", state.titles.last().id)
        assertFalse("at the limit there is nothing more to load", state.hasMore)
        assertEquals(0, pages.calls)
    }

    @Test
    fun `490 saved plus a page of 30 ends at exactly 500 and nothing more is fetched`() = runTest {
        pages = CountingPages(numbered(490 until 520))
        val viewModel = viewModelWithSaved(490)
        advanceUntilIdle()

        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()
        viewModel.onNearBottom()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(500, state.titles.size)
        assertEquals("tt499", state.titles.last().id)
        assertFalse(state.hasMore)
        assertEquals("only the first request went to the network", 1, pages.calls)
    }

    @Test
    fun `below the limit loading is still allowed`() = runTest {
        val viewModel = viewModelWithSaved(300)
        advanceUntilIdle()

        viewModel.onNearBottom()
        advanceUntilIdle()

        assertEquals(300, viewModel.uiState.value.titles.size)
        assertEquals("the pager was asked for the next page", 1, pages.calls)
    }
}

/** The limit is an internal rule: no See all screen ever mentions it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SeeAllLimitNotShownTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private fun assertNoLimitText() {
        for (word in listOf("limit", "maximum", "max ", "of 500", "showing")) {
            compose.onAllNodes(hasText(word, substring = true, ignoreCase = true)).assertCountEquals(0)
        }
    }

    @Test
    fun `Top grid at the limit shows no limit text`() {
        compose.setContent {
            TvGuideTheme {
                SeeAllTopContent(SeeAllTopUiState(titles = numbered(0 until 500), hasMore = false), emptySet(), SeeAllTopActions())
            }
        }
        assertNoLimitText()
    }

    @Test
    fun `Because grid with more than 500 titles shows only the first 500 and no limit text`() {
        val row = BecauseRow(title("tt-liked", "Silo"), numbered(0 until 540))
        val state = HomeUiState(isScanning = false, becauseRows = listOf(row), becauseRowsForSeeAll = listOf(row))
        compose.setContent { TvGuideTheme { SeeAllScreen(state, "tt-liked", actions, onBack = {}) } }

        compose.onNode(hasScrollAction()).performScrollToIndex(499)
        compose.onNodeWithContentDescription("Like Title 499").assertExists()
        compose.onAllNodes(hasText("Title 505", substring = true)).assertCountEquals(0)
        assertNoLimitText()
    }

    @Test
    fun `For you grid with more than 500 titles shows only the first 500 and no limit text`() {
        val state = HomeUiState(isScanning = false, forYou = numbered(0 until 540), forYouForSeeAll = numbered(0 until 540))
        compose.setContent { TvGuideTheme { SeeAllForYouScreen(state, actions, onBack = {}) } }

        compose.onNode(hasScrollAction()).performScrollToIndex(499)
        compose.onNodeWithContentDescription("Like Title 499").assertExists()
        compose.onAllNodes(hasText("Title 505", substring = true)).assertCountEquals(0)
        assertNoLimitText()
    }
}
