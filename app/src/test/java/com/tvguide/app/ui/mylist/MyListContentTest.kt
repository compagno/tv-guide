package com.tvguide.app.ui.mylist

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * My List states of the approved design (docs/designs/title-detail, "My List" views): the Favourites | Watch later
 * toggle with counts, empty states, hints and the removal snackbar. Texts are copied from the mockup.
 */
@RunWith(RobolectricTestRunner::class)
abstract class MyListContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val oldShow = title("tt1", "Old show")
    private val freshShow = title("tt2", "Fresh show")

    private fun entry(title: Title, also: Boolean = false, info: EpisodeInfo = EpisodeInfo.NONE) =
        MyListEntry(FavouriteItem(title, info), also)

    private fun show(state: MyListUiState, actions: MyListActions = MyListActions()) {
        compose.setContent { TvGuideTheme { MyListContent(state, actions) } }
    }

    private fun assertTextExists(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().assertExists()

    private fun assertTextMissing(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    // ---- the list toggle ----

    @Test
    fun `the list toggle shows both lists with their counts`() {
        show(MyListUiState(favouritesCount = 3, watchLaterCount = 1, entries = listOf(entry(oldShow))))
        compose.onNode(hasClickAction() and hasText("Favourites") and hasText("3")).assertExists()
        compose.onNode(hasClickAction() and hasText("Watch later") and hasText("1")).assertExists()
    }

    @Test
    fun `tapping a list asks to select it`() {
        val selected = mutableListOf<TrackingList>()
        show(
            MyListUiState(favouritesCount = 1, watchLaterCount = 1, entries = listOf(entry(oldShow))),
            MyListActions(onSelectMode = { selected += it }),
        )

        compose.onNode(hasClickAction() and hasText("Watch later")).performClick()

        assertEquals(listOf(TrackingList.WATCH_LATER), selected)
    }

    @Test
    fun `the section toggle still works and asks to select the section`() {
        val kinds = mutableListOf<TitleKind>()
        show(MyListUiState(entries = listOf(entry(oldShow))), MyListActions(onSelectKind = { kinds += it }))

        compose.onNodeWithText("Movies").performClick()

        assertEquals(listOf(TitleKind.MOVIE), kinds)
    }

    @Test
    fun `the header says how many titles are in the selected list`() {
        show(MyListUiState(mode = TrackingList.WATCH_LATER, watchLaterCount = 2, entries = listOf(entry(oldShow), entry(freshShow))))
        assertTextExists("My List")
        assertTextExists("2 in Watch later")
    }

    // ---- cards ----

    @Test
    fun `cards show the title and the episode line and open the title when tapped`() {
        val opened = mutableListOf<Title>()
        val info = EpisodeInfo(newEpisode = EpisodeRef(3, 4), upcoming = null)
        show(MyListUiState(favouritesCount = 1, entries = listOf(entry(oldShow, info = info))), MyListActions(onOpenTitle = { opened += it }))

        assertTextExists("New episode: Season 3, Episode 4")
        compose.onAllNodesWithText("Old show").onFirst().performClick()

        assertEquals(listOf(oldShow), opened)
    }

    @Test
    fun `the remove button matches the list`() {
        val removed = mutableListOf<Title>()
        show(MyListUiState(favouritesCount = 1, entries = listOf(entry(oldShow))), MyListActions(onRemove = { removed += it }))
        compose.onNodeWithContentDescription("Remove Old show from Favourites").performClick()
        assertEquals(listOf(oldShow), removed)
    }

    @Test
    fun `on Watch later the remove button says Watch later`() {
        show(MyListUiState(mode = TrackingList.WATCH_LATER, watchLaterCount = 1, entries = listOf(entry(oldShow))))
        compose.onNodeWithContentDescription("Remove Old show from Watch later").assertExists()
    }

    // ---- hints ----

    @Test
    fun `on Favourites a title also on Watch later carries the hint, others do not`() {
        show(MyListUiState(favouritesCount = 2, entries = listOf(entry(oldShow, also = true), entry(freshShow))))
        compose.onAllNodesWithText("Also in Watch later").assertCountEquals(1)
        assertTextMissing("Also a Favourite")
    }

    @Test
    fun `on Watch later a title also a favourite carries the hint`() {
        show(MyListUiState(mode = TrackingList.WATCH_LATER, watchLaterCount = 2, entries = listOf(entry(oldShow, also = true), entry(freshShow))))
        compose.onAllNodesWithText("Also a Favourite").assertCountEquals(1)
        assertTextMissing("Also in Watch later")
    }

    // ---- empty states ----

    @Test
    fun `empty Favourites explains how to add one and offers to find something`() {
        var back = 0
        show(MyListUiState(), MyListActions(onBack = { back++ }))
        assertTextExists("No favourites yet")
        assertTextExists("Tap the heart on any show or movie to follow it. Favourites get new-episode alerts.")
        compose.onNodeWithText("Find something to watch").performClick()
        assertEquals(1, back)
    }

    @Test
    fun `empty Watch later explains how to add one`() {
        show(MyListUiState(mode = TrackingList.WATCH_LATER))
        assertTextExists("Nothing saved for later")
        assertTextExists("Open a show or movie and tap Watch later to keep it here for when you have time.")
    }

    @Test
    fun `an empty section whose other section has titles says so and offers to switch`() {
        val kinds = mutableListOf<TitleKind>()
        show(
            MyListUiState(kind = TitleKind.MOVIE, otherSectionCount = 2),
            MyListActions(onSelectKind = { kinds += it }),
        )
        assertTextExists("No movies in Favourites")
        assertTextExists("You have 2 TV shows here. Switch the section to see them.")
        compose.onNodeWithText("Show TV shows").performClick()
        assertEquals(listOf(TitleKind.TV), kinds)
    }

    @Test
    fun `the other section hint uses the singular and the right list name`() {
        show(MyListUiState(kind = TitleKind.TV, mode = TrackingList.WATCH_LATER, otherSectionCount = 1))
        assertTextExists("No TV shows in Watch later")
        assertTextExists("You have 1 movie here. Switch the section to see it.")
    }

    // ---- removal snackbar ----

    private val removedLater = TrackingChange(TrackingList.WATCH_LATER, oldShow, added = false)

    @Test
    fun `a removal shows a message with Undo`() {
        show(MyListUiState(mode = TrackingList.WATCH_LATER, lastChange = removedLater))
        assertTextExists("Removed Old show from Watch later")
        assertTextExists("Undo")
    }

    @Test
    fun `a favourite removal names Favourites`() {
        show(MyListUiState(lastChange = TrackingChange(TrackingList.FAVOURITES, oldShow, added = false)))
        assertTextExists("Removed Old show from Favourites")
    }

    @Test
    fun `tapping Undo asks to undo and does not also dismiss`() {
        var undone = 0
        var dismissed = 0
        show(
            MyListUiState(mode = TrackingList.WATCH_LATER, lastChange = removedLater),
            MyListActions(onUndo = { undone++ }, onDismissChange = { dismissed++ }),
        )

        compose.onNodeWithText("Undo").performClick()
        compose.mainClock.advanceTimeBy(5_000)

        assertEquals(1, undone)
        assertEquals(0, dismissed)
    }

    @Test
    fun `the message goes away by itself after three seconds`() {
        var dismissed = 0
        show(
            MyListUiState(mode = TrackingList.WATCH_LATER, lastChange = removedLater),
            MyListActions(onDismissChange = { dismissed++ }),
        )

        compose.mainClock.advanceTimeBy(2_000)
        assertEquals("still showing after 2s", 0, dismissed)
        compose.mainClock.advanceTimeBy(1_500)

        assertEquals(1, dismissed)
    }

    @Test
    fun `no change means no message`() {
        show(MyListUiState(favouritesCount = 1, entries = listOf(entry(oldShow))))
        assertTextMissing("Undo")
        compose.onAllNodesWithContentDescription("Undo").assertCountEquals(0)
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MyListContentPortraitTest : MyListContentTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class MyListContentLandscapeTest : MyListContentTestBase()
