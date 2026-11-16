package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.testutil.ColorReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colour values and the contrast rule of docs/designs/appearance-v3. Only the ACCENT is still fitted for reading; Like,
 * NEW, star and the alert colours are exactly what the owner chose, and the original app values on every background by
 * default. Expected hex values are written out as plain numbers (from the designer's reference script); contrast checks use
 * an independent WCAG function. The default (Violet + Dark) is pinned separately in DefaultThemePinTest.
 */
class ThemePaletteTest {
    @After
    fun backToDefault() {
        ThemeState.show(ThemePalette.of(Appearance.DEFAULT))
    }

    private fun hex(color: Color) = ColorReference.hex(color)

    private fun palette(accent: AccentChoice, background: BackgroundChoice = BackgroundChoice.DARK) =
        ThemePalette.of(Appearance(accent, background))

    private fun custom(rgb: Long, background: BackgroundChoice) =
        ThemePalette.of(Appearance(AccentChoice.CUSTOM, background, customColor = (0xFF000000 or rgb).toInt()))

    private fun withColours(choices: ColourChoices, background: BackgroundChoice = BackgroundChoice.DARK) =
        ThemePalette.of(Appearance(AccentChoice.VIOLET, background, colours = choices))

    private fun argb(rgb: Long) = (0xFF000000 or rgb).toInt()

    /** Hard accents of the design's worst-case table plus greys, black and white. */
    private val worstCustomColours = listOf(0xFFE600L, 0xFF4D79L, 0x14143AL, 0xF4F4F4L, 0x0000FFL, 0x808080L, 0x000000L, 0xFFFFFFL, 0xFF5500L, 0xFF9900L)

    /** Every accent the owner can end up with, on every background. */
    private val everyCombination: List<Pair<String, ThemePalette>> = BackgroundChoice.entries.flatMap { background ->
        AccentChoice.entries.filter { it != AccentChoice.CUSTOM }.map { "$it on $background" to palette(it, background) } +
            worstCustomColours.map { "custom ${"%06X".format(it)} on $background" to custom(it, background) }
    }

    // ---- accents and backgrounds ----

    @Test
    fun `there are six presets and Custom, and six backgrounds, in the design order`() {
        assertEquals(listOf("Violet", "Blue", "Teal", "Green", "Magenta", "Silver", "Custom"), AccentChoice.entries.map { it.label })
        assertEquals(listOf("Dark", "AMOLED black", "Midnight", "Forest", "Plum", "Light"), BackgroundChoice.entries.map { it.label })
    }

    @Test
    fun `presets that already read well keep their colours on Dark and AMOLED`() {
        val expected = mapOf(
            AccentChoice.VIOLET to ("FF8B7BFF" to "FF5EC8FF"),
            AccentChoice.BLUE to ("FF4F8DFF" to "FF7FE3D0"),
            AccentChoice.TEAL to ("FF2CD3C0" to "FF8FB5FF"),
            AccentChoice.GREEN to ("FF5BD67A" to "FF7FD0FF"),
            AccentChoice.MAGENTA to ("FFE26BFF" to "FF8FD0FF"),
            AccentChoice.SILVER to ("FFC9D0DE" to "FF7FC8FF"),
        )
        for (background in listOf(BackgroundChoice.DARK, BackgroundChoice.AMOLED)) expected.forEach { (accent, colours) ->
            val p = palette(accent, background)
            assertEquals("$accent on $background", colours.first, hex(p.accent))
            assertEquals("$accent secondary on $background", colours.second, hex(p.accentSecondary))
            assertFalse(p.accentAdjusted)
        }
    }

    @Test
    fun `the page and card colours of each background`() {
        val expected = mapOf(
            BackgroundChoice.DARK to listOf("FF0B0D12", "FF141822", "FF1E2330", "FF2A3040", "FF2F3647"),
            BackgroundChoice.AMOLED to listOf("FF000000", "FF0A0B0F", "FF14161C", "FF22252E", "FF22252C"),
            BackgroundChoice.MIDNIGHT to listOf("FF0A1024", "FF161C2F", "FF23283A", "FF343949", "FF3B4050"),
            BackgroundChoice.FOREST to listOf("FF0A1510", "FF16211C", "FF232C28", "FF343D39", "FF3B4440"),
            BackgroundChoice.PLUM to listOf("FF150C1A", "FF211825", "FF2C2431", "FF3D3541", "FF443D48"),
            BackgroundChoice.LIGHT to listOf("FFF6F7FB", "FFFFFFFF", "FFEBEEF5", "FFDADFEA", "FFC3C9D8"),
        )
        expected.forEach { (background, colours) ->
            val p = palette(AccentChoice.VIOLET, background)
            assertEquals(background.name, colours, listOf(p.background, p.surface, p.surfaceVariant, p.surfaceHighest, p.outline).map(::hex))
        }
    }

    @Test
    fun `text and muted text colours per background`() {
        fun texts(background: BackgroundChoice) = palette(AccentChoice.VIOLET, background).let { listOf(hex(it.onBackground), hex(it.onMuted)) }
        assertEquals(listOf("FFF2F4F8", "FF9AA3B5"), texts(BackgroundChoice.DARK))
        assertEquals(listOf("FFF2F4F8", "FFA0A7B8"), texts(BackgroundChoice.AMOLED))
        assertEquals(listOf("FFF2F4F8", "FF9AA3B5"), texts(BackgroundChoice.MIDNIGHT))
        assertEquals(listOf("FF12151C", "FF4A5163"), texts(BackgroundChoice.LIGHT))
    }

    @Test
    fun `only the Light background is light`() {
        BackgroundChoice.entries.forEach { assertEquals(it.name, it == BackgroundChoice.LIGHT, palette(AccentChoice.BLUE, it).isLight) }
    }

    // ---- the accent rule (kept): fitted for reading ----

    @Test
    fun `violet is adjusted a little on Midnight and Forest`() {
        listOf(BackgroundChoice.MIDNIGHT, BackgroundChoice.FOREST).forEach {
            val p = palette(AccentChoice.VIOLET, it)
            assertEquals("FF8F80FF", hex(p.accent))
            assertTrue(p.accentAdjusted)
            assertEquals("FF8B7BFF", hex(p.chosenAccent))
        }
    }

    @Test
    fun `presets on Light are darkened with their reference values and get white text`() {
        val expected = mapOf(
            AccentChoice.VIOLET to ("FF5E48FF" to "FF0070AA"),
            AccentChoice.BLUE to ("FF025BFF" to "FF1A7765"),
            AccentChoice.TEAL to ("FF19766C" to "FF055AFF"),
            AccentChoice.GREEN to ("FF1E7A35" to "FF0071B2"),
            AccentChoice.MAGENTA to ("FFB400E0" to "FF006EBD"),
            AccentChoice.SILVER to ("FF596C91" to "FF006EC1"),
        )
        expected.forEach { (accent, colours) ->
            val p = palette(accent, BackgroundChoice.LIGHT)
            assertEquals("$accent", colours.first, hex(p.accent))
            assertEquals("$accent secondary", colours.second, hex(p.accentSecondary))
            assertEquals("FFFFFFFF", hex(p.onAccent))
            assertTrue(p.accentAdjusted)
        }
    }

    @Test
    fun `a yellow accent on Light becomes dark olive and says it was adjusted`() {
        val p = custom(0xFFE600, BackgroundChoice.LIGHT)
        assertEquals("FF756A00", hex(p.accent))
        assertEquals("FFFFE600", hex(p.chosenAccent))
        assertTrue(p.accentAdjusted)
    }

    @Test
    fun `a custom colour that already reads well is used exactly as chosen`() {
        val p = custom(0x14143A, BackgroundChoice.LIGHT)
        assertEquals("FF14143A", hex(p.accent))
        assertFalse(p.accentAdjusted)
    }

    @Test
    fun `the custom secondary accent is the hue plus 160 degrees at 80 percent saturation, fitted`() {
        assertEquals("FFED8E5E", hex(custom(0x3A7BFF, BackgroundChoice.DARK).accentSecondary))
        assertEquals("FFB24914", hex(custom(0x3A7BFF, BackgroundChoice.LIGHT).accentSecondary))
        assertEquals("FF4985FF", hex(custom(0x3A7BFF, BackgroundChoice.DARK).accent))
        assertEquals("FF0C5CFF", hex(custom(0x3A7BFF, BackgroundChoice.LIGHT).accent))
    }

    @Test
    fun `accent text and icons reach 4 5 to 1 on the card colour and 3 to 1 on every other surface`() {
        for ((name, p) in everyCombination) {
            assertTrue("accent on card, $name", ColorReference.contrast(p.accent, p.surfaceVariant) >= 4.5)
            listOf(p.background, p.surface, p.surfaceHighest).forEach {
                assertTrue("accent on ${hex(it)}, $name", ColorReference.contrast(p.accent, it) >= 3.0)
            }
            assertTrue("secondary accent, $name", ColorReference.contrast(p.accentSecondary, p.surfaceVariant) >= 4.5)
        }
    }

    @Test
    fun `text on an accent fill is dark or white and reaches 4 5 to 1`() {
        for ((name, p) in everyCombination) {
            assertTrue("$name onAccent is ${hex(p.onAccent)}", hex(p.onAccent) in listOf("FF0B0D12", "FFFFFFFF"))
            assertTrue("onAccent on accent, $name", ColorReference.contrast(p.onAccent, p.accent) >= 4.5)
        }
    }

    @Test
    fun `an adjusted accent keeps the hue and the saturation of the chosen colour`() {
        for ((name, p) in everyCombination) {
            if (ColorReference.saturation(p.chosenAccent) < 0.25 || !p.accentAdjusted) continue
            assertTrue("hue, $name", ColorReference.hueDistance(ColorReference.hue(p.chosenAccent), ColorReference.hue(p.accent)) < 3.0)
            assertTrue("saturation, $name", kotlin.math.abs(ColorReference.saturation(p.chosenAccent) - ColorReference.saturation(p.accent)) < 0.08)
        }
    }

    @Test
    fun `accentAdjusted is true exactly when the shown accent differs from the chosen one`() {
        for ((name, p) in everyCombination) assertEquals(name, p.accent != p.chosenAccent, p.accentAdjusted)
    }

    @Test
    fun `body and muted text are readable on every background`() {
        for ((name, p) in everyCombination) {
            assertTrue("text on page, $name", ColorReference.contrast(p.onBackground, p.background) >= 4.5)
            assertTrue("text on card, $name", ColorReference.contrast(p.onBackground, p.surfaceVariant) >= 4.5)
            assertTrue("muted on page, $name", ColorReference.contrast(p.onMuted, p.background) >= 4.5)
            assertTrue("muted on card, $name", ColorReference.contrast(p.onMuted, p.surfaceVariant) >= 4.5)
        }
    }

    // ---- nothing else adapts any more: the original colours on every background and with every accent ----

    @Test
    fun `Like, NEW, star and the alert colours are the original ones on every background and with every accent`() {
        for ((name, p) in everyCombination) {
            assertEquals("like, $name", "FFFF4D79", hex(p.like))
            assertEquals("onLike, $name", "FFFFFFFF", hex(p.onLike))
            assertEquals("NEW, $name", "FFFFB020", hex(p.newEpisode))
            assertEquals("onNew, $name", "FF2A1B00", hex(p.onNewEpisode))
            assertEquals("star, $name", "FFFFB020", hex(p.rating))
            assertEquals("error, $name", "FFFF9A9A", hex(p.danger))
            assertEquals("warning, $name", "FFFFE3A8", hex(p.warning))
            assertEquals("info, $name", "FFCFE8FF", hex(p.info))
            assertEquals("success, $name", "FF4CD6A0", hex(p.success))
        }
    }

    @Test
    fun `the original alert fills, containers and borders are the same on every background`() {
        for ((name, p) in everyCombination) {
            assertEquals(
                name,
                listOf("FF2A1D22", "FF2C2313", "FF14283A", "FF143A2E", "FF3A2024", "FF3A2D12", "FF5B2F3A", "FF5B4513", "FF264A66"),
                listOf(p.dangerFill, p.warningFill, p.infoFill, p.successContainer, p.dangerContainer, p.warningContainer,
                    p.dangerNoteBorder, p.warningNoteBorder, p.infoNoteBorder).map(::hex),
            )
        }
    }

    @Test
    fun `a yellow accent does not turn NEW orange and a pink accent does not turn Like coral any more`() {
        assertEquals("FFFFB020", hex(custom(0xFFE600, BackgroundChoice.DARK).newEpisode))
        assertEquals("FFFF4D79", hex(custom(0xFF4D79, BackgroundChoice.DARK).like))
    }

    @Test
    fun `the Like label stays white and the NEW label stays dark brown, also on Light`() {
        val light = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertEquals("FFFFFFFF", hex(light.onLike))
        assertEquals("FF2A1B00", hex(light.onNewEpisode))
    }

    // ---- chosen colours are used exactly ----

    @Test
    fun `chosen colours are used exactly, even when they are hard to see`() {
        val choices = ColourChoices()
            .with(ColourKind.LIKE, argb(0x2A3040))
            .with(ColourKind.NEW, argb(0xE8E8F0))
            .with(ColourKind.STAR, argb(0xDDE0E8))
            .with(ColourKind.ERROR, argb(0x5A3A44))
            .with(ColourKind.WARNING, argb(0x6B5A20))
            .with(ColourKind.INFO, argb(0x2A5A70))
            .with(ColourKind.SUCCESS, argb(0x2F6A55))
        for (background in BackgroundChoice.entries) {
            val p = withColours(choices, background)
            assertEquals(
                background.name,
                listOf("FF2A3040", "FFE8E8F0", "FFDDE0E8", "FF5A3A44", "FF6B5A20", "FF2A5A70", "FF2F6A55"),
                listOf(p.like, p.newEpisode, p.rating, p.danger, p.warning, p.info, p.success).map(::hex),
            )
        }
    }

    @Test
    fun `changing one colour changes nothing else`() {
        val base = palette(AccentChoice.VIOLET)
        val changed = withColours(ColourChoices().with(ColourKind.LIKE, argb(0x00FF00)))
        assertEquals("FF00FF00", hex(changed.like))
        assertEquals(base.copy(like = changed.like, onLike = changed.onLike), changed)
    }

    @Test
    fun `the Like label is white while Like is the original, then dark or white by contrast`() {
        assertEquals("FFFFFFFF", hex(withColours(ColourChoices()).onLike))
        assertEquals("FF0B0D12", hex(withColours(ColourChoices().with(ColourKind.LIKE, argb(0xFFE14D))).onLike))
        assertEquals("FFFFFFFF", hex(withColours(ColourChoices().with(ColourKind.LIKE, argb(0x2A3040))).onLike))
    }

    @Test
    fun `the NEW label in Auto is the original dark brown while NEW is the original, then dark or white by contrast`() {
        assertEquals("FF2A1B00", hex(withColours(ColourChoices()).onNewEpisode))
        assertEquals("FF0B0D12", hex(withColours(ColourChoices().with(ColourKind.NEW, argb(0xE8E8F0))).onNewEpisode))
        assertEquals("FFFFFFFF", hex(withColours(ColourChoices().with(ColourKind.NEW, argb(0x2A3040))).onNewEpisode))
    }

    @Test
    fun `the NEW label can be forced dark or light`() {
        assertEquals("FF0B0D12", hex(withColours(ColourChoices().withNewLabel(NewLabelMode.DARK)).onNewEpisode))
        assertEquals("FFFFFFFF", hex(withColours(ColourChoices().withNewLabel(NewLabelMode.LIGHT)).onNewEpisode))
        val darkFill = ColourChoices().with(ColourKind.NEW, argb(0x2A3040))
        assertEquals("FF0B0D12", hex(withColours(darkFill.withNewLabel(NewLabelMode.DARK)).onNewEpisode))
        assertEquals("FFFFFFFF", hex(withColours(darkFill.withNewLabel(NewLabelMode.LIGHT)).onNewEpisode))
    }

    // ---- alert tints: the chosen colour at 16 percent over the surface ----

    @Test
    fun `a chosen alert colour tints its fill and container at 16 percent over the surface`() {
        val dark = withColours(ColourChoices().with(ColourKind.ERROR, argb(0xFF0000)), BackgroundChoice.DARK)
        assertEquals("FF3A141D", hex(dark.dangerFill))
        assertEquals("FF3A141D", hex(dark.dangerContainer))
        val light = withColours(ColourChoices().with(ColourKind.ERROR, argb(0xFF0000)), BackgroundChoice.LIGHT)
        assertEquals("FFFFD6D6", hex(light.dangerFill))
        assertEquals("FFFFD6D6", hex(light.dangerContainer))
    }

    @Test
    fun `a chosen alert colour is also the text, icon and strong fill, with a label by contrast`() {
        val p = withColours(ColourChoices().with(ColourKind.ERROR, argb(0xFF0000)))
        assertEquals("FFFF0000", hex(p.danger))
        assertEquals("FFFF0000", hex(p.dangerNoteText))
        assertEquals("FFFF0000", hex(p.dangerStrong))
        assertEquals("FF0B0D12", hex(p.onDanger)) // dark text has 4.9:1 on pure red, white only 4.0:1
    }

    @Test
    fun `Warning, Info and Success tint their own fills and leave the other alerts original`() {
        val p = withColours(
            ColourChoices().with(ColourKind.WARNING, argb(0xFF0000)).with(ColourKind.INFO, argb(0x00FF00)).with(ColourKind.SUCCESS, argb(0x0000FF)),
            BackgroundChoice.DARK,
        )
        assertEquals("FF3A141D", hex(p.warningFill))
        assertEquals("FF3A141D", hex(p.warningContainer))
        assertEquals("FFFF0000", hex(p.warningIcon))
        assertEquals("FF113D1D", hex(p.infoFill))
        assertEquals("FF00FF00", hex(p.info))
        assertEquals("FF0000FF", hex(p.success))
        assertEquals("FF111445", hex(p.successContainer))
        // untouched alert: Error keeps every original value
        assertEquals(listOf("FFFF9A9A", "FF2A1D22", "FF3A2024"), listOf(p.danger, p.dangerFill, p.dangerContainer).map(::hex))
    }

    @Test
    fun `the label on the Replace button follows the NEW fill because that button uses the NEW fill (original while NEW is original)`() {
        assertEquals("FF1A1200", hex(withColours(ColourChoices()).onWarning))
        assertEquals("FFFFFFFF", hex(withColours(ColourChoices().with(ColourKind.NEW, argb(0x2A3040))).onWarning))
    }

    // ---- derived tokens, scrims, blend ----

    @Test
    fun `the accent tile is the accent at 22 percent over the background, away from the default`() {
        assertEquals("FF1F1B38", hex(palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED).accentTile))
    }

    @Test
    fun `the text on an accent tile is the accent at 60 percent mixed with the page text colour`() {
        assertEquals("FFB4ABFC", hex(palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED).onAccentTile))
    }

    @Test
    fun `hero and detail scrims fade to the active dark background`() {
        val amoled = palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED)
        assertEquals(
            listOf("33000000", "66000000", "F2000000", "B3000000"),
            listOf(amoled.heroScrimTop, amoled.heroScrimMid, amoled.heroScrimBottom, amoled.detailScrimMid).map(::hex),
        )
    }

    @Test
    fun `on Light the hero and detail scrims stay dark so posters and hero text keep their look`() {
        val light = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertEquals(
            listOf("330B0D12", "660B0D12", "F20B0D12", "B30B0D12"),
            listOf(light.heroScrimTop, light.heroScrimMid, light.heroScrimBottom, light.detailScrimMid).map(::hex),
        )
    }

    @Test
    fun `blending half way gives the middle colour and switches the flags at the half`() {
        val dark = palette(AccentChoice.VIOLET, BackgroundChoice.DARK)
        val light = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertEquals(dark.background, ThemePalette.blend(dark, light, 0f).background)
        assertEquals(light.background, ThemePalette.blend(dark, light, 1f).background)
        assertFalse(ThemePalette.blend(dark, light, 0.4f).isLight)
        assertTrue(ThemePalette.blend(dark, light, 0.6f).isLight)
    }
}
