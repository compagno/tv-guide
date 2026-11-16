package com.tvguide.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Notification time row (design appearance-v2, "Flexible row layout"): the value box stays at the end of the row while
 * the row is at least 22 text sizes wide; below that it drops under the subtitle so the title is never squeezed.
 */
class RowLayoutRuleTest {
    private val bodyTextDp = 13f

    @Test
    fun `the limit is 22 text sizes`() {
        assertEquals(22, RowLayoutRule.MIN_ROW_WIDTH_IN_TEXT_SIZES)
    }

    @Test
    fun `exactly 22 text sizes wide keeps the box at the end`() {
        assertTrue(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 22 * bodyTextDp, textSizeDp = bodyTextDp))
    }

    @Test
    fun `a little narrower drops the box`() {
        assertFalse(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 22 * bodyTextDp - 0.5f, textSizeDp = bodyTextDp))
    }

    @Test
    fun `a normal phone at normal font size keeps the box at the end`() {
        assertTrue(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 328f, textSizeDp = bodyTextDp)) // 360dp wide screen minus gutters
    }

    @Test
    fun `a big font on a small phone drops the box`() {
        assertFalse(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 328f, textSizeDp = bodyTextDp * 1.3f)) // 130%: limit is 371dp
        assertFalse(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 328f, textSizeDp = bodyTextDp * 2.0f)) // 200%
    }

    @Test
    fun `the tablet width at the maximum font scale still has room`() {
        assertTrue(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 640f, textSizeDp = bodyTextDp * 1.9f)) // limit is 543dp
        assertFalse(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 540f, textSizeDp = bodyTextDp * 2.0f)) // limit is 572dp
    }

    @Test
    fun `a zero width row never keeps the box at the end`() {
        assertFalse(RowLayoutRule.valueBoxAtEnd(rowWidthDp = 0f, textSizeDp = bodyTextDp))
    }
}
