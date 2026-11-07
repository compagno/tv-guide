package com.tvguide.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The first-run hint bubble on the hero Like button (design detail-disliked-liked-row part 3). It is an overlay: it
 * takes NO layout space, leaves no trace when dismissed, fades out in 150 ms, has no entrance animation.
 * Contract: text "Like a title to get suggestions", close button with the content description "Dismiss hint".
 * `HeroBanner(likeHint = true, onDismissLikeHint = ...)`. The state is owned by the caller (the ViewModel).
 */
@RunWith(RobolectricTestRunner::class)
abstract class HeroLikeHintTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val episode = HeroItem(title("tt1", "Shogun", service = Service.APPLE_TV_PLUS), EpisodeRef(1, 10), HeroSource.FAVOURITE)
    private val hintText = "Like a title to get suggestions"

    private var hintOn by mutableStateOf(true)
    private var dismissCount = 0
    private var heroClicks = 0
    private val liked = mutableListOf<HeroItem>()

    private fun show(items: List<HeroItem> = listOf(episode), startWithHint: Boolean = true, reducedMotion: Boolean = false) {
        hintOn = startWithHint
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                Column {
                    HeroBanner(
                        items = items, isLiked = { false }, onToggleLike = { liked += it }, onClick = { heroClicks++ }, reducedMotion = reducedMotion,
                        likeHint = hintOn, onDismissLikeHint = { dismissCount++ },
                    )
                    Text("below the hero")
                }
            }
        }
        advance(0)
    }

    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun belowTop() = compose.onNodeWithText("below the hero").fetchSemanticsNode().boundsInRoot.top

    private fun hintBounds() = compose.onNodeWithText(hintText).fetchSemanticsNode().boundsInRoot

    private fun likeButtonBounds() = compose.onNodeWithText("Like").fetchSemanticsNode().boundsInRoot

    /**
     * Steps the manual clock frame by frame and lets the UI thread catch up after each frame (recomposition, layout):
     * advanceTimeBy in one go can skip the recompositions in between.
     */
    private fun advance(millis: Int) = repeat(millis / FRAME_MS + 1) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    @Test
    fun `the hint is shown at once with its text and a close button, no waiting for an animation`() {
        show()
        compose.onNodeWithText(hintText).assertExists()
        compose.onNodeWithContentDescription("Dismiss hint").assertExists()
    }

    @Test
    fun `the close button has a 48dp touch target`() {
        show()
        compose.onNodeWithContentDescription("Dismiss hint").assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun `the hint takes no layout space, the hero and what is below it do not move`() {
        show()
        val heroWithHint = bounds("hero_banner")
        val belowWithHint = belowTop()
        compose.runOnIdle { hintOn = false }
        advance(500)
        assertEquals(heroWithHint, bounds("hero_banner"))
        assertEquals(belowWithHint, belowTop(), 0.5f)
    }

    @Test
    fun `the hint overlays the hero, inside it, and never covers the Like button`() {
        show()
        val hero = bounds("hero_banner")
        val hint = hintBounds()
        assertTrue("hint $hint must lie inside hero $hero", hint.left >= hero.left && hint.right <= hero.right && hint.top >= hero.top && hint.bottom <= hero.bottom)
        assertFalse("hint $hint must not overlap the Like button ${likeButtonBounds()}", hint.overlaps(likeButtonBounds()))
    }

    @Test
    fun `the hint sits above the Like button and spans its horizontal centre`() {
        show()
        val hint = hintBounds()
        val like = likeButtonBounds()
        assertTrue("hint $hint must end above the button $like", hint.bottom <= like.top)
        assertTrue("hint $hint must be over the button centre ${like.center.x}", hint.left <= like.center.x && like.center.x <= hint.right)
    }

    @Test
    fun `tapping the close button asks to dismiss, once`() {
        show()
        compose.onNodeWithContentDescription("Dismiss hint").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun `tapping the close button does not open the title`() {
        show()
        compose.onNodeWithContentDescription("Dismiss hint").performClick()
        assertEquals(0, heroClicks)
    }

    @Test
    fun `with reduced motion the close button works and the hint is gone at once`() {
        show(reducedMotion = true)
        compose.onNodeWithContentDescription("Dismiss hint").performClick()
        assertEquals(1, dismissCount)
        compose.runOnIdle { hintOn = false }
        advance(100)
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
    }

    @Test
    fun `tapping Like still likes the title`() {
        show()
        compose.onNodeWithText("Like").performClick()
        assertEquals(listOf(episode), liked)
    }

    @Test
    fun `when the state turns off the hint fades for 150 ms and then leaves no trace`() {
        show()
        compose.runOnIdle { hintOn = false }
        advance(60)
        compose.onNodeWithText(hintText).assertExists() // still fading out
        advance(200)
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
        compose.onAllNodesWithText("Dismiss hint").assertCountEquals(0)
    }

    @Test
    fun `without the hint nothing of it is composed`() {
        show(startWithHint = false)
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
        compose.onAllNodesWithText("Dismiss hint").assertCountEquals(0)
    }

    @Test
    fun `the hint never returns by itself once it is off`() {
        show()
        compose.runOnIdle { hintOn = false }
        advance(500)
        advance(5_000)
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
    }

    @Test
    fun `no hero means no hint`() {
        show(items = emptyList())
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
    }
}

private fun Rect.overlaps(other: Rect) = left < other.right && other.left < right && top < other.bottom && other.top < bottom

/** Small phone portrait. */
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port")
class HeroLikeHintSmallPhoneTest : HeroLikeHintTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class HeroLikeHintLandscapeTest : HeroLikeHintTestBase()

/** Tablet portrait. */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class HeroLikeHintTabletTest : HeroLikeHintTestBase()

/** One frame of the test clock. */
private const val FRAME_MS = 16
