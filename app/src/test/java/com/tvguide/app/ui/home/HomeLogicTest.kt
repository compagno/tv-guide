package com.tvguide.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackToTopPolicyTest {
    @Test
    fun `hidden at the top`() {
        assertFalse(BackToTopPolicy.shouldShow(0f))
    }

    @Test
    fun `hidden for a small scroll`() {
        assertFalse(BackToTopPolicy.shouldShow(300f))
    }

    @Test
    fun `hidden exactly at 700dp`() {
        assertFalse(BackToTopPolicy.shouldShow(700f))
    }

    @Test
    fun `shown just past 700dp`() {
        assertTrue(BackToTopPolicy.shouldShow(700.5f))
    }

    @Test
    fun `shown far down`() {
        assertTrue(BackToTopPolicy.shouldShow(5000f))
    }

    @Test
    fun `overscroll above the top counts as top`() {
        assertFalse(BackToTopPolicy.shouldShow(-40f))
    }
}

class CarouselLimitTest {
    @Test
    fun `empty list stays empty`() {
        assertEquals(emptyList<Int>(), emptyList<Int>().forCarousel())
    }

    @Test
    fun `twelve items are all shown`() {
        val items = (1..12).toList()
        assertEquals(items, items.forCarousel())
    }

    @Test
    fun `more than twelve are cut to the first twelve in order`() {
        assertEquals((1..12).toList(), (1..15).toList().forCarousel())
    }
}

class ScrollDistanceTest {
    private val density = 2f

    @Test
    fun `scrolling down adds the distance in dp`() {
        // 200px consumed upwards on a 2x screen = 100dp
        assertEquals(100f, ScrollDistance.next(0f, -200f, density, canScrollBackward = true), 0.01f)
    }

    @Test
    fun `distance keeps adding up`() {
        val first = ScrollDistance.next(0f, -1000f, density, canScrollBackward = true)
        assertEquals(800f, ScrollDistance.next(first, -600f, density, canScrollBackward = true), 0.01f)
    }

    @Test
    fun `scrolling back up reduces it but never below zero`() {
        assertEquals(50f, ScrollDistance.next(100f, 100f, density, canScrollBackward = true), 0.01f)
        assertEquals(0f, ScrollDistance.next(10f, 500f, density, canScrollBackward = true), 0.01f)
    }

    @Test
    fun `reaching the top resets to exactly zero`() {
        assertEquals(0f, ScrollDistance.next(37.5f, 40f, density, canScrollBackward = false), 0f)
    }

    @Test
    fun `a restored distance continues from where it was`() {
        // After rotation the saved value (900dp) is the starting point, so the arrow stays visible.
        val next = ScrollDistance.next(900f, -20f, density, canScrollBackward = true)
        assertTrue(BackToTopPolicy.shouldShow(next))
    }
}
