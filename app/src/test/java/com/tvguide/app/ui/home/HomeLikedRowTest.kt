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
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-port") // tall, so every Home row is composed and measurable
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
        advance(48)
    }

    private fun topRowY() = compose.onNodeWithText("Top shows").fetchSemanticsNode().boundsInRoot.top

    // ---- hidden until the first like ----

    /**
     * Steps the manual clock frame by frame and lets the UI thread catch up after each frame (recomposition, layout):
     * advanceTimeBy in one go can skip the recompositions in between.
     */
    private fun advance(millis: Int) = repeat(millis / FRAME_MS + 1) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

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
        advance(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    @Test
    fun `likes that arrive when the first state becomes ready do not animate`() {
        show(HomeUiState(isScanning = true, rowsLoaded = false)) // before the saved likes are read
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo) }
        advance(48)
        val first = topRowY()
        advance(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    // ---- the first like ----

    @Test
    fun `the first like grows Your picks in and the rows below shift smoothly`() {
        show(nothingLiked)
        val before = topRowY()
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo) }
        advance(200)
        val middle = topRowY()
        advance(1_000)
        val after = topRowY()
        compose.onNodeWithText("Your picks").assertExists()
        assertTrue("Top moves down gradually: $before < $middle < $after", before < middle && middle < after)
    }

    @Test
    fun `the first like with similar titles also brings in the first Because row`() {
        show(nothingLiked)
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo) }
        advance(1_500)
        compose.onNodeWithText("Your picks").assertExists()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1)
    }

    @Test
    fun `the first like without similar titles brings in only Your picks`() {
        show(nothingLiked)
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = emptyList()) }
        advance(1_500)
        compose.onNodeWithText("Your picks").assertExists()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(0)
    }

    @Test
    fun `with reduced motion the rows are in place at once`() {
        show(nothingLiked, reducedMotion = true)
        val before = topRowY()
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo) }
        advance(48)
        advance(48)
        val soon = topRowY()
        advance(1_000)
        compose.onNodeWithText("Your picks").assertExists()
        assertTrue("Top moved down for the new row: $before < $soon", soon > before + 1f)
        assertEquals(soon, topRowY(), 0.5f)
    }

    // ---- the 80 ms stagger and the first-like-only rule ----

    private fun hasNode(text: String) =
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun yOf(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().fetchSemanticsNode().positionInRoot.y

    @Test
    fun `the first Because row starts 80 ms after Your picks`() {
        show(nothingLiked)
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo) }
        fun picksRoom() = if (hasNode("Because you liked")) yOf("Because you liked") - yOf("Your picks") else 0f
        fun becauseRoom() = topRowY() - yOf("Because you liked")
        // The test clock starts an animation a few frames late: wait until Your picks has started to grow.
        var frames = 0
        while (picksRoom() < 1f && frames++ < 100) advance(0)
        assertTrue("Your picks started to grow", picksRoom() >= 1f)
        val picksAtStart = picksRoom()
        val becauseAtStart = becauseRoom()
        advance(48) // three frames: well before the Because row's own start (80 ms after Your picks)
        assertTrue("Your picks keeps growing: $picksAtStart -> ${picksRoom()}", picksRoom() > picksAtStart + 1f)
        assertEquals("the Because row has not started", becauseAtStart, becauseRoom(), 1f)
        advance(1_500)
        assertTrue("the Because row got its room later", becauseRoom() > becauseAtStart + 1f)
    }

    @Test
    fun `a second like while Your picks is visible does not animate`() {
        show(nothingLiked.copy(liked = likedSilo))
        val before = topRowY()
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo + FavouriteItem(andor, EpisodeInfo.NONE)) }
        advance(48)
        assertEquals(before, topRowY(), 0.5f)
        advance(1_000)
        assertEquals(before, topRowY(), 0.5f)
    }

    @Test
    fun `a Because row that appears later, with Your picks already shown, does not animate`() {
        show(nothingLiked.copy(liked = likedSilo))
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo) }
        advance(48)
        val first = topRowY()
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1)
        advance(1_000)
        assertEquals(first, topRowY(), 0.5f)
    }

    @Test
    fun `removing the last like also collapses the Because row`() {
        show(nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo))
        val full = topRowY()
        compose.runOnIdle { state = nothingLiked }
        advance(150)
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(1) // still collapsing
        val middle = topRowY()
        advance(1_000)
        compose.onAllNodesWithText("Because you liked", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Your picks").assertCountEquals(0)
        assertTrue("Top moves up in steps: $full > $middle > ${topRowY()}", full > middle && middle > topRowY())
    }

    // ---- section switch ----

    @Test
    fun `while a new section loads Your picks does not collapse, and then nothing animates`() {
        show(nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo))
        val before = topRowY()
        // The state of a section switch: nothing known yet, rows not loaded.
        compose.runOnIdle { state = HomeUiState(isScanning = true, rowsLoaded = false, top = listOf(andor)) }
        advance(400) // longer than a collapse (220 ms)
        compose.onNodeWithText("Your picks").assertExists() // not collapsed, the placeholders only replace the other rows
        // The new section has liked titles too: the row stays, nothing animates.
        compose.runOnIdle { state = nothingLiked.copy(liked = likedSilo, becauseRows = becauseSilo) }
        advance(1_000)
        assertEquals(before, topRowY(), 0.5f)
    }

    // ---- removing the last like ----

    @Test
    fun `removing the last like collapses the row and Top moves back up`() {
        show(nothingLiked.copy(liked = likedSilo))
        val withRow = topRowY()
        compose.runOnIdle { state = nothingLiked }
        advance(150)
        val middle = topRowY()
        advance(1_000)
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
        compose.runOnIdle { state = nothingLiked.copy(showLikeHint = false) }
        advance(500)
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

/** One frame of the test clock. */
private const val FRAME_MS = 16
