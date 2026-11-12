package com.tvguide.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The filter line of a See all page is shown only when filters are really applied (owner 2026-11-12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SeeAllFilterSummaryTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private val silo = title("tt-liked", "Silo", genres = listOf("Sci-Fi"))
    private val other = title("c1", "Other", genres = listOf("Sci-Fi"))

    private fun state(filters: Filters) = HomeUiState(
        isScanning = false,
        filters = filters,
        becauseRows = listOf(BecauseRow(silo, listOf(other))),
        forYou = listOf(other),
    )

    @Test
    fun `Because page without filters shows no filter line`() {
        compose.setContent { TvGuideTheme { SeeAllScreen(state(Filters.NONE), "tt-liked", actions, onBack = {}) } }
        compose.onAllNodesWithText("No filters applied").assertCountEquals(0)
        compose.onAllNodesWithText("Filtered by", substring = true).assertCountEquals(0)
    }

    @Test
    fun `For you page without filters shows no filter line`() {
        compose.setContent { TvGuideTheme { SeeAllForYouScreen(state(Filters.NONE), actions, onBack = {}) } }
        compose.onAllNodesWithText("No filters applied").assertCountEquals(0)
    }

    @Test
    fun `Because page with filters names them`() {
        val filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Sci-Fi"))
        compose.setContent { TvGuideTheme { SeeAllScreen(state(filters), "tt-liked", actions, onBack = {}) } }
        compose.onNodeWithText("Filtered by: Netflix, Sci-Fi").assertExists()
    }
}
