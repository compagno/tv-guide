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
 * The Liked page and the Watch later page (approved design docs/designs/lists-and-polish, part 3). Both pages use
 * the same content; [MyListUiState.list] says which one is drawn. There is no Liked | Watch later toggle any more,
 * only the TV Shows | Movies toggle. Texts are copied from the mockup.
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

    private val likedList = TrackingList.FAVOURITES
    private val laterList = TrackingList.WATCH_LATER

    // ---- headers ----

    @Test
    fun `the Liked page says what it lists, which section and how many`() {
        show(MyListUiState(list = likedList, kind = TitleKind.TV, count = 7, entries = listOf(entry(oldShow))))
        assertTextExists("Titles you liked · TV Shows · 7")
    }

    @Test
    fun `the Watch later page has its own subtitle`() {
        show(MyListUiState(list = laterList, kind = TitleKind.MOVIE, count = 2, entries = listOf(entry(oldShow))))
        assertTextExists("Titles to watch later · Movies · 2")
    }

    @Test
    fun `an empty list leaves the count out of the subtitle`() {
        show(MyListUiState(list = likedList, kind = TitleKind.TV, count = 0))
        assertTextExists("Titles you liked · TV Shows")
        assertTextMissing("TV Shows · 0")
    }

    // ---- toggles ----

    @Test
    fun `there is no list toggle any more, only the section toggle`() {
        show(MyListUiState(list = likedList, count = 3, entries = listOf(entry(oldShow))))
        compose.onNode(hasClickAction() and hasText("Watch later")).assertDoesNotExist()
        compose.onNode(hasClickAction() and hasText("TV Shows")).assertExists()
        compose.onNode(hasClickAction() and hasText("Movies")).assertExists()
    }

    @Test
    fun `the Watch later page has no Liked button either`() {
        show(MyListUiState(list = laterList, count = 1, entries = listOf(entry(oldShow))))
        compose.onNode(hasClickAction() and hasText("Liked")).assertDoesNotExist()
    }

    @Test
    fun `the section toggle still works and asks to select the section`() {
        val kinds = mutableListOf<TitleKind>()
        show(MyListUiState(entries = listOf(entry(oldShow))), MyListActions(onSelectKind = { kinds += it }))

        compose.onNodeWithText("Movies").performClick()

        assertEquals(listOf(TitleKind.MOVIE), kinds)
    }

    // ---- cards ----

    @Test
    fun `cards show the title and the episode line and open the title when tapped`() {
        val opened = mutableListOf<Title>()
        val info = EpisodeInfo(newEpisode = EpisodeRef(3, 4), upcoming = null)
        show(MyListUiState(count = 1, entries = listOf(entry(oldShow, info = info))), MyListActions(onOpenTitle = { opened += it }))

        assertTextExists("New episode: Season 3, Episode 4")
        compose.onAllNodesWithText("Old show").onFirst().performClick()

        assertEquals(listOf(oldShow), opened)
    }

    @Test
    fun `on the Liked page the remove button says Liked`() {
        val removed = mutableListOf<Title>()
        show(MyListUiState(list = likedList, count = 1, entries = listOf(entry(oldShow))), MyListActions(onRemove = { removed += it }))
        compose.onNodeWithContentDescription("Remove Old show from Liked").performClick()
        assertEquals(listOf(oldShow), removed)
    }

    @Test
    fun `on the Watch later page the remove button says Watch later`() {
        show(MyListUiState(list = laterList, count = 1, entries = listOf(entry(oldShow))))
        compose.onNodeWithContentDescription("Remove Old show from Watch later").assertExists()
    }

    // ---- hints ----

    @Test
    fun `on the Liked page a title also on Watch later carries the hint, others do not`() {
        show(MyListUiState(list = likedList, count = 2, entries = listOf(entry(oldShow, also = true), entry(freshShow))))
        compose.onAllNodesWithText("Also in Watch later").assertCountEquals(1)
        assertTextMissing("Also Liked")
    }

    @Test
    fun `on the Watch later page a title also liked carries the hint`() {
        show(MyListUiState(list = laterList, count = 2, entries = listOf(entry(oldShow, also = true), entry(freshShow))))
        compose.onAllNodesWithText("Also Liked").assertCountEquals(1)
        assertTextMissing("Also in Watch later")
    }

    // ---- empty states (one per page and section) ----

    @Test
    fun `empty Liked TV explains how to add one and mentions new episode alerts`() {
        show(MyListUiState(list = likedList, kind = TitleKind.TV))
        assertTextExists("No liked TV shows yet")
        assertTextExists("Tap the thumbs up on any title and it appears here. Liked shows also tell you when a new episode drops.")
        compose.onNodeWithText("Browse TV shows").assertExists()
    }

    @Test
    fun `empty Liked movies has its own wording`() {
        show(MyListUiState(list = likedList, kind = TitleKind.MOVIE))
        assertTextExists("No liked movies yet")
        assertTextExists("Liked movies help us suggest more you will enjoy.")
        assertTextMissing("new episode drops")
        compose.onNodeWithText("Browse movies").assertExists()
    }

    @Test
    fun `empty Watch later says it does not change suggestions`() {
        show(MyListUiState(list = laterList, kind = TitleKind.TV))
        assertTextExists("Nothing to watch later")
        assertTextExists("Open any title and tap Watch later to keep it here for when you have time. It does not change what we suggest.")
        compose.onNodeWithText("Browse TV shows").assertExists()
    }

    @Test
    fun `empty Watch later movies offers to browse movies`() {
        show(MyListUiState(list = laterList, kind = TitleKind.MOVIE))
        compose.onNodeWithText("Browse movies").assertExists()
    }

    @Test
    fun `the Browse button takes the user to Home`() {
        var browsed = 0
        show(MyListUiState(list = likedList), MyListActions(onBrowse = { browsed++ }))
        compose.onNodeWithText("Browse TV shows").performClick()
        assertEquals(1, browsed)
    }

    @Test
    fun `a section with titles shows no empty state`() {
        show(MyListUiState(count = 1, entries = listOf(entry(oldShow))))
        assertTextMissing("No liked")
        assertTextMissing("Browse")
    }

    // ---- page titles ----

    @Test
    fun `the Liked page is titled exactly Liked`() {
        show(MyListUiState(list = likedList, count = 1, entries = listOf(entry(oldShow))))
        compose.onNodeWithText("Liked").assertExists()
        compose.onAllNodesWithText("Watch later").assertCountEquals(0)
    }

    @Test
    fun `the Watch later page is titled exactly Watch later`() {
        show(MyListUiState(list = laterList, count = 1, entries = listOf(entry(oldShow))))
        compose.onNodeWithText("Watch later").assertExists()
        compose.onAllNodesWithText("Liked").assertCountEquals(0)
    }

    // ---- empty section while the other section has titles ----

    @Test
    fun `an empty section whose other section has titles says so and offers to switch`() {
        val kinds = mutableListOf<TitleKind>()
        show(
            MyListUiState(list = likedList, kind = TitleKind.MOVIE, otherSectionCount = 2),
            MyListActions(onSelectKind = { kinds += it }),
        )
        assertTextExists("No liked movies yet")
        assertTextExists("You have 2 TV shows here. Switch the section to see them.")
        compose.onNodeWithText("Show TV shows").performClick()
        assertEquals(listOf(TitleKind.TV), kinds)
    }

    @Test
    fun `the other section hint uses the singular`() {
        show(MyListUiState(list = laterList, kind = TitleKind.TV, otherSectionCount = 1))
        assertTextExists("You have 1 movie here. Switch the section to see it.")
        compose.onNodeWithText("Show movies").assertExists()
    }

    @Test
    fun `no other section titles means no switch offer`() {
        show(MyListUiState(list = likedList, kind = TitleKind.MOVIE, otherSectionCount = 0))
        assertTextMissing("You have")
        assertTextMissing("Show TV shows")
    }

    @Test
    fun `a section with titles never shows the switch offer`() {
        show(MyListUiState(count = 1, otherSectionCount = 3, entries = listOf(entry(oldShow))))
        assertTextMissing("You have")
    }

    // ---- removal snackbar ----

    private val removedLater = TrackingChange(TrackingList.WATCH_LATER, oldShow, added = false)

    @Test
    fun `a Watch later removal shows a message with Undo`() {
        show(MyListUiState(list = laterList, lastChange = removedLater))
        assertTextExists("Removed Old show from Watch later")
        assertTextExists("Undo")
    }

    @Test
    fun `a Liked removal names Liked`() {
        show(MyListUiState(lastChange = TrackingChange(TrackingList.FAVOURITES, oldShow, added = false)))
        assertTextExists("Removed Old show from Liked")
    }

    @Test
    fun `tapping Undo asks to undo and does not also dismiss`() {
        var undone = 0
        var dismissed = 0
        show(
            MyListUiState(list = laterList, lastChange = removedLater),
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
        show(MyListUiState(list = laterList, lastChange = removedLater), MyListActions(onDismissChange = { dismissed++ }))

        compose.mainClock.advanceTimeBy(2_000)
        assertEquals("still showing after 2s", 0, dismissed)
        compose.mainClock.advanceTimeBy(1_500)

        assertEquals(1, dismissed)
    }

    @Test
    fun `no change means no message`() {
        show(MyListUiState(count = 1, entries = listOf(entry(oldShow))))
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
