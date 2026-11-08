package com.tvguide.app.ui.home

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.domain.suggest.RefreshOutcome
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchUiState
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val REFRESH = "Show different suggestions"

/**
 * Home: the small refresh icon on the Top row, each "Because you liked" row and the new "For you" row, and the
 * For you row itself (between the Because rows and Top; shown only when it has titles).
 */
@RunWith(RobolectricTestRunner::class)
abstract class HomeRefreshIconTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val noActions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private val messages = mutableListOf<String>()

    private fun showHome(state: HomeUiState, actions: HomeActions = noActions) {
        compose.setContent {
            TvGuideTheme {
                HomeScreen(
                    state = state, search = SearchUiState(), actions = actions, searchActions = SearchActions(),
                    gridState = rememberLazyGridState(), scrollDistance = ScrollDistanceState(),
                    onShowMessage = { messages += it },
                )
            }
        }
    }

    private fun shows(prefix: String, count: Int): List<Title> = (1..count).map { title("$prefix$it", "$prefix $it") }

    private val silo = title("l1", "Silo")
    private val full = HomeUiState(
        isScanning = false,
        liked = listOf(FavouriteItem(silo, EpisodeInfo.NONE), FavouriteItem(title("l2", "Andor"), EpisodeInfo.NONE)),
        becauseRows = listOf(BecauseRow(silo, shows("b", 5))),
        forYou = shows("f", 15),
        top = shows("t", 15),
    )

    private fun refreshIcons() = compose.onAllNodesWithContentDescription(REFRESH)

    @Test
    fun `Top, the Because row and For you each have a refresh icon`() {
        showHome(full)
        refreshIcons().assertCountEquals(3)
    }

    @Test
    fun `without For you titles there are only the other refresh icons`() {
        showHome(full.copy(forYou = emptyList()))
        refreshIcons().assertCountEquals(2)
    }

    @Test
    fun `the icon has a 48dp touch target`() {
        showHome(full)
        refreshIcons()[0].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `the touch target reaches beyond the small icon without making the header wider`() {
        val asked = mutableListOf<String>()
        showHome(full, noActions.copy(onRefreshTop = { asked += "top"; RefreshOutcome.NoOtherSuggestions }))
        val target = refreshIcons()[2]
        target.performTouchInput { click(Offset(2f, height / 2f)) } // the far left edge of the 48dp target
        assertEquals(listOf("top"), asked)
    }

    @Test
    fun `the For you row has its title and subtitle, and sits between the Because rows and Top`() {
        showHome(full)
        compose.onNodeWithText("For you").assertExists()
        compose.onNodeWithText("Based on everything you liked").assertExists()

        fun y(text: String, substring: Boolean = false) =
            compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().first().boundsInRoot.top
        assertTrue(y("Because you liked", substring = true) < y("For you"))
        assertTrue(y("For you") < y("Top shows"))
    }

    @Test
    fun `no For you row without suggestions`() {
        showHome(full.copy(forYou = emptyList()))
        compose.onAllNodesWithText("For you").assertCountEquals(0)
        compose.onAllNodesWithText("Based on everything you liked").assertCountEquals(0)
    }

    @Test
    fun `tapping the icons asks to refresh the matching row`() {
        val asked = mutableListOf<String>()
        showHome(
            full,
            noActions.copy(
                onRefreshTop = { asked += "top"; RefreshOutcome.NoOtherSuggestions },
                onRefreshForYou = { asked += "forYou"; RefreshOutcome.NoOtherSuggestions },
                onRefreshBecause = { asked += "because:${it.id}"; RefreshOutcome.NoOtherSuggestions },
            ),
        )

        // Rows are in screen order: Because, For you, Top.
        refreshIcons()[0].performClick()
        refreshIcons()[1].performClick()
        refreshIcons()[2].performClick()

        assertEquals(listOf("because:l1", "forYou", "top"), asked)
    }

    @Test
    fun `See all of For you opens the For you list`() {
        val opened = mutableListOf<SeeAllList>()
        showHome(full, noActions.copy(onSeeAll = { opened += it }))
        // See all buttons in screen order: Your picks, Because (own callback), For you, Top.
        compose.onAllNodesWithText("See all")[2].performClick()
        assertEquals(listOf(SeeAllList.FOR_YOU), opened)
    }

    // ---- feedback after a refresh ----

    private val updatedActions = noActions.copy(
        onRefreshTop = { RefreshOutcome.Updated(10) },
        onRefreshForYou = { RefreshOutcome.Updated(1) },
        onRefreshBecause = { RefreshOutcome.NoOtherSuggestions },
    )

    @Test
    fun `after a refresh only that row says how many suggestions are new, for 2 and a half seconds`() {
        showHome(full, updatedActions)

        refreshIcons()[2].performClick() // Top

        compose.onNodeWithText("Updated - 10 new suggestions").assertExists()
        compose.onAllNodesWithText("Updated", substring = true).assertCountEquals(1)
        compose.mainClock.advanceTimeBy(1_000) // the click itself already used the animation time
        compose.onNodeWithText("Updated - 10 new suggestions").assertExists()
        compose.mainClock.advanceTimeBy(1_600)
        compose.onAllNodesWithText("Updated", substring = true).assertCountEquals(0)
    }

    @Test
    fun `one new title uses the singular`() {
        showHome(full, updatedActions)
        refreshIcons()[1].performClick() // For you
        compose.onNodeWithText("Updated - 1 new suggestion").assertExists()
    }

    @Test
    fun `when nothing differs a message is shown and no Updated subtitle appears`() {
        showHome(full, updatedActions)
        refreshIcons()[0].performClick() // the Because row answers NoOtherSuggestions
        compose.waitForIdle()

        assertEquals(listOf("No other suggestions right now"), messages)
        compose.onAllNodesWithText("Updated", substring = true).assertCountEquals(0)
    }

    @Test
    fun `an update shows no message`() {
        showHome(full, updatedActions)
        refreshIcons()[2].performClick()
        compose.waitForIdle()
        assertTrue(messages.isEmpty())
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h2400dp-port")
class HomeRefreshIconPhoneTest : HomeRefreshIconTestBase()

@Config(sdk = [34], qualifiers = "w1280dp-h2400dp")
class HomeRefreshIconTabletTest : HomeRefreshIconTestBase()
