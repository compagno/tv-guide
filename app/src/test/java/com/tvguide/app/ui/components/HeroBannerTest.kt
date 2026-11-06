package com.tvguide.app.ui.components

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Hero banner rules from the approved design (docs/designs/title-detail/hero-watch-later.html).
 * Contract for the implementation: the banner has the test tag "hero_banner"; the page dots (2+ slides only)
 * carry the content description "Slide <n> of <total>". Time is controlled with the Compose test clock.
 */
@RunWith(RobolectricTestRunner::class)
abstract class HeroBannerTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val episode = HeroItem(
        title("tt1", "Severance", service = Service.APPLE_TV_PLUS), EpisodeRef(3, 4), HeroSource.FAVOURITE,
    )
    private val release = HeroItem(
        title("tt2", "New Film", kind = TitleKind.MOVIE), newEpisode = null, source = HeroSource.FAVOURITE, newRelease = true,
    )
    private val laterShow = HeroItem(
        title("tt3", "Later Show", service = Service.HULU), EpisodeRef(1, 2), HeroSource.WATCH_LATER,
    )
    private val trending = HeroItem(title("tt4", "Trending Show", service = Service.NETFLIX), null, HeroSource.TRENDING)

    private fun show(
        items: List<HeroItem>,
        reducedMotion: Boolean = false,
        onClick: (HeroItem) -> Unit = {},
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HeroBanner(
                    items = items, isLiked = { false }, onToggleLike = {}, onClick = onClick,
                    reducedMotion = reducedMotion,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun assertSlide(number: Int, total: Int) =
        compose.onNodeWithContentDescription("Slide $number of $total").assertExists()

    private fun assertNoDots() = compose.onAllNodesWithContentDescription("Slide", substring = true).assertCountEquals(0)

    // ---- dots ----

    @Test
    fun `one slide has no dots`() {
        show(listOf(episode))
        compose.onNodeWithTag("hero_banner").assertExists() // the banner is there, so "no dots" is not true by accident
        assertNoDots()
    }

    @Test
    fun `two or more slides show dots that say where we are`() {
        show(listOf(episode, release, trending))
        assertSlide(1, 3)
    }

    // ---- tap, labels, no Watch later chip ----

    @Test
    fun `tapping a slide opens that title`() {
        val clicked = mutableListOf<HeroItem>()
        show(listOf(episode, release), onClick = { clicked += it })

        compose.onAllNodesWithText("Severance").onFirst().performClick()

        assertEquals(listOf(episode), clicked)
    }

    @Test
    fun `a new episode slide says new episode with the episode number`() {
        show(listOf(episode))
        compose.onAllNodesWithText("New episode", substring = true).onFirst().assertExists()
        compose.onAllNodesWithText("S3 E4", substring = true).onFirst().assertExists()
    }

    @Test
    fun `a new release slide says new release`() {
        show(listOf(release))
        compose.onAllNodesWithText("New release", substring = true).onFirst().assertExists()
    }

    @Test
    fun `a trending slide says trending on its service`() {
        show(listOf(trending))
        compose.onAllNodesWithText("Trending on Netflix", substring = true).onFirst().assertExists()
    }

    @Test
    fun `a watch later slide looks like a normal new episode slide with no watch later label`() {
        show(listOf(laterShow))
        compose.onAllNodesWithText("New episode", substring = true).onFirst().assertExists()
        compose.onAllNodesWithText("Watch later", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Watch later", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun `the like button of a slide toggles that title`() {
        val toggled = mutableListOf<HeroItem>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HeroBanner(items = listOf(episode), isLiked = { false }, onToggleLike = { toggled += it }, onClick = {})
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Like").performClick()

        assertEquals(listOf(episode), toggled)
    }

    @Test
    fun `a disliked slide shows plain Like and Disliked, and Disliked removes the dislike`() {
        val liked = mutableListOf<HeroItem>()
        val disliked = mutableListOf<HeroItem>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HeroBanner(
                    items = listOf(episode), isLiked = { false }, onToggleLike = { liked += it }, onClick = {},
                    isDisliked = { true }, onToggleDislike = { disliked += it },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Like").performClick()
        compose.onNodeWithText("Disliked").performClick()

        assertEquals(listOf(episode), liked)
        assertEquals(listOf(episode), disliked)
    }

    @Test
    fun `the dislike button of a neutral slide toggles that title`() {
        val disliked = mutableListOf<HeroItem>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HeroBanner(items = listOf(episode), isLiked = { false }, onToggleLike = {}, onClick = {}, onToggleDislike = { disliked += it })
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Dislike").performClick()

        assertEquals(listOf(episode), disliked)
    }

    // ---- auto-advance ----

    @Test
    fun `slides advance by themselves every five seconds`() {
        show(listOf(episode, release, trending))
        assertSlide(1, 3)

        compose.mainClock.advanceTimeBy(5_500)
        assertSlide(2, 3)

        compose.mainClock.advanceTimeBy(6_000) // 5 seconds plus the 0.6 second slide change
        assertSlide(3, 3)
    }

    @Test
    fun `one slide never advances`() {
        show(listOf(episode))
        compose.mainClock.advanceTimeBy(30_000)
        compose.onNodeWithTag("hero_banner").assertExists()
        compose.onAllNodesWithText("Severance").onFirst().assertExists()
        assertNoDots()
    }

    @Test
    fun `with animations off the hero does not advance`() {
        show(listOf(episode, release, trending), reducedMotion = true)
        compose.mainClock.advanceTimeBy(30_000)
        assertSlide(1, 3)
    }

    @Test
    fun `while the page under the hero is scrolling the hero does not advance, afterwards it does`() {
        val listScrolling = androidx.compose.runtime.mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HeroBanner(
                    items = listOf(episode, release, trending), isLiked = { false }, onToggleLike = {}, onClick = {},
                    isListScrolling = { listScrolling.value },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.mainClock.advanceTimeBy(20_000)
        assertSlide(1, 3)

        compose.runOnUiThread { listScrolling.value = false; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        compose.mainClock.advanceTimeBy(2_000)
        assertSlide(2, 3)
    }

    @Test
    fun `a swipe changes the slide and pauses auto-advance for ten seconds`() {
        show(listOf(episode, release, trending))

        compose.onNodeWithTag("hero_banner").performTouchInput { swipeLeft() }
        compose.mainClock.advanceTimeBy(1_000)
        assertSlide(2, 3)

        compose.mainClock.advanceTimeBy(8_000) // about 9 seconds after the swipe: still paused
        assertSlide(2, 3)

        compose.mainClock.advanceTimeBy(2_500) // 11.5 seconds after the swipe: the pause is over, one slide change happened
        assertSlide(3, 3)
    }

    // ---- button labels never wrap ----

    /** Many people use a larger system font: the buttons have to cope with 1.3x text too. */
    @androidx.compose.runtime.Composable
    private fun LargerText(content: @androidx.compose.runtime.Composable () -> Unit) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, fontScale = 1.3f),
            content = content,
        )
    }

    private fun lineCountOf(label: String): Int {
        val node = compose.onAllNodesWithText(label).onFirst().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.first().lineCount
    }

    /** The label must sit fully inside the screen: not pushed out or clipped on a narrow window. */
    private fun assertInsideScreen(label: String) {
        val bounds = compose.onAllNodesWithText(label).onFirst().fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("$label starts inside the screen", bounds.left >= screen.left)
        assertTrue("$label ends inside the screen ($bounds in $screen)", bounds.right <= screen.right)
        assertTrue("$label has a real width", bounds.width > 0f)
    }

    @Test
    fun `the longest button labels stay on one line`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LargerText {
                TvGuideTheme {
                    HeroBanner(
                        items = listOf(episode), isLiked = { false }, onToggleLike = {}, onClick = {},
                        isDisliked = { true }, onToggleDislike = {},
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(1, lineCountOf("Like"))
        assertEquals(1, lineCountOf("Disliked"))
        assertInsideScreen("Like")
        assertInsideScreen("Disliked")
    }

    @Test
    fun `the neutral button labels stay on one line`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { LargerText { TvGuideTheme { HeroBanner(listOf(episode), { false }, {}, {}) } } }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, lineCountOf("Like"))
        assertEquals(1, lineCountOf("Dislike"))
        assertInsideScreen("Like")
        assertInsideScreen("Dislike")
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class HeroBannerPortraitTest : HeroBannerTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class HeroBannerLandscapeTest : HeroBannerTestBase()

/** Smallest common phone, portrait: the hero buttons must still fit without wrapping. */
@Config(sdk = [34], qualifiers = "w320dp-h568dp-port")
class HeroBannerSmallPhonePortraitTest : HeroBannerTestBase()

/** Small phone, landscape. */
@Config(sdk = [34], qualifiers = "w568dp-h320dp-land")
class HeroBannerSmallPhoneLandscapeTest : HeroBannerTestBase()
