package com.tvguide.app.ui.home

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchUiState
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Home rows when nothing is liked (design detail-disliked-liked-row part 3): "Your picks" is hidden until the first
 * like, then it (and the first "Because you liked" row) animate in; no animation at app start; the hint bubble sits on
 * the hero Like button. Where "Top shows" sits tells how much room the rows above take.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class HomeLikedRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo", genres = listOf("Drama", "Sci-Fi"))
    private val andor = title("tt2", "Andor", genres = listOf("Drama", "Sci-Fi"))
    private val likedSilo = listOf(FavouriteItem(silo, EpisodeInfo.NONE))
    private val heroSlide = HeroItem(title("tt5", "Shogun"), EpisodeRef(1, 10), HeroSource.TRENDING)
    private val becauseSilo = listOf(BecauseRow(silo, listOf(andor)))
    private val hintText = "Like a title to get suggestions"

    /** Home with rows ready, nothing liked, a Top row and a hero. */
    private val nothingLiked = HomeUiState(isScanning = false, rowsLoaded = true, hero = listOf(heroSlide), top = listOf(andor))

    private var state by mutableStateOf(nothingLiked)
    private val actions = HomeActions(
        onSelectKind = {}, onSearchChange = {}, onToggleFilterPanel = {}, onToggleService = {}, onToggleGenre = {},
        onClearFilters = {}, onToggleLike = {}, onToggleDislike = {}, onToggleShowDisliked = {}, onTitleClick = {},
        onSeeAll = {}, onSeeAllBecause = {},
    )

    private fun show(initial: HomeUiState, reducedMotion: Boolean = false, actions: HomeActions = this.actions) {
        state = initial
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                HomeScreen(
                    state = state, search = SearchUiState(), actions = actions, searchActions = SearchActions(),
                    gridState = rememberLazyGridState(), scrollDistance = ScrollDistanceState(), reducedMotion = reducedMotion,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun topRowY() = compose.onNodeWithText("Top shows").fetchSemanticsNode().boundsInRoot.top

    // ---- hidden until the first like ----

    @Test
    fun `with nothing liked there is no Your picks row and no empty hint for it`() {
        show(nothingLiked)
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
        compose.onAllNodesWithText("Tap the thumbs up on any title to add it here.").assertCountEquals(0)
        compose.onNodeWithText("Top shows").assertExists()
    }

    @Test
    fun `with nothing liked while the scan runs there is still no Your picks row`() {
        show(HomeUiState(isScanning = true, rowsLoaded = true))
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
    }

    @Test
    fun `a liked title shows the row`() {
        show(nothingLiked.copy(liked = likedSilo))
        compose.onNodeWithText("Your picks").assertExists()
    }

    // ---- no animation at app start ----

    @Test
    fun `at app start with likes the rows are simply there, nothing moves`() {
        show(nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo))
        val first = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    @Test
    fun `likes that arrive when the first state becomes ready do not animate`() {
        show(HomeUiState(isScanning = true, rowsLoaded = false)) // before the saved likes are read
        state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo)
        compose.mainClock.advanceTimeByFrame()
        val first = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    // ---- the first like ----

    @Test
    fun `the first like grows Your picks in and the rows below shift smoothly`() {
        show(nothingLiked)
        val before = topRowY()
        state = nothingLiked.copy(liked = likedSilo)
        compose.mainClock.advanceTimeBy(120)
        val middle = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        val after = topRowY()
        compose.onNodeWithText("Your picks").assertExists()
        assertTrue("Top moves down gradually: $before < $middle < $after", before < middle && middle < after)
    }

    @Test
    fun `the first like with similar titles also brings in the first Because row`() {
        show(nothingLiked)
        state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo)
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Your picks").assertExists()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1)
    }

    @Test
    fun `the first like without similar titles brings in only Your picks`() {
        show(nothingLiked)
        state = nothingLiked.copy(liked = likedSilo, becauseRows = emptyList())
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Your picks").assertExists()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(0)
    }

    @Test
    fun `with reduced motion the rows are in place at once`() {
        show(nothingLiked, reducedMotion = true)
        val before = topRowY()
        state = nothingLiked.copy(liked = likedSilo)
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        val soon = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Your picks").assertExists()
        assertTrue("Top moved down for the new row: $before < $soon", soon > before + 1f)
        assertEquals(soon, topRowY(), 0.5f)
    }

    // ---- the 80 ms stagger and the first-like-only rule ----

    private fun yOf(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `the first Because row starts 80 ms after Your picks`() {
        show(nothingLiked)
        state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo)
        compose.mainClock.advanceTimeByFrame() // inside the 80 ms delay
        val picksRoom = yOf("Because you liked") - yOf("Your picks")
        val becauseRoom = topRowY() - yOf("Because you liked")
        compose.mainClock.advanceTimeBy(48) // still before 80 ms
        assertTrue("Your picks keeps growing", yOf("Because you liked") - yOf("Your picks") > picksRoom + 1f)
        assertEquals("the Because row has not started", becauseRoom, topRowY() - yOf("Because you liked"), 1f)
        compose.mainClock.advanceTimeBy(1_500)
        assertTrue("the Because row got its room later", topRowY() - yOf("Because you liked") > becauseRoom + 1f)
    }

    @Test
    fun `a second like while Your picks is visible does not animate`() {
        show(nothingLiked.copy(liked = likedSilo))
        val before = topRowY()
        state = nothingLiked.copy(liked = likedSilo + FavouriteItem(andor, EpisodeInfo.NONE))
        compose.mainClock.advanceTimeByFrame()
        assertEquals(before, topRowY(), 0.5f)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(before, topRowY(), 0.5f)
    }

    @Test
    fun `a Because row that appears later, with Your picks already shown, does not animate`() {
        show(nothingLiked.copy(liked = likedSilo))
        state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo)
        compose.mainClock.advanceTimeByFrame()
        val first = topRowY()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    @Test
    fun `removing the last like also collapses the Because row`() {
        show(nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo))
        val full = topRowY()
        state = nothingLiked
        compose.mainClock.advanceTimeBy(100)
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1) // still collapsing
        val middle = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
        assertTrue("Top moves up in steps: $full > $middle > ${topRowY()}", full > middle && middle > topRowY())
    }

    // ---- removing the last like ----

    @Test
    fun `removing the last like collapses the row and Top moves back up`() {
        show(nothingLiked.copy(liked = likedSilo))
        val withRow = topRowY()
        state = nothingLiked
        compose.mainClock.advanceTimeBy(100)
        val middle = topRowY()
        compose.mainClock.advanceTimeBy(1_000)
        val without = topRowY()
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
        assertTrue("Top moves up gradually: $withRow > $middle > $without", withRow > middle && middle > without)
    }

    // ---- hint on the hero ----

    @Test
    fun `the hint shows on the hero when the state says so`() {
        show(nothingLiked.copy(showLikeHint = true))
        compose.onNodeWithText(hintText).assertExists()
    }

    @Test
    fun `no hint when the state does not ask for it`() {
        show(nothingLiked.copy(showLikeHint = false))
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
    }

    @Test
    fun `no hint while the hero is only a placeholder`() {
        show(HomeUiState(isScanning = true, rowsLoaded = true, showLikeHint = true))
        compose.onAllNodesWithText(hintText).assertCountEquals(0)
    }

    @Test
    fun `the hint takes no room, Top stays where it is`() {
        show(nothingLiked.copy(showLikeHint = true))
        val withHint = topRowY()
        state = nothingLiked.copy(showLikeHint = false)
        compose.mainClock.advanceTimeBy(500)
        assertEquals(withHint, topRowY(), 0.5f)
    }

    @Test
    fun `the close button asks the screen to dismiss the hint`() {
        var dismissed = 0
        show(nothingLiked.copy(showLikeHint = true), actions = actions.copy(onDismissLikeHint = { dismissed++ }))
        compose.onNodeWithContentDescription("Dismiss hint").performClick()
        assertEquals(1, dismissed)
    }
}
