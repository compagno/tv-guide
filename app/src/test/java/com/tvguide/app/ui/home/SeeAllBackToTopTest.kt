package com.tvguide.app.ui.home

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onRoot
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val BACK_TO_TOP = "Back to top"

private fun manyTitles(count: Int): List<Title> = (0 until count).map { title("tt$it", "Title $it") }

/**
 * Every See all grid (Top, For you, Because you liked) has the same Back to top arrow as Home: it appears once the
 * user scrolled further than 700dp (`BackToTopPolicy`), sits at the top right, and a tap jumps back to the first row.
 */
@RunWith(RobolectricTestRunner::class)
abstract class SeeAllBackToTopTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private val titles = manyTitles(120)
    private val homeState = HomeUiState(
        isScanning = false,
        becauseRows = listOf(BecauseRow(title("tt-liked", "Silo"), titles)),
        becauseRowsForSeeAll = listOf(BecauseRow(title("tt-liked", "Silo"), titles)),
        forYou = titles,
        forYouForSeeAll = titles,
    )

    private fun showTop() {
        compose.setContent {
            TvGuideTheme { SeeAllTopContent(SeeAllTopUiState(titles = titles, hasMore = false), emptySet(), SeeAllTopActions()) }
        }
    }

    private fun showBecause() {
        compose.setContent { TvGuideTheme { SeeAllScreen(homeState, "tt-liked", actions, onBack = {}) } }
    }

    private fun showForYou() {
        compose.setContent { TvGuideTheme { SeeAllForYouScreen(homeState, actions, onBack = {}) } }
    }

    private fun scrollFarDown() {
        repeat(5) { compose.onNode(hasScrollAction()).performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.1f) } }
        compose.waitForIdle()
    }

    private fun arrowCount() = compose.onAllNodesWithContentDescription(BACK_TO_TOP)

    private fun assertTopRight(arrow: Rect) {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("arrow $arrow is in the right half", arrow.center.x > root.center.x)
        assertTrue("arrow $arrow is near the top", arrow.top < root.top + root.height / 4)
    }

    private fun checkArrowLifecycle() {
        arrowCount().assertCountEquals(0) // at the top: no arrow
        scrollFarDown()
        compose.onNodeWithContentDescription(BACK_TO_TOP).assertExists()
        compose.onNodeWithContentDescription("Like Title 0").assertDoesNotExist() // really scrolled away
        assertTopRight(compose.onNodeWithContentDescription(BACK_TO_TOP).fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription(BACK_TO_TOP).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Like Title 0").assertExists() // the first card is back on screen
        arrowCount().assertCountEquals(0)
    }

    @Test
    fun `Top See all shows the arrow only after scrolling far and a tap jumps back to the first title`() {
        showTop()
        checkArrowLifecycle()
    }

    @Test
    fun `Because you liked See all has the same arrow`() {
        showBecause()
        checkArrowLifecycle()
    }

    @Test
    fun `For you See all has the same arrow`() {
        showForYou()
        checkArrowLifecycle()
    }

    @Test
    fun `a short list never shows the arrow`() {
        compose.setContent {
            TvGuideTheme { SeeAllTopContent(SeeAllTopUiState(titles = manyTitles(4), hasMore = false), emptySet(), SeeAllTopActions()) }
        }
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        arrowCount().assertCountEquals(0)
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SeeAllBackToTopPhoneTest : SeeAllBackToTopTestBase()

@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class SeeAllBackToTopTabletTest : SeeAllBackToTopTestBase()
