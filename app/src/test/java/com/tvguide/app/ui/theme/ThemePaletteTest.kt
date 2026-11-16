package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * The colour values of the approved design (docs/designs/notification-time-and-themes, "Detail" token table), written
 * out as plain numbers so a typo in the palette is caught, not copied.
 */
class ThemePaletteTest {
    @After
    fun backToDefault() {
        ThemeState.show(ThemePalette.of(Appearance.DEFAULT))
    }

    private fun hex(color: Color) = "%08X".format(color.toArgb())

    private fun palette(accent: AccentChoice, background: BackgroundChoice = BackgroundChoice.DARK) =
        ThemePalette.of(Appearance(accent, background))

    @Test
    fun `there are six accents in the design order with their colours`() {
        assertEquals(
            listOf("Violet", "Blue", "Teal", "Green", "Magenta", "Silver"),
            AccentChoice.entries.map { it.label },
        )
        assertEquals(
            listOf("FF8B7BFF", "FF4F8DFF", "FF2CD3C0", "FF5BD67A", "FFE26BFF", "FFC9D0DE"),
            AccentChoice.entries.map { hex(palette(it).accent) },
        )
    }

    @Test
    fun `each accent has its primary and secondary colour`() {
        val expected = mapOf(
            AccentChoice.VIOLET to ("FF8B7BFF" to "FF5EC8FF"),
            AccentChoice.BLUE to ("FF4F8DFF" to "FF7FE3D0"),
            AccentChoice.TEAL to ("FF2CD3C0" to "FF8FB5FF"),
            AccentChoice.GREEN to ("FF5BD67A" to "FF7FD0FF"),
            AccentChoice.MAGENTA to ("FFE26BFF" to "FF8FD0FF"),
            AccentChoice.SILVER to ("FFC9D0DE" to "FF7FC8FF"),
        )
        expected.forEach { (accent, colours) ->
            val p = palette(accent)
            assertEquals("$accent primary", colours.first, hex(p.accent))
            assertEquals("$accent secondary", colours.second, hex(p.accentSecondary))
        }
    }

    @Test
    fun `the Dark background is the blue-grey default`() {
        val p = palette(AccentChoice.VIOLET, BackgroundChoice.DARK)
        assertEquals(
            listOf("FF0B0D12", "FF141822", "FF1E2330", "FF2A3040", "FF2F3647"),
            listOf(p.background, p.surface, p.surfaceVariant, p.surfaceHighest, p.outline).map(::hex),
        )
    }

    @Test
    fun `the AMOLED background is pure black with slightly lifted surfaces`() {
        val p = palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED)
        assertEquals(
            listOf("FF000000", "FF0A0B0F", "FF14161C", "FF22252E", "FF22252C"),
            listOf(p.background, p.surface, p.surfaceVariant, p.surfaceHighest, p.outline).map(::hex),
        )
    }

    @Test
    fun `the background does not change the accent and the accent does not change the background`() {
        assertEquals(palette(AccentChoice.TEAL, BackgroundChoice.DARK).accent, palette(AccentChoice.TEAL, BackgroundChoice.AMOLED).accent)
        assertEquals(palette(AccentChoice.TEAL, BackgroundChoice.AMOLED).surface, palette(AccentChoice.GREEN, BackgroundChoice.AMOLED).surface)
    }

    @Test
    fun `text on an accent is always the dark colour and passes 4 5 to 1 on every accent and background`() {
        for (accent in AccentChoice.entries) for (background in BackgroundChoice.entries) {
            val p = palette(accent, background)
            assertEquals("$accent onAccent", "FF0B0D12", hex(p.onAccent))
            val ratio = wcagContrast(p.accent, p.onAccent)
            assertTrue("$accent on $background has contrast $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun `the default appearance gives the colours the app had before themes`() {
        val p = ThemePalette.of(Appearance.DEFAULT)
        assertEquals("FF8B7BFF", hex(p.accent))
        assertEquals("FF5EC8FF", hex(p.accentSecondary))
        assertEquals("FF0B0D12", hex(p.background))
        assertEquals("FF141822", hex(p.surface))
        assertEquals("FF2F3647", hex(p.outline))
    }

    // ---- derived tokens ----

    @Test
    fun `the accent tile is the accent at 22 percent over the background`() {
        assertEquals("FF272546", hex(palette(AccentChoice.VIOLET, BackgroundChoice.DARK).accentTile))
        assertEquals("FF1F1B38", hex(palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED).accentTile))
    }

    @Test
    fun `the text on an accent tile is the accent at 60 percent mixed with white`() {
        assertEquals("FFB9B0FF", hex(palette(AccentChoice.VIOLET).onAccentTile))
    }

    @Test
    fun `the middle and border tones sit between the background and the accent`() {
        val p = palette(AccentChoice.VIOLET, BackgroundChoice.DARK)
        for ((name, tone) in listOf("accentMiddle" to p.accentMiddle, "listCardOnBorder" to p.listCardOnBorder)) {
            assertTrue("$name red between", tone.red in p.background.red..p.accent.red)
            assertTrue("$name blue between", tone.blue in p.background.blue..p.accent.blue)
        }
        assertTrue("middle is stronger than the border tone", p.accentMiddle.blue > p.listCardOnBorder.blue)
    }

    @Test
    fun `hero and detail scrims fade to the active background`() {
        val dark = palette(AccentChoice.VIOLET, BackgroundChoice.DARK)
        val amoled = palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED)
        assertEquals(
            listOf("330B0D12", "660B0D12", "F20B0D12", "B30B0D12"),
            listOf(dark.heroScrimTop, dark.heroScrimMid, dark.heroScrimBottom, dark.detailScrimMid).map(::hex),
        )
        assertEquals(
            listOf("33000000", "66000000", "F2000000", "B3000000"),
            listOf(amoled.heroScrimTop, amoled.heroScrimMid, amoled.heroScrimBottom, amoled.detailScrimMid).map(::hex),
        )
    }

    // ---- ColorMath ----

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

    /** WCAG 2 contrast, written independently of the app code. */
    private fun wcagContrast(a: Color, b: Color): Double {
        fun channel(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
