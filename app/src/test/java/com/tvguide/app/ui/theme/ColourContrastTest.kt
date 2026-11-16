package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourGroup
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.testutil.ColorReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The non-blocking low-contrast hint (docs/designs/appearance-v3): Like, NEW and the star under 3:1 against the page
 * background, the alert colours under 4.5:1 against the surface, the NEW label under 4.5:1 on its fill. Checked with an
 * independent WCAG function. Nothing here ever changes a colour on its own.
 */
class ColourContrastTest {
    private fun palette(background: BackgroundChoice) = ThemePalette.of(Appearance(AccentChoice.VIOLET, background))
    private fun colour(rgb: Long) = Color((0xFF000000 or rgb).toInt())
    private fun rgb(value: Long) = (0xFF000000 or value).toInt()
    private fun original(kind: ColourKind) = Color(kind.original)

    @Test
    fun `fills and icons need 3 to 1 and alert text needs 4 5 to 1`() {
        assertEquals(3.0, ColourContrast.minimumFor(ColourKind.LIKE), 0.0)
        assertEquals(3.0, ColourContrast.minimumFor(ColourKind.NEW), 0.0)
        assertEquals(3.0, ColourContrast.minimumFor(ColourKind.STAR), 0.0)
        listOf(ColourKind.ERROR, ColourKind.WARNING, ColourKind.INFO, ColourKind.SUCCESS).forEach {
            assertEquals(4.5, ColourContrast.minimumFor(it), 0.0)
        }
    }

    @Test
    fun `Like, NEW and star are measured against the page background`() {
        val dark = palette(BackgroundChoice.DARK)
        listOf(ColourKind.LIKE, ColourKind.NEW, ColourKind.STAR).forEach {
            assertEquals(it.name, ColorReference.contrast(original(it), dark.background), ColourContrast.ratio(it, original(it), dark), 0.01)
        }
    }

    @Test
    fun `the alert colours are measured against the surface`() {
        val light = palette(BackgroundChoice.LIGHT)
        listOf(ColourKind.ERROR, ColourKind.WARNING, ColourKind.INFO, ColourKind.SUCCESS).forEach {
            assertEquals(it.name, ColorReference.contrast(original(it), light.surface), ColourContrast.ratio(it, original(it), light), 0.01)
        }
    }

    @Test
    fun `the original colours are fine on every dark background`() {
        for (background in BackgroundChoice.entries.filter { it != BackgroundChoice.LIGHT }) {
            val p = palette(background)
            ColourKind.entries.forEach { assertFalse("${it.name} on $background", ColourContrast.isLow(it, original(it), p)) }
        }
    }

    @Test
    fun `the clearly pale original colours are hard to see on Light`() {
        val light = palette(BackgroundChoice.LIGHT)
        listOf(ColourKind.NEW, ColourKind.STAR, ColourKind.ERROR, ColourKind.WARNING, ColourKind.INFO, ColourKind.SUCCESS).forEach {
            assertTrue("${it.name} on Light", ColourContrast.isLow(it, original(it), light))
        }
    }

    @Test
    fun `the original Like is right at the edge on Light and follows the exact ratio`() {
        // #FF4D79 on #F6F7FB is about 2.98:1, just under 3:1, so the answer comes from the reference function, not a guess.
        val light = palette(BackgroundChoice.LIGHT)
        val ratio = ColorReference.contrast(original(ColourKind.LIKE), light.background)
        assertEquals(ratio < 3.0, ColourContrast.isLow(ColourKind.LIKE, original(ColourKind.LIKE), light))
    }

    @Test
    fun `the threshold is exact for a fill and for text`() {
        val dark = palette(BackgroundChoice.DARK)
        // The darkest grey that reaches the limit against the Dark page / surface, found with the independent function.
        fun darkestPassing(reference: Color, minimum: Double): Int =
            (0..255).first { ColorReference.contrast(Color(0xFF000000.toInt() or (it shl 16) or (it shl 8) or it), reference) >= minimum }
        fun grey(v: Int) = Color(0xFF000000.toInt() or (v shl 16) or (v shl 8) or v)

        val fillEdge = darkestPassing(dark.background, 3.0)
        assertFalse(ColourContrast.isLow(ColourKind.LIKE, grey(fillEdge), dark))
        assertTrue(ColourContrast.isLow(ColourKind.LIKE, grey(fillEdge - 1), dark))

        val textEdge = darkestPassing(dark.surface, 4.5)
        assertFalse(ColourContrast.isLow(ColourKind.ERROR, grey(textEdge), dark))
        assertTrue(ColourContrast.isLow(ColourKind.ERROR, grey(textEdge - 1), dark))
    }

    @Test
    fun `the NEW label is low below 4 5 to 1 on its fill`() {
        val amber = original(ColourKind.NEW)
        assertFalse(ColourContrast.isNewLabelLow(Color(0xFF2A1B00.toInt()), amber)) // the original label, 9:1
        assertFalse(ColourContrast.isNewLabelLow(Color(0xFF0B0D12.toInt()), amber))
        assertTrue(ColourContrast.isNewLabelLow(Color.White, amber)) // 1.8:1
    }

    @Test
    fun `nothing is low with the original colours on Dark`() {
        assertEquals(emptyList<ColourKind>(), ColourContrast.lowKinds(Appearance.DEFAULT))
    }

    @Test
    fun `the low colours are listed in page order`() {
        val choices = ColourChoices().with(ColourKind.STAR, rgb(0x2A3040)).with(ColourKind.ERROR, rgb(0x5A3A44)).with(ColourKind.LIKE, rgb(0x14181F))
        assertEquals(
            listOf(ColourKind.LIKE, ColourKind.STAR, ColourKind.ERROR),
            ColourContrast.lowKinds(Appearance(colours = choices)),
        )
    }

    @Test
    fun `NEW is listed when only its label is hard to read`() {
        val choices = ColourChoices().withNewLabel(NewLabelMode.LIGHT) // white label on the original amber
        assertEquals(listOf(ColourKind.NEW), ColourContrast.lowKinds(Appearance(colours = choices)))
    }

    @Test
    fun `on Light the pale original colours are listed, in page order, and Like follows its exact ratio`() {
        val light = palette(BackgroundChoice.LIGHT)
        val likeLow = ColorReference.contrast(original(ColourKind.LIKE), light.background) < 3.0
        val expected = ColourKind.entries.filter { it != ColourKind.LIKE || likeLow }
        assertEquals(expected, ColourContrast.lowKinds(Appearance(AccentChoice.VIOLET, BackgroundChoice.LIGHT)))
    }

    private fun reference(kind: ColourKind, p: ThemePalette) = if (kind.group == ColourGroup.HIGHLIGHTS) p.background else p.surface
    private fun minimum(kind: ColourKind) = if (kind.group == ColourGroup.HIGHLIGHTS) 3.0 else 4.5

    @Test
    fun `make it readable on Light makes a pale colour darker until it reaches its minimum`() {
        val p = palette(BackgroundChoice.LIGHT)
        val pale = colour(0xFFE14D)
        for (kind in ColourKind.entries) {
            val fixed = ColourContrast.makeReadable(kind, pale, p)
            assertTrue("${kind.name} must change", fixed != pale)
            assertTrue("${kind.name} reaches its minimum", ColorReference.contrast(fixed, reference(kind, p)) >= minimum(kind))
            assertTrue("${kind.name} got darker", ColorReference.lightness(fixed) < ColorReference.lightness(pale))
            assertTrue("${kind.name} keeps its hue", ColorReference.hueDistance(ColorReference.hue(pale), ColorReference.hue(fixed)) < 3.0)
        }
    }

    @Test
    fun `make it readable on dark backgrounds makes a dark grey lighter until it reaches its minimum`() {
        val dim = colour(0x2A3040)
        for (background in BackgroundChoice.entries.filter { it != BackgroundChoice.LIGHT }) {
            val p = palette(background)
            for (kind in ColourKind.entries) {
                val fixed = ColourContrast.makeReadable(kind, dim, p)
                assertTrue("${kind.name} on $background must change", fixed != dim)
                assertTrue("${kind.name} on $background reaches its minimum", ColorReference.contrast(fixed, reference(kind, p)) >= minimum(kind))
                assertTrue("${kind.name} on $background got lighter", ColorReference.lightness(fixed) > ColorReference.lightness(dim))
            }
        }
    }

    @Test
    fun `make it readable leaves a colour that is already fine alone`() {
        val dark = palette(BackgroundChoice.DARK)
        assertEquals(original(ColourKind.LIKE), ColourContrast.makeReadable(ColourKind.LIKE, original(ColourKind.LIKE), dark))
    }
}
