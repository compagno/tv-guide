package com.tvguide.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The grid of "See all: Top" with lazy loading. Contract for the implementation:
 * - `SeeAllTopContent(state, likedIds, actions)` draws the poster grid and, below it, ONE footer:
 *   a row of skeleton cards (test tag "loading_more_skeletons") while `isLoading`,
 *   the text "Couldn't load more titles" with a "Retry" button when `failed`,
 *   the text "Connect to Wi-Fi to load more" when `offWifi`.
 * - `actions.onNearBottom` is called when the end of the grid is on screen and `hasMore` is true.
 * There is no "Load more" button.
 */
@RunWith(RobolectricTestRunner::class)
abstract class SeeAllTopContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val few = listOf(title("tt1", "Severance"), title("tt2", "Silo"))

    private fun show(
        state: SeeAllTopUiState,
        actions: SeeAllTopActions = SeeAllTopActions(),
        likedIds: Set<String> = emptySet(),
    ) {
        compose.setContent { TvGuideTheme { SeeAllTopContent(state, likedIds, actions) } }
    }

    private fun tagCount(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size

    @Test
    fun `Top See all cards keep their Like thumb`() {
        show(SeeAllTopUiState(titles = few, hasMore = false))
        compose.onNodeWithContentDescription("Like Severance").assertExists()
    }

    @Test
    fun `the titles are shown as posters`() {
        show(SeeAllTopUiState(titles = few, hasMore = false))
        compose.onNodeWithText("Severance", substring = true).assertExists()
        compose.onNodeWithText("Silo", substring = true).assertExists()
    }

    @Test
    fun `while loading a row of skeleton cards is shown`() {
        show(SeeAllTopUiState(titles = few, isLoading = true))
        compose.onNodeWithTag("loading_more_skeletons").assertExists()
        assertTrue("a row has more than one card", tagCount("skeleton_card") > 1)
    }

    @Test
    fun `without loading there are no skeleton cards`() {
        show(SeeAllTopUiState(titles = few, isLoading = false))
        compose.onAllNodesWithTag("loading_more_skeletons").assertCountEquals(0)
    }

    @Test
    fun `there is never a Load more button`() {
        show(SeeAllTopUiState(titles = few, hasMore = true))
        compose.onAllNodesWithTag("loading_more_skeletons").assertCountEquals(0)
        compose.onNode(hasClickAction() and hasText("Load more", substring = true, ignoreCase = true)).assertDoesNotExist()
    }

    @Test
    fun `a failed page shows an inline error with Retry and keeps the titles`() {
        show(SeeAllTopUiState(titles = few, failed = true))
        compose.onNodeWithText("Couldn't load more titles").assertExists()
        compose.onNode(hasClickAction() and hasText("Retry")).assertExists()
        compose.onNodeWithText("Severance", substring = true).assertExists()
        compose.onAllNodesWithTag("loading_more_skeletons").assertCountEquals(0)
    }

    @Test
    fun `tapping Retry asks to retry`() {
        var retries = 0
        show(SeeAllTopUiState(titles = few, failed = true), SeeAllTopActions(onRetry = { retries++ }))
        compose.onNode(hasClickAction() and hasText("Retry")).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun `no error text and no Retry without a failure`() {
        show(SeeAllTopUiState(titles = few))
        compose.onNodeWithText("Couldn't load more titles").assertDoesNotExist()
        compose.onNode(hasText("Retry")).assertDoesNotExist()
    }

    @Test
    fun `off Wi-Fi a small note says to connect and nothing is loading`() {
        show(SeeAllTopUiState(titles = few, offWifi = true))
        compose.onNodeWithText("Connect to Wi-Fi to load more").assertExists()
        compose.onAllNodesWithTag("loading_more_skeletons").assertCountEquals(0)
        compose.onNode(hasText("Retry")).assertDoesNotExist()
    }

    @Test
    fun `no note when on Wi-Fi`() {
        show(SeeAllTopUiState(titles = few))
        compose.onNodeWithText("Connect to Wi-Fi to load more").assertDoesNotExist()
    }

    @Test
    fun `when everything fits on screen and there is more the grid asks for more`() {
        var asked = 0
        show(SeeAllTopUiState(titles = few, hasMore = true), SeeAllTopActions(onNearBottom = { asked++ }))
        compose.waitForIdle()
        assertTrue("asked at least once", asked >= 1)
    }

    @Test
    fun `when there is no more the grid never asks for more`() {
        var asked = 0
        show(SeeAllTopUiState(titles = few, hasMore = false), SeeAllTopActions(onNearBottom = { asked++ }))
        compose.waitForIdle()
        assertEquals(0, asked)
    }

    @Test
    fun `with many titles it does not ask until the end is near`() {
        var asked = 0
        val many: List<Title> = (1..200).map { title("tt$it", "Show $it") }
        show(SeeAllTopUiState(titles = many, hasMore = true), SeeAllTopActions(onNearBottom = { asked++ }))
        compose.waitForIdle()
        assertEquals(0, asked)
    }

    @Test
    fun `before the saved titles are read the grid does not ask for more`() {
        var asked = 0
        show(
            SeeAllTopUiState(titles = emptyList(), hasMore = true, savedTitlesLoaded = false),
            SeeAllTopActions(onNearBottom = { asked++ }),
        )
        compose.waitForIdle()
        assertEquals("an empty list that is still being read is not 'at the bottom'", 0, asked)
    }

    @Test
    fun `when the saved titles are read and there is nothing to show the grid asks for more`() {
        var asked = 0
        show(
            SeeAllTopUiState(titles = emptyList(), hasMore = true, savedTitlesLoaded = true),
            SeeAllTopActions(onNearBottom = { asked++ }),
        )
        compose.waitForIdle()
        assertTrue(asked >= 1)
    }

    @Test
    fun `a list that is still being read opens at the top and only asks after the saved titles arrive and the user scrolls`() {
        var asked = 0
        val state = androidx.compose.runtime.mutableStateOf(SeeAllTopUiState(hasMore = true, savedTitlesLoaded = false))
        compose.setContent {
            TvGuideTheme { SeeAllTopContent(state.value, emptySet(), SeeAllTopActions(onNearBottom = { asked++ })) }
        }
        compose.waitForIdle()
        state.value = SeeAllTopUiState(titles = (1..200).map { title("tt$it", "Show $it") }, hasMore = true)
        compose.waitForIdle()
        compose.onAllNodesWithText("Show 1").onFirst().assertExists() // exact match: "Show 1" is the first card, not "Show 150"
        assertEquals(0, asked)
    }

    @Test
    fun `a disliked title is marked Disliked and a normal one is not`() {
        show(SeeAllTopUiState(titles = few, hasMore = false, dislikedIds = setOf("tt2")))
        assertEquals(1, compose.onAllNodesWithText("Disliked", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `the like button of a card calls its action and cards have no dislike button`() {
        val liked = mutableListOf<String>()
        show(
            SeeAllTopUiState(titles = few.take(1), hasMore = false),
            SeeAllTopActions(onToggleLike = { liked += it.id }),
        )
        compose.onAllNodesWithContentDescription("Like", substring = true).onFirst().performClick()
        compose.onAllNodesWithContentDescription("Dislike", substring = true).assertCountEquals(0)
        assertEquals(listOf("tt1"), liked)
    }

    @Test
    fun `tapping a poster opens the title`() {
        val opened = mutableListOf<Title>()
        show(SeeAllTopUiState(titles = few, hasMore = false), SeeAllTopActions(onTitleClick = { opened += it }))
        compose.onNodeWithText("Severance", substring = true).performClick()
        assertEquals(listOf("tt1"), opened.map { it.id })
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SeeAllTopContentPortraitTest : SeeAllTopContentTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class SeeAllTopContentLandscapeTest : SeeAllTopContentTestBase()
