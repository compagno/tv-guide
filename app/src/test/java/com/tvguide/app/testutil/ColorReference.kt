package com.tvguide.app.testutil

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Colour maths written independently of the app code (WCAG 2 definitions), so a mistake in `ColorMath` cannot hide
 * behind the same mistake in the test.
 */
object ColorReference {
    private fun red(c: Color) = (c.toArgb() shr 16) and 0xFF
    private fun green(c: Color) = (c.toArgb() shr 8) and 0xFF
    private fun blue(c: Color) = c.toArgb() and 0xFF

    private fun linear(channel255: Int): Double {
        val v = channel255 / 255.0
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(c: Color) = 0.2126 * linear(red(c)) + 0.7152 * linear(green(c)) + 0.0722 * linear(blue(c))

    /** WCAG contrast ratio of two opaque colours. */
    fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** "FF3A7BFF"-style text of the opaque colour. */
    fun hex(c: Color) = "%08X".format(c.toArgb())

    /** Hue in degrees (0..360) of an opaque colour; 0 for greys. */
    fun hue(c: Color): Double {
        val r = red(c) / 255.0
        val g = green(c) / 255.0
        val b = blue(c) / 255.0
        val top = max(r, max(g, b))
        val bottom = min(r, min(g, b))
        val d = top - bottom
        if (d == 0.0) return 0.0
        val h = when (top) {
            r -> ((g - b) / d) % 6
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
        return (h * 60 + 360) % 360
    }

    /** HSL saturation (0..1). */
    fun saturation(c: Color): Double {
        val r = red(c) / 255.0
        val g = green(c) / 255.0
        val b = blue(c) / 255.0
        val top = max(r, max(g, b))
        val bottom = min(r, min(g, b))
        val d = top - bottom
        if (d == 0.0) return 0.0
        val l = (top + bottom) / 2
        return d / (1 - abs(2 * l - 1))
    }

    /** HSL lightness (0..1). */
    fun lightness(c: Color): Double {
        val r = red(c) / 255.0
        val g = green(c) / 255.0
        val b = blue(c) / 255.0
        return (max(r, max(g, b)) + min(r, min(g, b))) / 2
    }

    /** Smallest angle between two hues, 0..180. */
    fun hueDistance(a: Double, b: Double): Double {
        val d = abs(a - b) % 360
        return if (d > 180) 360 - d else d
    }
}
