package com.tvguide.app.ui.home

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchUiState
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Row titles on Home. The row of the titles the user liked is called "Your picks"; the Liked page keeps "Liked". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class HomeRowTitlesTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private fun showHome(state: HomeUiState, actions: HomeActions = this.actions) {
        compose.setContent {
            TvGuideTheme {
                HomeScreen(
                    state = state, search = SearchUiState(), actions = actions, searchActions = SearchActions(),
                    gridState = rememberLazyGridState(), scrollDistance = ScrollDistanceState(),
                )
            }
        }
    }

    private val likedState = HomeUiState(
        isScanning = false,
        liked = listOf(FavouriteItem(title("tt1", "Silo"), EpisodeInfo.NONE)),
    )

    @Test
    fun `the liked row on Home is titled Your picks`() {
        showHome(likedState)
        compose.onNodeWithText("Your picks").assertExists()
    }

    @Test
    fun `Home no longer has a row titled Liked`() {
        showHome(likedState)
        compose.onAllNodesWithText("Liked").assertCountEquals(0)
    }

    @Test
    fun `with nothing liked the Your picks row is hidden, not shown empty`() {
        showHome(HomeUiState(isScanning = false))
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
        compose.onAllNodesWithText("Tap the thumbs up on any title to add it here.").assertCountEquals(0)
    }

    @Test
    fun `Home cards keep their thumbs up button`() {
        showHome(likedState)
        compose.onAllNodesWithContentDescription("Remove Silo from Liked").onFirst().assertExists()
    }

    private val becauseState = likedState.copy(
        becauseRows = listOf(BecauseRow(title("tt1", "Silo"), listOf(title("tt9", "Severance")))),
        becauseRowsForSeeAll = listOf(BecauseRow(title("tt1", "Silo"), listOf(title("tt9", "Severance")))),
        top = listOf(title("tt7", "Andor")),
    )

    @Test
    fun `other Home row titles are unchanged`() {
        showHome(becauseState)
        compose.onNodeWithText("Top shows").assertExists()
        compose.onAllNodesWithText("Because you liked", substring = true).onFirst().assertExists()
    }

    @Test
    fun `See all of Your picks asks to open the Liked list`() {
        val opened = mutableListOf<SeeAllList>()
        showHome(likedState, actions.copy(onSeeAll = { opened += it }))
        compose.onAllNodesWithText("See all").onFirst().performClick()
        assertEquals(listOf(SeeAllList.LIKED), opened)
    }

    @Test
    fun `Because you liked See all cards keep their Like thumb`() {
        compose.setContent {
            TvGuideTheme { SeeAllScreen(state = becauseState, likedId = "tt1", actions = actions, onBack = {}) }
        }
        compose.onNodeWithContentDescription("Like Severance").assertExists()
    }
}
