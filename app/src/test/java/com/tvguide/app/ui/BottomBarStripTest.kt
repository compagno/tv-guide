package com.tvguide.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Auto-hide: the hidden bar leaves a solid 16dp strip IN the layout (so pages end above it); the touch zone stays 48dp. */
class BottomBarStripTest {
    private val now = 10_000L
    private val hidden = BottomBarReveal()
    private val revealed = BottomBarReveal().reveal(now)

    @Test
    fun `strip is 16dp and the touch zone 48dp`() {
        assertEquals(16, BottomBarVisibility.STRIP_DP)
        assertEquals(48, BottomBarVisibility.TOUCH_ZONE_DP)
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
