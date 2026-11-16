package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.testutil.ColorReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The colour calculations behind the theme (docs/designs/appearance-v2, "colour maths"). Expected hex values come from the
 * designer's reference script run on the same inputs; the contrast checks use an independent WCAG function.
 */
class ColorMathTest {
    private fun hex(color: Color) = ColorReference.hex(color)
    private fun colour(argb: Long) = Color(argb.toInt())

    // ---- over and contrast ----

    @Test
    fun `over mixes per channel and rounds`() {
        assertEquals("FF333333", hex(ColorMath.over(Color.White, 0.2f, Color.Black)))
    }

    @Test
    fun `over with no opacity gives the bottom colour and with full opacity the top colour`() {
        val top = Color(0xFF8B7BFF)
        val bottom = Color(0xFF0B0D12)
        assertEquals(bottom.toArgb(), ColorMath.over(top, 0f, bottom).toArgb())
        assertEquals(top.toArgb(), ColorMath.over(top, 1f, bottom).toArgb())
    }

    @Test
    fun `contrast of black on white is 21 and of a colour with itself is 1`() {
        assertEquals(21.0, ColorMath.contrast(Color.Black, Color.White), 0.01)
        assertEquals(1.0, ColorMath.contrast(Color(0xFF8B7BFF), Color(0xFF8B7BFF)), 0.001)
    }

    @Test
    fun `contrast agrees with the independent WCAG function and does not depend on the order`() {
        val a = colour(0xFF8B7BFF)
        val b = colour(0xFF1E2330)
        assertEquals(ColorReference.contrast(a, b), ColorMath.contrast(a, b), 0.001)
        assertEquals(ColorMath.contrast(a, b), ColorMath.contrast(b, a), 0.0001)
    }

    // ---- HSL and HSV ----

    @Test
    fun `hsl of a known blue`() {
        val hsl = ColorMath.toHsl(colour(0xFF3A7BFF))
        assertEquals(220.2, hsl.hue, 0.5)
        assertEquals(1.0, hsl.saturation, 0.01)
        assertEquals(0.614, hsl.lightness, 0.01)
    }

    @Test
    fun `hsv of a known blue`() {
        val hsv = ColorMath.toHsv(colour(0xFF3A7BFF))
        assertEquals(220.2f, hsv.hue, 0.5f)
        assertEquals(0.773f, hsv.saturation, 0.01f)
        assertEquals(1.0f, hsv.value, 0.001f)
    }

    @Test
    fun `hsv corner colours`() {
        assertEquals("FFFF0000", hex(ColorMath.fromHsv(0f, 1f, 1f)))
        assertEquals("FF00FF00", hex(ColorMath.fromHsv(120f, 1f, 1f)))
        assertEquals("FF0000FF", hex(ColorMath.fromHsv(240f, 1f, 1f)))
        assertEquals("FFFFFF00", hex(ColorMath.fromHsv(60f, 1f, 1f)))
        assertEquals("FFFFFFFF", hex(ColorMath.fromHsv(0f, 0f, 1f)))
        assertEquals("FF000000", hex(ColorMath.fromHsv(0f, 0f, 0f)))
        assertEquals("FF999999", hex(ColorMath.fromHsv(0f, 0f, 0.6f)))
    }

    @Test
    fun `hue 360 is the same as hue 0`() {
        assertEquals(hex(ColorMath.fromHsv(0f, 1f, 1f)), hex(ColorMath.fromHsv(360f, 1f, 1f)))
    }

    @Test
    fun `hsv round trip keeps every channel within one step`() {
        listOf(0xFF3A7BFFL, 0xFFFFE600L, 0xFF14143AL, 0xFFF4F4F4L, 0xFF0000FFL, 0xFF808080L, 0xFFE26BFFL).forEach { argb ->
            val original = colour(argb)
            val hsv = ColorMath.toHsv(original)
            val back = ColorMath.fromHsv(hsv.hue, hsv.saturation, hsv.value)
            listOf(16, 8, 0).forEach { shift ->
                val diff = abs(((original.toArgb() shr shift) and 0xFF) - ((back.toArgb() shr shift) and 0xFF))
                assertTrue("${hex(original)} -> ${hex(back)}", diff <= 1)
            }
        }
    }

    // ---- fitLightness ----

    @Test
    fun `a colour that already reads well is returned unchanged`() {
        val violet = colour(0xFF8B7BFF)
        assertEquals(violet.toArgb(), ColorMath.fitLightness(violet, colour(0xFF1E2330), 4.5, lighter = true).toArgb())
    }

    @Test
    fun `fit moves lightness up on dark backgrounds, with the reference values`() {
        assertEquals("FF8F80FF", hex(ColorMath.fitLightness(colour(0xFF8B7BFF), colour(0xFF23283A), 4.5, lighter = true)))
        assertEquals("FF8383D4", hex(ColorMath.fitLightness(colour(0xFF14143A), colour(0xFF1E2330), 4.5, lighter = true)))
        assertEquals("FF7A7AFF", hex(ColorMath.fitLightness(colour(0xFF0000FF), colour(0xFF1E2330), 4.5, lighter = true)))
    }

    @Test
    fun `fit moves lightness down on light backgrounds, with the reference values`() {
        assertEquals("FF756A00", hex(ColorMath.fitLightness(colour(0xFFFFE600), colour(0xFFEBEEF5), 4.5, lighter = false)))
        assertEquals("FF6A6A6A", hex(ColorMath.fitLightness(colour(0xFFF4F4F4), colour(0xFFEBEEF5), 4.5, lighter = false)))
    }

    @Test
    fun `fit reaches the wanted contrast and keeps hue and saturation`() {
        val reference = colour(0xFFEBEEF5)
        listOf(0xFFFFE600L, 0xFFE26BFFL, 0xFF5BD67AL, 0xFF2CD3C0L).forEach { argb ->
            val original = colour(argb)
            val fitted = ColorMath.fitLightness(original, reference, 4.5, lighter = false)
            assertTrue("contrast of ${hex(fitted)}", ColorReference.contrast(fitted, reference) >= 4.5)
            assertTrue("hue of ${hex(fitted)}", ColorReference.hueDistance(ColorReference.hue(original), ColorReference.hue(fitted)) < 3.0)
            assertTrue("saturation of ${hex(fitted)}", abs(ColorReference.saturation(original) - ColorReference.saturation(fitted)) < 0.06)
            assertTrue("it only got darker", ColorReference.lightness(fitted) < ColorReference.lightness(original))
        }
    }

    @Test
    fun `fit stops when the wanted contrast cannot be reached`() {
        // Nothing has 25:1 against white; the answer is the darkest possible colour, not an endless loop.
        val fitted = ColorMath.fitLightness(colour(0xFF808080), Color.White, 25.0, lighter = false)
        assertEquals("FF000000", hex(fitted))
    }

    // ---- bestTextOn ----

    @Test
    fun `text on a colour is dark or white by contrast`() {
        assertEquals("FFFFFFFF", hex(ColorMath.bestTextOn(Color.Black)))
        assertEquals("FF0B0D12", hex(ColorMath.bestTextOn(Color.White)))
        assertEquals("FF0B0D12", hex(ColorMath.bestTextOn(colour(0xFFFFE600))))
        assertEquals("FFFFFFFF", hex(ColorMath.bestTextOn(colour(0xFF0000FF))))
    }

    @Test
    fun `the chosen text colour reaches at least 4 4 to 1 on any colour`() {
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val fill = Color(0xFF000000.toInt() or (r shl 16) or (g shl 8) or b)
            // The dark text colour is #0B0D12, not pure black, so for the very worst mid-tone the best of the two is 4.41:1
            // (the theme tests check the accents people can actually end up with against the full 4.5:1).
            assertTrue(hex(fill), ColorReference.contrast(ColorMath.bestTextOn(fill), fill) >= 4.4)
        }
    }

    // ---- shiftAwayFrom (the 25 degree clash rule) ----

    @Test
    fun `amber next to a yellow accent turns orange`() {
        val shifted = ColorMath.shiftAwayFrom(colour(0xFFFFB020), colour(0xFFFFE600))
        assertTrue(shifted.moved)
        assertEquals("FFFF8C20", hex(shifted.color))
    }

    @Test
    fun `pink next to a pink accent turns coral`() {
        val shifted = ColorMath.shiftAwayFrom(colour(0xFFFF4D79), colour(0xFFFF4D79))
        assertTrue(shifted.moved)
        assertEquals("FFFF6B4D", hex(shifted.color))
    }

    @Test
    fun `a shifted colour ends exactly 25 degrees away on the same side and keeps saturation and lightness`() {
        val red = colour(0xFFFF0000) // hue 0
        val accent = colour(0xFFFF5500) // hue 20
        val shifted = ColorMath.shiftAwayFrom(red, accent)
        assertTrue(shifted.moved)
        assertEquals("FFFF0015", hex(shifted.color)) // hue 355: 25 degrees below the accent
        assertEquals(25.0, ColorReference.hueDistance(ColorReference.hue(shifted.color), ColorReference.hue(accent)), 1.0)
        assertEquals(1.0, ColorReference.saturation(shifted.color), 0.01)
        assertEquals(0.5, ColorReference.lightness(shifted.color), 0.01)
    }

    @Test
    fun `colours that are far enough apart are left alone`() {
        val pink = colour(0xFFFF4D79)
        assertEquals(pink.toArgb(), ColorMath.shiftAwayFrom(pink, colour(0xFF4F8DFF)).color.toArgb())
        assertTrue(!ColorMath.shiftAwayFrom(pink, colour(0xFF4F8DFF)).moved)
        val red = colour(0xFFFF0000)
        assertTrue("30 degrees apart is far enough", !ColorMath.shiftAwayFrom(red, colour(0xFFFF8000)).moved)
    }

    @Test
    fun `a grey accent never causes a shift`() {
        val silver = colour(0xFFC9D0DE) // saturation about 0.24, below the 0.25 limit
        val sameHue = colour(0xFF4D79FF)
        assertTrue(!ColorMath.shiftAwayFrom(sameHue, silver).moved)
        assertTrue(!ColorMath.shiftAwayFrom(colour(0xFFFFB020), colour(0xFF808080)).moved)
    }

    @Test
    fun `the shift also works across the 0 and 360 degree seam`() {
        val accent = colour(0xFFFF0010) // hue about 356
        val pink = colour(0xFFFF4D79) // hue about 345
        val shifted = ColorMath.shiftAwayFrom(pink, accent)
        assertTrue(shifted.moved)
        assertTrue(ColorReference.hueDistance(ColorReference.hue(shifted.color), ColorReference.hue(accent)) >= 24.0)
    }
}
