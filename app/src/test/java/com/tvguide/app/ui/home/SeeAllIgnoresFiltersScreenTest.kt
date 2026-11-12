package com.tvguide.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.TopPager
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import com.tvguide.app.domain.scan.CatalogPageSource
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TopPage
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * A See all page never applies filters, so it never says anything about them: no "Filtered by: ..." and no
 * "No filters applied" line, whatever the Home filters are. It shows the full list of its own state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SeeAllIgnoresFiltersScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private val silo = title("tt-liked", "Silo", genres = listOf("Sci-Fi"))
    private val netflixShow = title("c1", "Netflix Show", service = Service.NETFLIX, genres = listOf("Sci-Fi"))
    private val hboShow = title("c2", "HBO Show", service = Service.HBO, genres = listOf("Sci-Fi"))

    /** The Home row was filtered down to one show; the See all list holds both (see HomeViewModelSeeAllFiltersTest). */
    private fun homeState(filters: Filters) = HomeUiState(
        isScanning = false,
        filters = filters,
        becauseRows = listOf(BecauseRow(silo, listOf(netflixShow))),
        becauseRowsForSeeAll = listOf(BecauseRow(silo, listOf(netflixShow, hboShow))),
        forYou = listOf(netflixShow),
        forYouForSeeAll = listOf(netflixShow, hboShow),
    )

    private val netflixOnly = Filters(services = setOf(Service.NETFLIX), genres = setOf("Sci-Fi"))

    private fun assertNoFilterText() {
        compose.onAllNodesWithText("No filters applied", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Filtered by", substring = true).assertCountEquals(0)
    }

    @Test
    fun `Because see all shows no filter line when filters are active and lists the full row`() {
        compose.setContent { TvGuideTheme { SeeAllScreen(homeState(netflixOnly), "tt-liked", actions, onBack = {}) } }
        assertNoFilterText()
        compose.onNodeWithText("Netflix Show", substring = true).assertExists()
        compose.onNodeWithText("HBO Show", substring = true).assertExists()
    }

    @Test
    fun `Because see all shows no filter line when no filters are active`() {
        compose.setContent { TvGuideTheme { SeeAllScreen(homeState(Filters.NONE), "tt-liked", actions, onBack = {}) } }
        assertNoFilterText()
    }

    @Test
    fun `For you see all shows no filter line and lists the full row`() {
        compose.setContent { TvGuideTheme { SeeAllForYouScreen(homeState(netflixOnly), actions, onBack = {}) } }
        assertNoFilterText()
        compose.onNodeWithText("HBO Show", substring = true).assertExists()
    }

    @Test
    fun `For you see all shows no filter line when no filters are active`() {
        compose.setContent { TvGuideTheme { SeeAllForYouScreen(homeState(Filters.NONE), actions, onBack = {}) } }
        assertNoFilterText()
    }

    @Test
    fun `Top see all shows no filter line with and without filters`() {
        val pages = object : CatalogPageSource {
            override suspend fun fetchPage(request: ScanRequest.Top, page: Int) = TopPage(emptyList(), isLast = true)
        }
        val network = FakeNetwork()
        val cache = InMemoryTitleCache()
        val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
        val viewModel = SeeAllTopViewModel(
            FakeUserPreferencesStore(UserPreferences(kind = TitleKind.TV)),
            TopPager(pages, null, cache, network, clock), cache,
            TasteRepository(InMemoryTasteStore(), clock), network, SavedStateHandle(),
        )
        compose.setContent {
            TvGuideTheme { SeeAllTopScreen(homeState(netflixOnly), actions, onBack = {}, viewModel = viewModel) }
        }
        assertNoFilterText()
    }
}
