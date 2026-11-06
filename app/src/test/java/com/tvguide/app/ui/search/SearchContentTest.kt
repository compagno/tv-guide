package com.tvguide.app.ui.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.SearchState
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
 * One Compose test per search state of the approved design (docs/designs/find-any-show), run in portrait and
 * landscape (see the two subclasses). Texts are copied from the approved mockup.
 */
@RunWith(RobolectricTestRunner::class)
abstract class SearchContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val darkWinds = title("tt1", "Dark Winds", service = Service.NETFLIX, genres = listOf("Crime"))
    private val darkAngel = title("tt2", "Dark Angel", genres = listOf("Action"))

    private fun show(
        state: SearchState,
        query: String = "dark",
        kind: TitleKind = TitleKind.TV,
        mobileDeclined: Boolean = false,
        likedIds: Set<String> = emptySet(),
        dislikedIds: Set<String> = emptySet(),
        actions: SearchActions = SearchActions(),
    ) {
        compose.setContent {
            TvGuideTheme {
                SearchContent(
                    SearchUiState(query = query, kind = kind, state = state, mobileDeclined = mobileDeclined, likedIds = likedIds, dislikedIds = dislikedIds),
                    actions,
                )
            }
        }
    }

    private fun assertTextShown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun assertTitleShown(name: String) = compose.onAllNodesWithText(name).onFirst().assertIsDisplayed()

    @Test
    fun `results show the heading with the count and every poster`() {
        show(SearchState.Results(listOf(darkWinds, darkAngel)))
        assertTextShown("Results for \"dark\"")
        assertTextShown("2 shows found")
        assertTitleShown("Dark Winds")
        assertTitleShown("Dark Angel")
    }

    @Test
    fun `the count uses movies in the movies section`() {
        val movies = listOf(title("tt3", "Dark City", kind = TitleKind.MOVIE), title("tt4", "Darkman", kind = TitleKind.MOVIE))
        show(SearchState.Results(movies), kind = TitleKind.MOVIE)
        assertTextShown("2 movies found")
    }

    @Test
    fun `one result is counted in the singular`() {
        show(SearchState.Results(listOf(darkWinds)))
        assertTextShown("1 show found")
    }

    @Test
    fun `one movie is counted in the singular`() {
        show(SearchState.Results(listOf(title("tt3", "Dark City", kind = TitleKind.MOVIE))), kind = TitleKind.MOVIE)
        assertTextShown("1 movie found")
    }

    @Test
    fun `loading shows the searching label, the progress line and the titles known so far`() {
        show(SearchState.Loading(listOf(darkWinds)))
        assertTextShown("Searching…")
        compose.onNodeWithContentDescription("Searching online").assertIsDisplayed()
        assertTitleShown("Dark Winds")
    }

    @Test
    fun `no results explains the English-only rule`() {
        show(SearchState.NoResults(hiddenByFilters = false))
        assertTextShown("Nothing found. Titles are searched in English only; check the spelling.")
    }

    @Test
    fun `no results caused by filters points at the filters`() {
        show(SearchState.NoResults(hiddenByFilters = true))
        assertTextShown("Nothing found with the current filters. Adjust or clear the filters.")
    }

    @Test
    fun `the mobile data question has Search and Cancel buttons that do their job`() {
        var searched = 0
        var cancelled = 0
        show(
            SearchState.NeedsMobileDataConsent,
            actions = SearchActions(onSearchWithMobileData = { searched++ }, onDeclineMobileData = { cancelled++ }),
        )
        assertTextShown("Search using mobile data for this one search?")
        assertTextShown("You are not on Wi-Fi and nothing saved on this device matches.")
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, searched)
        assertEquals(1, cancelled)
    }

    @Test
    fun `after Cancel the screen says nothing was found on the device and has no buttons`() {
        show(SearchState.NeedsMobileDataConsent, mobileDeclined = true)
        assertTextShown("Nothing found on this device. Connect to Wi-Fi to search online.")
        assertTrue(compose.onAllNodesWithText("Cancel").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `an error keeps the saved titles and offers Retry`() {
        var retried = 0
        show(SearchState.Failed(listOf(darkWinds)), actions = SearchActions(onRetry = { retried++ }))
        assertTextShown("Search failed or timed out.")
        assertTitleShown("Dark Winds")
        compose.onNodeWithText("Retry").performClick()
        assertEquals(1, retried)
    }

    @Test
    fun `saved results off Wi-Fi offer Search online with mobile data next to the heading`() {
        var searched = 0
        show(
            SearchState.Results(listOf(darkWinds), offersMobileData = true),
            actions = SearchActions(onSearchWithMobileData = { searched++ }),
        )
        assertTextShown("Results for \"dark\"")
        assertTitleShown("Dark Winds")
        compose.onNodeWithText("Search online with mobile data").assertIsDisplayed().performClick()
        assertEquals(1, searched)
    }

    @Test
    fun `the mobile data action is absent when it is not offered`() {
        show(SearchState.Results(listOf(darkWinds), offersMobileData = false))
        assertTrue(compose.onAllNodesWithText("Search online with mobile data").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the mobile data action is absent in the other states`() {
        show(SearchState.Failed(listOf(darkWinds)))
        assertTrue(compose.onAllNodesWithText("Search online with mobile data").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `a disliked result is shown and marked as disliked`() {
        show(SearchState.Results(listOf(darkWinds, darkAngel)), dislikedIds = setOf("tt2"))

        assertTitleShown("Dark Angel")
        compose.onNodeWithContentDescription("Remove dislike from Dark Angel").assertExists()
        compose.onAllNodesWithText("Disliked").assertCountEquals(1)
    }

    @Test
    fun `the dislike and move to liked actions on a result reach the caller`() {
        val disliked = mutableListOf<Title>()
        val liked = mutableListOf<Title>()
        show(
            SearchState.Results(listOf(darkWinds, darkAngel)), dislikedIds = setOf("tt2"),
            actions = SearchActions(onToggleLike = { liked += it }, onToggleDislike = { disliked += it }),
        )

        compose.onNodeWithContentDescription("Remove dislike from Dark Angel").performClick()
        compose.onNodeWithContentDescription("Move Dark Angel to Liked").performClick()

        assertEquals(listOf(darkAngel), disliked)
        assertEquals(listOf(darkAngel), liked)
    }

    @Test
    fun `idle shows nothing`() {
        show(SearchState.Idle, query = "")
        assertTrue(compose.onAllNodesWithText("Results for", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `tapping the thumbs up of the first result likes that title`() {
        val toggled = mutableListOf<Title>()
        show(
            SearchState.Results(listOf(darkWinds, darkAngel)),
            actions = SearchActions(onToggleLike = { toggled += it }),
        )
        compose.onNodeWithContentDescription("Like Dark Winds").performClick()
        assertEquals(listOf(darkWinds), toggled)
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SearchContentPortraitTest : SearchContentTestBase()

/** Phone landscape. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class SearchContentLandscapeTest : SearchContentTestBase()

/** Tablet portrait. */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class SearchContentTabletPortraitTest : SearchContentTestBase()

/** Tablet landscape. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class SearchContentTabletLandscapeTest : SearchContentTestBase()
