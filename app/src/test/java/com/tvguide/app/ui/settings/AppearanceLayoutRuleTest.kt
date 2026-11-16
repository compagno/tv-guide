package com.tvguide.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Appearance and Colours pages (design appearance-v3, "Landscape"): two independent panes from 700dp wide or any
 * landscape; the preview pane gets 44% by default, 40% from 900dp wide and 42% on a short screen (short wins over wide, as the
 * mockup's CSS order says); a compact preview under 500dp tall; a single column on portrait phones.
 */
class AppearanceLayoutRuleTest {
    @Test
    fun `a portrait phone has one column and the full preview`() {
        val layout = AppearanceLayoutRule.of(widthDp = 360f, heightDp = 640f)
        assertFalse(layout.twoPanes)
        assertFalse(layout.compactPreview)
    }

    @Test
    fun `a big portrait phone is still one column`() {
        assertFalse(AppearanceLayoutRule.of(widthDp = 412f, heightDp = 915f).twoPanes)
    }

    @Test
    fun `a phone in landscape has two panes, a compact preview and 42 percent for the preview`() {
        val layout = AppearanceLayoutRule.of(widthDp = 640f, heightDp = 360f)
        assertTrue(layout.twoPanes)
        assertTrue(layout.compactPreview)
        assertEquals(0.42f, layout.previewFraction, 0.0001f)
    }

    @Test
    fun `a big phone in landscape is the same`() {
        val layout = AppearanceLayoutRule.of(widthDp = 915f, heightDp = 412f)
        assertTrue(layout.twoPanes)
        assertTrue(layout.compactPreview)
    }

    @Test
    fun `a tablet in portrait has two panes, the full preview and the default 44 percent`() {
        val layout = AppearanceLayoutRule.of(widthDp = 800f, heightDp = 1280f)
        assertTrue(layout.twoPanes)
        assertFalse(layout.compactPreview)
        assertEquals(0.44f, layout.previewFraction, 0.0001f)
    }

    @Test
    fun `from 700dp up to 899dp wide and tall the preview pane is the default 44 percent`() {
        listOf(700f, 800f, 899f).forEach {
            assertEquals("$it wide", 0.44f, AppearanceLayoutRule.of(widthDp = it, heightDp = 1200f).previewFraction, 0.0001f)
        }
    }

    @Test
    fun `a wide tall screen from 900dp gets 40 percent`() {
        assertEquals(0.40f, AppearanceLayoutRule.of(widthDp = 1280f, heightDp = 800f).previewFraction, 0.0001f)
        assertEquals(0.40f, AppearanceLayoutRule.of(widthDp = 900f, heightDp = 1280f).previewFraction, 0.0001f)
        assertEquals(0.40f, AppearanceLayoutRule.of(widthDp = 1280f, heightDp = 800f).previewFraction, 0.0001f)
    }

    @Test
    fun `a short screen gets 42 percent, also when it is 900dp wide or more`() {
        // The mockup lists .short after .wide, so short wins: 915 x 412 (a big phone sideways) is 42 percent, not 40.
        assertEquals(0.42f, AppearanceLayoutRule.of(widthDp = 640f, heightDp = 360f).previewFraction, 0.0001f)
        assertEquals(0.42f, AppearanceLayoutRule.of(widthDp = 915f, heightDp = 412f).previewFraction, 0.0001f)
        assertEquals(0.42f, AppearanceLayoutRule.of(widthDp = 1280f, heightDp = 499f).previewFraction, 0.0001f)
    }

    @Test
    fun `exactly 700dp wide in portrait switches to two panes, one less does not`() {
        assertTrue(AppearanceLayoutRule.of(widthDp = 700f, heightDp = 1000f).twoPanes)
        assertFalse(AppearanceLayoutRule.of(widthDp = 699f, heightDp = 1000f).twoPanes)
    }

    @Test
    fun `any landscape uses two panes, even a narrow one`() {
        assertTrue(AppearanceLayoutRule.of(widthDp = 480f, heightDp = 400f).twoPanes)
    }

    @Test
    fun `the preview is compact under 500dp tall and full from 500dp`() {
        assertTrue(AppearanceLayoutRule.of(widthDp = 800f, heightDp = 499f).compactPreview)
        assertFalse(AppearanceLayoutRule.of(widthDp = 800f, heightDp = 500f).compactPreview)
    }
}
