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
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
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
 * The Disliked page body (design detail-disliked-liked-row part 2): the Liked page layout (title, TV Shows | Movies
 * toggle, cards without thumb, bookmark or subtitle), plus a back arrow and its own empty state per section.
 * Texts are copied from the mockup. The back arrow has the content description "Back".
 */
@RunWith(RobolectricTestRunner::class)
abstract class DislikedPageContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val emily = title("tt1", "Emily in Paris")
    private val cats = title("tt2", "Cats", kind = TitleKind.MOVIE)

    private fun entry(title: Title) = MyListEntry(FavouriteItem(title, EpisodeInfo.NONE), alsoInOtherList = false)

    private fun show(state: MyListUiState, actions: MyListActions = MyListActions()) {
        compose.setContent { TvGuideTheme { MyListContent(state, actions) } }
    }

    private fun page(kind: TitleKind = TitleKind.TV, entries: List<MyListEntry> = emptyList(), other: Int = 0) =
        MyListUiState(list = TrackingList.DISLIKED, kind = kind, entries = entries, count = entries.size, otherSectionCount = other)

    @Test
    fun `the page is titled Disliked and has the section toggle`() {
        show(page(entries = listOf(entry(emily))))
        compose.onNodeWithText("Disliked").assertExists()
        compose.onNode(hasClickAction() and hasText("TV Shows")).assertExists()
        compose.onNode(hasClickAction() and hasText("Movies")).assertExists()
    }

    @Test
    fun `the back arrow goes back`() {
        var backs = 0
        show(page(entries = listOf(entry(emily))), MyListActions(onBack = { backs++ }))
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `the Liked page has no back arrow`() {
        show(MyListUiState(list = TrackingList.FAVOURITES, entries = listOf(entry(emily))))
        compose.onAllNodesWithContentDescription("Back").assertCountEquals(0)
    }

    @Test
    fun `the Watch later page has no back arrow`() {
        show(MyListUiState(list = TrackingList.WATCH_LATER, entries = listOf(entry(emily))))
        compose.onAllNodesWithContentDescription("Back").assertCountEquals(0)
    }

    @Test
    fun `cards are plain, with title, no thumb, no bookmark, no subtitle and no Disliked marker`() {
        show(page(entries = listOf(entry(emily))))
        compose.onNodeWithText("Emily in Paris").assertExists()
        compose.onAllNodesWithContentDescription("Like", substring = true).assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Watch later", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Titles you disliked", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Disliked", substring = false).assertCountEquals(1) // only the page title
        compose.onAllNodesWithContentDescription("Disliked", substring = true, ignoreCase = true).assertCountEquals(0) // no marker for screen readers either
    }

    @Test
    fun `tapping a card opens that title`() {
        val opened = mutableListOf<Title>()
        show(page(entries = listOf(entry(emily))), MyListActions(onOpenTitle = { opened += it }))
        compose.onNodeWithText("Emily in Paris").performClick()
        assertEquals(listOf(emily), opened)
    }

    @Test
    fun `the section toggle asks to select the section`() {
        val kinds = mutableListOf<TitleKind>()
        show(page(entries = listOf(entry(emily))), MyListActions(onSelectKind = { kinds += it }))
        compose.onNode(hasClickAction() and hasText("Movies")).performClick()
        assertEquals(listOf(TitleKind.MOVIE), kinds)
    }

    @Test
    fun `an empty movies section says so and explains where Dislike is`() {
        show(page(kind = TitleKind.MOVIE))
        compose.onNodeWithText("No disliked movies").assertExists()
        compose.onNodeWithText("Movies you dislike are listed here. Use Dislike on a movie's detail screen.").assertExists()
    }

    @Test
    fun `an empty TV section has its own wording`() {
        show(page(kind = TitleKind.TV))
        compose.onNodeWithText("No disliked TV shows").assertExists()
        compose.onNodeWithText("TV shows you dislike are listed here. Use Dislike on a show's detail screen.").assertExists()
    }

    @Test
    fun `the empty state stays while the other section has titles, and offers no Browse button`() {
        show(page(kind = TitleKind.MOVIE, other = 4))
        compose.onNodeWithText("No disliked movies").assertExists()
        compose.onAllNodesWithText("Browse", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Disliked").onFirst().assertExists() // header still there, toggle still usable
    }

    @Test
    fun `a section with titles shows no empty state`() {
        show(page(kind = TitleKind.MOVIE, entries = listOf(entry(cats))))
        compose.onAllNodesWithText("No disliked", substring = true).assertCountEquals(0)
    }
}

/** Small phone. */
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port")
class DislikedPageContentSmallPhoneTest : DislikedPageContentTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class DislikedPageContentLandscapeTest : DislikedPageContentTestBase()

/** Tablet portrait. */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class DislikedPageContentTabletTest : DislikedPageContentTestBase()
