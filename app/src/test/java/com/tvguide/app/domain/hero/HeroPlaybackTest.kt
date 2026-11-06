package com.tvguide.app.domain.hero

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hero rules: one slide = no dots and no auto-advance; a swipe pauses auto-advance for 10 seconds. */
class HeroPlaybackTest {
    @Test
    fun `dots only with two or more slides`() {
        assertFalse(HeroPlayback.showsDots(0))
        assertFalse(HeroPlayback.showsDots(1))
        assertTrue(HeroPlayback.showsDots(2))
        assertTrue(HeroPlayback.showsDots(6))
    }

    @Test
    fun `auto-advance needs two slides and animations on`() {
        assertFalse(HeroPlayback.autoAdvances(1, reducedMotion = false))
        assertFalse(HeroPlayback.autoAdvances(0, reducedMotion = false))
        assertTrue(HeroPlayback.autoAdvances(2, reducedMotion = false))
        assertFalse(HeroPlayback.autoAdvances(4, reducedMotion = true))
    }

    @Test
    fun `next page wraps from the last to the first`() {
        assertEquals(1, HeroPlayback.nextPage(0, 3))
        assertEquals(2, HeroPlayback.nextPage(1, 3))
        assertEquals(0, HeroPlayback.nextPage(2, 3))
    }

    @Test
    fun `next page with zero or one slide stays on the first page without crashing`() {
        assertEquals(0, HeroPlayback.nextPage(0, 0))
        assertEquals(0, HeroPlayback.nextPage(0, 1))
    }

    @Test
    fun `a swipe pauses auto-advance for ten seconds`() {
        assertTrue(HeroPlayback.isPaused(lastSwipeAtMillis = 1_000, nowMillis = 1_000))
        assertTrue(HeroPlayback.isPaused(lastSwipeAtMillis = 1_000, nowMillis = 10_999))
        assertFalse(HeroPlayback.isPaused(lastSwipeAtMillis = 1_000, nowMillis = 11_000))
    }

    @Test
    fun `never swiped means not paused`() {
        assertFalse(HeroPlayback.isPaused(lastSwipeAtMillis = null, nowMillis = 5_000))
    }
}
