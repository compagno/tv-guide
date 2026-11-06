package com.tvguide.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shimmer band must start fully left of the block and end fully right of it, so the loop restart is invisible. */
class ShimmerMathTest {
    private val width = 200f

    @Test
    fun `at the start the whole band is left of the block`() {
        val start = ShimmerMath.bandStart(0f, width)
        assertTrue(start + ShimmerMath.bandWidth(width) <= 0f)
    }

    @Test
    fun `at the end the whole band is right of the block`() {
        assertTrue(ShimmerMath.bandStart(1f, width) >= width)
    }

    @Test
    fun `the band moves left to right and the halfway point is the block middle`() {
        val quarter = ShimmerMath.bandStart(0.25f, width)
        val half = ShimmerMath.bandStart(0.5f, width)
        assertTrue(quarter < half)
        assertEquals(width / 2, half, 0.001f) // halfway through the travel
    }

    @Test
    fun `any block width works`() {
        for (w in listOf(1f, 96f, 1000f)) {
            assertTrue(ShimmerMath.bandStart(0f, w) + ShimmerMath.bandWidth(w) <= 0f)
            assertTrue(ShimmerMath.bandStart(1f, w) >= w)
        }
    }
}
