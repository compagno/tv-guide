package com.tvguide.app.ui.components

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
 * "Show disliked" is on) says so, and offers "Remove dislike" (thumbs down) and "Move to Liked" (thumbs up).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PosterCardTasteTest {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo")

    private fun show(isLiked: Boolean = false, isDisliked: Boolean = false, onLike: () -> Unit = {}, onDislike: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                PosterCard(
                    title = silo, isLiked = isLiked, isDisliked = isDisliked, badge = null, caption = "Drama",
                    captionIsReason = false, onClick = {}, onToggleLike = onLike, onToggleDislike = onDislike,
                )
            }
        }
    }

    @Test
    fun `a neutral card offers Like and Dislike and carries no marker`() {
        show()
        compose.onNodeWithContentDescription("Like Silo").assertExists()
        compose.onNodeWithContentDescription("Dislike Silo").assertExists()
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `a liked card offers to remove the like`() {
        show(isLiked = true)
        compose.onNodeWithContentDescription("Remove Silo from Liked").assertExists()
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `a disliked card is marked Disliked and offers Remove dislike and Move to Liked`() {
        show(isDisliked = true)
        compose.onAllNodesWithText("Disliked").assertCountEquals(1)
        compose.onNodeWithContentDescription("Remove dislike from Silo").assertExists()
        compose.onNodeWithContentDescription("Move Silo to Liked").assertExists()
    }

    @Test
    fun `the thumbs up calls the like action and not the dislike action`() {
        var likes = 0
        var dislikes = 0
        show(onLike = { likes++ }, onDislike = { dislikes++ })
        compose.onNodeWithContentDescription("Like Silo").performClick()
        assertEquals(1 to 0, likes to dislikes)
    }

    @Test
    fun `the thumbs down calls the dislike action and not the like action`() {
        var likes = 0
        var dislikes = 0
        show(onLike = { likes++ }, onDislike = { dislikes++ })
        compose.onNodeWithContentDescription("Dislike Silo").performClick()
        assertEquals(0 to 1, likes to dislikes)
    }

    @Test
    fun `Move to Liked on a disliked card calls the like action`() {
        var likes = 0
        show(isDisliked = true, onLike = { likes++ })
        compose.onNodeWithContentDescription("Move Silo to Liked").performClick()
        assertEquals(1, likes)
    }

    @Test
    fun `Remove dislike on a disliked card calls the dislike action`() {
        var dislikes = 0
        show(isDisliked = true, onDislike = { dislikes++ })
        compose.onNodeWithContentDescription("Remove dislike from Silo").performClick()
        assertEquals(1, dislikes)
    }
}
