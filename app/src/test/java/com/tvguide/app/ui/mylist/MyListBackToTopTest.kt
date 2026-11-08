package com.tvguide.app.ui.mylist

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val BACK_TO_TOP = "Back to top"

/**
 * Liked, Watch later and Disliked pages show the same Back to top arrow as Home and the See all grids: it appears
 * after scrolling further than 700dp, sits at the top right and a tap jumps back to the first card.
 */
@RunWith(RobolectricTestRunner::class)
abstract class MyListBackToTopTestBase {
    @get:Rule
    val compose = createComposeRule()

    private fun entries(count: Int) =
        (0 until count).map { MyListEntry(FavouriteItem(title("tt$it", "Title $it"), EpisodeInfo.NONE), alsoInOtherList = false) }

    private fun show(list: TrackingList, count: Int = 120) {
        compose.setContent { TvGuideTheme { MyListContent(MyListUiState(list = list, count = count, entries = entries(count)), MyListActions()) } }
    }

    private fun arrow() = compose.onAllNodesWithContentDescription(BACK_TO_TOP)

    private fun checkArrowLifecycle() {
        arrow().assertCountEquals(0)
        repeat(5) { compose.onNode(hasScrollAction()).performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.1f) } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(BACK_TO_TOP).assertExists()
        compose.onNodeWithText("Title 0").assertDoesNotExist()
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val bounds: Rect = compose.onNodeWithContentDescription(BACK_TO_TOP).fetchSemanticsNode().boundsInRoot
        assertTrue("arrow in the right half", bounds.center.x > root.center.x)
        assertTrue("arrow near the top", bounds.top < root.top + root.height / 3)
        compose.onNodeWithContentDescription(BACK_TO_TOP).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Title 0").assertExists()
        arrow().assertCountEquals(0)
    }

    @Test
    fun `Liked page has the arrow`() {
        show(TrackingList.FAVOURITES)
        checkArrowLifecycle()
    }

    @Test
    fun `Watch later page has the arrow`() {
        show(TrackingList.WATCH_LATER)
        checkArrowLifecycle()
    }

    @Test
    fun `Disliked page has the arrow`() {
        show(TrackingList.DISLIKED)
        checkArrowLifecycle()
    }

    @Test
    fun `a short list never shows the arrow`() {
        show(TrackingList.FAVOURITES, count = 3)
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        arrow().assertCountEquals(0)
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MyListBackToTopPhoneTest : MyListBackToTopTestBase()

@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class MyListBackToTopTabletTest : MyListBackToTopTestBase()
