package com.tvguide.app.ui.components

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The thumbs up / down on a poster card and the "Disliked" marking. A disliked card (only visible when the filter
 * "Show disliked" is on) says so. Cards only have the Like thumb: Dislike lives on the hero and the detail screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PosterCardTasteTest {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo")

    private fun show(isLiked: Boolean = false, isDisliked: Boolean = false, onLike: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                PosterCard(
                    title = silo, isLiked = isLiked, isDisliked = isDisliked, badge = null, caption = "Drama",
                    captionIsReason = false, onClick = {}, onToggleLike = onLike,
                )
            }
        }
    }

    @Test
    fun `a neutral card offers only Like and carries no marker`() {
        show()
        compose.onNodeWithContentDescription("Like Silo").assertExists()
        compose.onAllNodesWithContentDescription("Dislike", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `a liked card offers to remove the like`() {
        show(isLiked = true)
        compose.onNodeWithContentDescription("Remove Silo from Liked").assertExists()
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `a disliked card is marked Disliked and has only the plain Like thumb`() {
        show(isDisliked = true)
        compose.onAllNodesWithText("Disliked").assertCountEquals(1)
        compose.onNodeWithContentDescription("Like Silo").assertExists()
        compose.onAllNodesWithContentDescription("Remove dislike", substring = true).assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Move", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the thumbs up calls the like action`() {
        var likes = 0
        show(onLike = { likes++ })
        compose.onNodeWithContentDescription("Like Silo").performClick()
        assertEquals(1, likes)
    }

    @Test
    fun `Like on a disliked card calls the like action`() {
        var likes = 0
        show(isDisliked = true, onLike = { likes++ })
        compose.onNodeWithContentDescription("Like Silo").performClick()
        assertEquals(1, likes)
    }
}
