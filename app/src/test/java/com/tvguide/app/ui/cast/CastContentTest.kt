package com.tvguide.app.ui.cast

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.cast.CreditsState
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.cast.SavedCredits
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.movieCredit
import com.tvguide.app.testutil.tvCredit
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Compose tests of the Cast page body for the states of the approved design (docs/designs/cast-filmography),
 * run in portrait and landscape (see the subclasses). Texts are copied from the approved mockup.
 */
@RunWith(RobolectricTestRunner::class)
abstract class CastContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val person = PersonRef("Ann Actor", tvMazeId = 5L)
    private val newShow = CreditEntry(tvCredit("tv-new", "New Show", year = 2024, role = "Boss"), marker = null)
    private val oldShow = CreditEntry(tvCredit("tv-old", "Old Show", year = 2005, role = null), marker = CreditMarker.LIKED)
    private val laterShow = CreditEntry(tvCredit("tv-later", "Later Show", year = null), marker = CreditMarker.WATCH_LATER)
    private val dislikedShow = CreditEntry(tvCredit("tv-dis", "Disliked Show", year = 2010, role = "Spy"), marker = CreditMarker.DISLIKED)
    private val film = CreditEntry(movieCredit("m-1", "Some Film", year = 2019), marker = null)

    private fun stateOf(
        kind: TitleKind = TitleKind.TV,
        load: CreditsState = CreditsState.Loaded(PersonCredits(emptyList(), emptyList())),
        entries: List<CreditEntry> = listOf(newShow, oldShow, laterShow, dislikedShow),
        otherSectionCount: Int = 0,
        countLine: String? = "4 TV shows - 2 movies",
    ) = CastUiState(person, kind, load, entries, otherSectionCount, countLine)

    /** True for windows at least 600dp wide and wider than tall (design: two panes). */
    protected abstract val expectTwoPanes: Boolean

    private fun show(state: CastUiState, actions: CastActions = CastActions()) {
        compose.setContent { TvGuideTheme { CastContent(state, actions) } }
    }

    private fun assertTextExists(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountAtLeast(1)

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountAtLeast(min: Int) {
        assertTrue("expected at least $min nodes", fetchSemanticsNodes().size >= min)
    }

    private fun assertTextMissing(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    // ---- header and cards ----

    @Test
    fun `shows the person, the count line and the toggle`() {
        show(stateOf())
        assertTextExists("Ann Actor")
        assertTextExists("4 TV shows - 2 movies")
        assertTextExists("TV Shows")
        assertTextExists("Movies")
    }

    @Test
    fun `each card shows the title and a year - role caption`() {
        show(stateOf())
        assertTextExists("New Show")
        assertTextExists("2024 - Boss")
        assertTextExists("Spy") // "2010 - Spy"
    }

    @Test
    fun `a card without a role shows only the year`() {
        show(stateOf())
        compose.onNodeWithText("2005").assertExists()
    }

    @Test
    fun `liked, watch later and disliked cards carry their marker and untracked cards none`() {
        show(stateOf())
        compose.onNodeWithText("Liked").assertExists()
        compose.onNodeWithText("Watch later").assertExists()
        compose.onNodeWithText("Disliked").assertExists()
        compose.onAllNodesWithText("Liked").assertCountEquals(1)
    }

    @Test
    fun `cards have no like, dislike or watch later buttons`() {
        show(stateOf())
        for (description in listOf("Like", "Dislike", "Remove", "Watch later", "bookmark")) {
            compose.onAllNodes(hasContentDescription(description, substring = true, ignoreCase = true)).assertCountEquals(0)
        }
    }

    @Test
    fun `tapping a card opens that title`() {
        var opened: Title? = null
        show(stateOf(), CastActions(onOpenTitle = { opened = it }))
        compose.onNodeWithText("New Show").performClick()
        assertEquals("tv-new", opened?.id)
        assertEquals(TitleKind.TV, opened?.kind)
    }

    @Test
    fun `tapping the toggle chooses the other section`() {
        var chosen: TitleKind? = null
        show(stateOf(), CastActions(onSelectKind = { chosen = it }))
        compose.onNodeWithText("Movies").performClick()
        assertEquals(TitleKind.MOVIE, chosen)
    }

    @Test
    fun `the back arrow goes back`() {
        var back = 0
        show(stateOf(), CastActions(onBack = { back++ }))
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, back)
    }

    @Test
    fun `a movie section shows the movie cards`() {
        show(stateOf(kind = TitleKind.MOVIE, entries = listOf(film)))
        assertTextExists("Some Film")
        assertTextExists("2019")
    }

    // ---- states ----

    @Test
    fun `loading with nothing known shows the loading line and no cards`() {
        show(stateOf(load = CreditsState.Loading(null), entries = emptyList(), countLine = null))
        assertTextExists("Loading credits...")
        assertTextMissing("No credits in this section")
    }

    @Test
    fun `an empty section explains itself and offers the other section with its count`() {
        var chosen: TitleKind? = null
        show(
            stateOf(entries = emptyList(), otherSectionCount = 4, countLine = "0 TV shows - 4 movies"),
            CastActions(onSelectKind = { chosen = it }),
        )
        assertTextExists("No credits in this section")
        assertTextExists("Ann Actor has no TV shows we can list.")
        compose.onNodeWithText("Show Movies (4)").performClick()
        assertEquals(TitleKind.MOVIE, chosen)
    }

    @Test
    fun `an empty movie section offers TV Shows`() {
        show(stateOf(kind = TitleKind.MOVIE, entries = emptyList(), otherSectionCount = 8))
        assertTextExists("Ann Actor has no movies we can list.")
        compose.onNodeWithText("Show TV Shows (8)").assertExists()
    }

    @Test
    fun `an empty section with nothing in the other section has no switch button`() {
        show(stateOf(entries = emptyList(), otherSectionCount = 0))
        assertTextExists("No credits in this section")
        assertTextMissing("Show Movies")
    }

    @Test
    fun `offline with saved credits shows the offline note above the cards`() {
        val saved = Instant.parse("2026-11-01T10:00:00Z")
        show(stateOf(load = CreditsState.Loaded(PersonCredits(emptyList(), emptyList()), offlineSavedAt = saved)))
        assertTextExists("Offline - showing saved credits")
        assertTextExists("New Show")
    }

    @Test
    fun `online there is no offline note`() {
        show(stateOf())
        assertTextMissing("Offline")
    }

    @Test
    fun `off Wi-Fi with nothing saved offers mobile data and says it is asked every time`() {
        var loads = 0
        show(
            stateOf(load = CreditsState.NeedsMobileData, entries = emptyList(), countLine = null),
            CastActions(onLoadWithMobileData = { loads++ }),
        )
        assertTextExists("Credits not saved yet")
        assertTextExists("Not on Wi-Fi, so nothing is loaded.")
        assertTextExists("Asked every time, never remembered")
        compose.onNodeWithText("Load with mobile data").performClick()
        assertEquals(1, loads)
    }

    @Test
    fun `a failed load without saved credits shows the error and Retry`() {
        var retries = 0
        show(
            stateOf(load = CreditsState.Failed(null), entries = emptyList(), countLine = null),
            CastActions(onRetry = { retries++ }),
        )
        assertTextExists("Couldn't load credits")
        assertTextExists("Check your connection and try again.")
        compose.onNodeWithText("Retry").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun `a failed refresh keeps the saved cards on screen and still offers Retry`() {
        val saved = SavedCredits(PersonCredits(emptyList(), emptyList()), Instant.parse("2026-11-01T10:00:00Z"))
        show(stateOf(load = CreditsState.Failed(saved)))
        assertTextExists("New Show")
        compose.onNodeWithText("Retry").assertExists()
    }

    @Test
    fun `a person known only by name says TV credits were not found`() {
        show(stateOf(countLine = "Movies only, TV credits not found", entries = emptyList()))
        assertTextExists("Movies only, TV credits not found")
    }

    @Test
    fun `a person without a photo shows initials`() {
        show(stateOf())
        compose.onAllNodesWithText("AA").assertCountEquals(1)
    }

    @Test
    fun `a person with a photo has no initials`() {
        compose.setContent {
            TvGuideTheme { CastContent(stateOf().copy(person = person.copy(photoUrl = "https://x/ann.jpg")), CastActions()) }
        }
        compose.onAllNodesWithText("AA").assertCountEquals(0)
    }

    @Test
    fun `a single word name has one initial`() {
        compose.setContent { TvGuideTheme { CastContent(stateOf().copy(person = PersonRef("Cher")), CastActions()) } }
        compose.onAllNodesWithText("C").assertCountEquals(1)
    }

    @Test
    fun `the first card is displayed on every window size`() {
        show(stateOf())
        compose.onNodeWithText("New Show").assertIsDisplayed()
    }

    @Test
    fun `the selected segment follows the section`() {
        show(stateOf(kind = TitleKind.TV))
        compose.onNodeWithText("TV Shows").assertIsSelected()
        compose.onNodeWithText("Movies").assertIsNotSelected()
    }

    @Test
    fun `the movies segment is selected for the movie section`() {
        show(stateOf(kind = TitleKind.MOVIE, entries = listOf(film)))
        compose.onNodeWithText("Movies").assertIsSelected()
        compose.onNodeWithText("TV Shows").assertIsNotSelected()
    }

    @Test
    fun `wide landscape windows use two panes and the others one column`() {
        show(stateOf())
        compose.onAllNodesWithTag(TWO_PANES_TAG).assertCountEquals(if (expectTwoPanes) 1 else 0)
    }

    @Test
    fun `header and toggle stay visible while the grid is scrolled`() {
        val many = List(40) { CreditEntry(tvCredit("tv$it", "Show number $it", year = 2000 + it % 20), null) }
        show(stateOf(entries = many))
        compose.onNodeWithTag(CAST_GRID_TAG).performScrollToNode(hasText("Show number 39"))
        if (expectTwoPanes) {
            compose.onNodeWithText("TV Shows").assertIsDisplayed()
            compose.onAllNodesWithText("Ann Actor")[0].assertIsDisplayed()
        }
        compose.onNodeWithText("Show number 39").assertIsDisplayed()
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class CastContentPortraitTest : CastContentTestBase() {
    override val expectTwoPanes = false
}

/** Phone landscape (two panes). */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class CastContentLandscapeTest : CastContentTestBase() {
    override val expectTwoPanes = true
}

/** Tablet portrait. */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class CastContentTabletPortraitTest : CastContentTestBase() {
    override val expectTwoPanes = false
}

/** Tablet landscape (two panes). */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class CastContentTabletLandscapeTest : CastContentTestBase() {
    override val expectTwoPanes = true
}
