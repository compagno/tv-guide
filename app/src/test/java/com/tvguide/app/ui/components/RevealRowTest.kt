package com.tvguide.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `RevealRow` (design detail-disliked-liked-row part 3): a Home row that grows, fades in and rises in 300 ms (after an
 * optional delay) when it becomes visible, and collapses out over 220 ms when it is hidden; instant with reduced
 * motion; no animation for a row that is visible when first composed (app start). The position of the "below" text
 * shows how much room the row takes right now, so rows below move smoothly. (Fade and rise are not measurable here.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class RevealRowTest {
    @get:Rule
    val compose = createComposeRule()

    private var visible by mutableStateOf(true)

    private fun show(startVisible: Boolean, delayMillis: Int = 0, reducedMotion: Boolean = false) {
        visible = startVisible
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                Column {
                    Text("above")
                    RevealRow(visible = visible, delayMillis = delayMillis, reducedMotion = reducedMotion) {
                        Box(Modifier.height(100.dp)) { Text("row content") }
                    }
                    Text("below")
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun belowTop() = compose.onNodeWithText("below").fetchSemanticsNode().boundsInRoot.top

    private fun aboveBottom() = compose.onNodeWithText("above").fetchSemanticsNode().boundsInRoot.bottom

    /** Where "below" is when the row has taken no room at all (just under "above"). */
    private fun collapsedBelowTop() = aboveBottom()

    @Test
    fun `a row visible from the start is there at once, without growing`() {
        show(startVisible = true)
        val first = belowTop()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(first, belowTop(), 0.5f)
        compose.onNodeWithText("row content").assertExists()
    }

    @Test
    fun `a row hidden from the start takes no room and leaves no trace`() {
        show(startVisible = false)
        compose.onAllNodesWithText("row content").assertCountEquals(0)
        assertEquals(collapsedBelowTop(), belowTop(), 0.5f)
    }

    @Test
    fun `showing the row grows it smoothly to full size`() {
        show(startVisible = false)
        val start = belowTop()
        visible = true
        compose.mainClock.advanceTimeBy(150)
        val middle = belowTop()
        compose.mainClock.advanceTimeBy(1_000)
        val end = belowTop()
        assertTrue("room must grow: $start < $middle < $end", start < middle && middle < end)
        assertTrue("full size is the 100dp content", end - start > 100f) // px, density is at least 1
    }

    @Test
    fun `the growth takes about 300 ms`() {
        show(startVisible = false)
        visible = true
        compose.mainClock.advanceTimeBy(1_000)
        val end = belowTop()
        visible = false
        compose.mainClock.advanceTimeBy(1_000)
        visible = true
        compose.mainClock.advanceTimeBy(200)
        assertTrue("still growing at 200 ms", belowTop() < end - 0.5f)
        compose.mainClock.advanceTimeBy(100)
        assertEquals("full at 350 ms", end, belowTop(), 0.5f)
    }

    @Test
    fun `a delay holds the growth back, then it grows`() {
        show(startVisible = false, delayMillis = 80)
        val start = belowTop()
        visible = true
        compose.mainClock.advanceTimeBy(60)
        assertEquals("nothing moves during the delay", start, belowTop(), 0.5f)
        compose.mainClock.advanceTimeBy(150)
        assertTrue("grows after the delay", belowTop() > start + 0.5f)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(belowTop() > start + 100f)
    }

    @Test
    fun `with reduced motion the row is full size at once`() {
        show(startVisible = false, reducedMotion = true)
        val start = belowTop()
        visible = true
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        val soon = belowTop()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(belowTop(), soon, 0.5f)
        assertTrue(soon > start + 100f)
    }

    @Test
    fun `hiding the row collapses it over about 220 ms and leaves no trace`() {
        show(startVisible = true)
        val full = belowTop()
        visible = false
        compose.mainClock.advanceTimeBy(100)
        val middle = belowTop()
        assertTrue("collapsing: $middle between ${collapsedBelowTop()} and $full", middle < full - 0.5f && middle > collapsedBelowTop() + 0.5f)
        compose.mainClock.advanceTimeBy(150) // about 250 ms in total
        compose.onAllNodesWithText("row content").assertCountEquals(0)
        assertEquals(collapsedBelowTop(), belowTop(), 0.5f)
    }

    @Test
    fun `with reduced motion hiding is instant too`() {
        show(startVisible = true, reducedMotion = true)
        visible = false
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onAllNodesWithText("row content").assertCountEquals(0)
        assertEquals(collapsedBelowTop(), belowTop(), 0.5f)
    }
}
