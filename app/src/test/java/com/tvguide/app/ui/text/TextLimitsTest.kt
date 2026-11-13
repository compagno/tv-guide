package com.tvguide.app.ui.text

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.cast.CreditsState
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.textLayouts
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.cast.CastActions
import com.tvguide.app.ui.cast.CastContent
import com.tvguide.app.ui.cast.CastUiState
import com.tvguide.app.ui.collections.CollectionsActions
import com.tvguide.app.ui.collections.CollectionsContent
import com.tvguide.app.ui.collections.CollectionsUiState
import com.tvguide.app.ui.components.HeroBanner
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.detail.TitleDetailActions
import com.tvguide.app.ui.detail.TitleDetailContent
import com.tvguide.app.ui.detail.TitleDetailUiState
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.LayoutSpec
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.TvGuideTheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Cut-off text rules (design docs/designs/settings-and-nav): names that identify something wrap to 2 lines before
 * they are cut; the hero title gets 3 lines (2 on short landscape); detail hero title and cast name are never cut.
 * Real text layout is checked, not just that the text exists.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real font metrics, so lines wrap like on a phone
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class TextLimitsTest {
    @get:Rule
    val compose = createComposeRule()

    private val mediumName = "The Marvelous Mrs. Maisel Returns Again"
    private val veryLongName = "Chronicles of the Extraordinarily Long Named Galaxy Wandering Detective Agency Mysteries " +
        "and Murders Volume Twelve Part Nine and the Case of the Missing Season Finale Nobody Ever Saw"

    private fun lines(text: String) = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).textLayouts().first()

    // ---- poster card ----

    private fun showPoster(name: String) {
        compose.setContent {
            TvGuideTheme {
                PosterCard(
                    title = title("tt1", name), isLiked = false, isDisliked = false, badge = null, caption = "Drama",
                    captionIsReason = false, onClick = {}, onToggleLike = {}, modifier = Modifier.width(140.dp),
                )
            }
        }
    }

    @Test
    fun `a poster name that needs two lines is shown whole`() {
        showPoster(mediumName)
        val layout = lines(mediumName)
        assertEquals(2, layout.lineCount)
        assertFalse("nothing may be cut off", layout.hasVisualOverflow)
    }

    @Test
    fun `a very long poster name stops at two lines`() {
        showPoster(veryLongName)
        assertEquals(2, lines(veryLongName.take(20)).lineCount)
    }

    // ---- hero ----

    private fun showHero() {
        compose.setContent {
            TvGuideTheme {
                HeroBanner(
                    items = listOf(HeroItem(title("tt1", veryLongName), null, HeroSource.TRENDING)),
                    isLiked = { false }, onToggleLike = {}, onClick = {}, reducedMotion = true,
                )
            }
        }
    }

    @Test
    fun `the hero title may use three lines on a phone`() {
        showHero()
        assertEquals(3, lines(veryLongName.take(20)).lineCount)
    }

    // ---- collections ----

    @Test
    fun `a collection name wraps to two lines`() {
        val collection = TitleCollection(
            1L, veryLongName, Instant.EPOCH, listOf(CollectionEntry(title("tt1", "Andor"), Instant.EPOCH)),
        )
        compose.setContent {
            TvGuideTheme {
                CollectionsContent(CollectionsUiState(loaded = true, rows = listOf(CollectionSummary.of(collection))), CollectionsActions())
            }
        }
        assertEquals(2, lines(veryLongName.take(20)).lineCount)
    }

    // ---- list and See all bar ----

    @Test
    fun `a list or See all top bar title wraps to two lines`() {
        compose.setContent { TvGuideTheme { ScreenBar(title = veryLongName, subtitle = "12 titles", onBack = {}) } }
        assertEquals(2, lines(veryLongName.take(20)).lineCount)
    }

    // ---- never cut ----

    @Test
    fun `the detail hero title is never cut`() {
        // Twice as long as the others so that it needs more than the current 3 lines.
        val longer = "$veryLongName $veryLongName $veryLongName $veryLongName"
        val details = TitleDetails(title("tt1", longer), "Overview", 55)
        val state = TitleDetailUiState(
            ref = TitleRef("tt1", TitleKind.TV), title = details.title, load = DetailsState.Loaded(details), details = details,
        )
        compose.setContent { TvGuideTheme { TitleDetailContent(state, TitleDetailActions()) } }
        // The top bar repeats the title only after scrolling, so the first match is the hero title.
        val layout = lines(veryLongName.take(20))
        assertTrue("needs more than 3 lines", layout.lineCount > 3)
        assertFalse(layout.hasVisualOverflow)
    }

    @Test
    fun `a long cast name is never cut, wherever it is shown on the Cast page`() {
        val person = PersonRef(veryLongName, tvMazeId = 5L)
        val state = CastUiState(person, TitleKind.TV, CreditsState.Loaded(PersonCredits(emptyList(), emptyList())), emptyList(), 0, null)
        compose.setContent { TvGuideTheme { CastContent(state, CastActions()) } }
        // Every node showing the name is checked (not just the first), so no copy of it may be cut.
        val layouts = compose.onAllNodesWithText(veryLongName.take(20), substring = true, useUnmergedTree = true).textLayouts()
        assertTrue(layouts.isNotEmpty())
        layouts.forEach { assertFalse(it.hasVisualOverflow) }
        assertTrue(layouts.any { it.lineCount >= 3 })
    }
}

/** Short landscape phone: the hero keeps two title lines so the buttons stay visible. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real font metrics, so lines wrap like on a phone
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land")
class HeroTitleShortLandscapeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the hero title is limited to two lines`() {
        val name = "Chronicles of the Extraordinarily Long Named Galaxy Wandering Detective Agency Mysteries " +
            "and Murders Volume Twelve Part Nine and the Case of the Missing Season Finale Nobody Ever Saw"
        compose.setContent {
            // The window class is normally provided by MainActivity: a landscape phone is a short window.
            CompositionLocalProvider(LocalLayoutSpec provides LayoutSpec.from(WindowWidthSizeClass.Compact, 360.dp)) {
                TvGuideTheme {
                    HeroBanner(
                        items = listOf(HeroItem(title("tt1", name), null, HeroSource.TRENDING)),
                        isLiked = { false }, onToggleLike = {}, onClick = {}, reducedMotion = true,
                    )
                }
            }
        }
        assertEquals(2, compose.onAllNodesWithText(name.take(20), substring = true, useUnmergedTree = true).textLayouts().first().lineCount)
    }
}
