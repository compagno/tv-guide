package com.tvguide.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Auto-hide: the hidden bar leaves a solid 16dp strip IN the layout (so pages end above it); reveal touches count ONLY on the visible strip (owner request 2026-11-17). */
class BottomBarStripTest {
    private val now = 10_000L
    private val hidden = BottomBarReveal()
    private val revealed = BottomBarReveal().reveal(now)

    @Test
    fun `strip is 16dp`() {
        assertEquals(16, BottomBarVisibility.STRIP_DP)
    }

    @Test
    fun `a touch on the strip counts, measured from the screen edge`() {
        assertTrue(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 0f))
        assertTrue(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 8f))
        assertTrue(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 15.9f))
    }

    @Test
    fun `a touch just above or beside the strip does not count, so the page gets it`() {
        assertFalse(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 16f))
        assertFalse(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 16.1f))
        assertFalse(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = 40f))
        assertFalse(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = -0.1f))
    }

    /** The rail uses the same rule: the distance is measured from the bar's OWN edge (left edge for the rail). */
    @Test
    fun `the rule is the same for the rail strip, measured from the left edge`() {
        assertTrue(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = BottomBarVisibility.STRIP_DP - 0.1f))
        assertFalse(BottomBarVisibility.hitsStrip(distanceFromEdgeDp = BottomBarVisibility.STRIP_DP.toFloat()))
    }

    @Test
    fun `the old 48dp zone is gone, the hit area equals the visible strip`() {
        val firstMissDp = (0..100).first { !BottomBarVisibility.hitsStrip(it.toFloat()) }
        assertEquals(BottomBarVisibility.STRIP_DP, firstMissDp)
    }

    @Test
    fun `the strip takes layout space whenever auto-hide applies, hidden or revealed`() {
        assertTrue(BottomBarVisibility.reservesStrip(true, AppDestination.WatchLater, hidden, now))
        assertTrue(BottomBarVisibility.reservesStrip(true, AppDestination.WatchLater, revealed, now))
    }

    @Test
    fun `no strip on Home or when auto-hide is off`() {
        assertFalse(BottomBarVisibility.reservesStrip(true, AppDestination.Home, hidden, now))
        assertFalse(BottomBarVisibility.reservesStrip(false, AppDestination.WatchLater, hidden, now))
        assertFalse(BottomBarVisibility.reservesStrip(false, AppDestination.Home, revealed, now))
    }

    @Test
    fun `the strip stays when the reveal times out`() {
        val later = now + BottomBarReveal.AUTO_HIDE_MILLIS
        assertTrue(BottomBarVisibility.reservesStrip(true, AppDestination.WatchLater, revealed, later))
    }
}
