package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.testutil.ColorReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colour values and the contrast contract of docs/designs/appearance-v2. Expected hex values are the results of the
 * designer's reference script (also written out as plain numbers here); the contrast checks use an independent WCAG
 * function and run over the worst-case accents on every background. The default (Violet + Dark) is pinned
 * separately in DefaultThemePinTest.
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

    /** Hard accents of the design's worst-case table plus greys, black and white. */
    private val worstCustomColours = listOf(
        0xFFE600L, 0xFF4D79L, 0x14143AL, 0xF4F4F4L, 0x0000FFL, 0x808080L, 0x000000L, 0xFFFFFFL,
        0xFF5500L, 0xFF9900L, // hue 20 and 35: Like (pink) and NEW (amber) are both close to the accent
    )

    /** Every accent the owner can end up with, on every background. */
    private val everyCombination: List<Pair<String, ThemePalette>> = BackgroundChoice.entries.flatMap { background ->
        AccentChoice.entries.filter { it != AccentChoice.CUSTOM }.map { "$it on $background" to palette(it, background) } +
            worstCustomColours.map { "custom ${"%06X".format(it)} on $background" to custom(it, background) }
    }

    // ---- accents and backgrounds ----

    @Test
    fun `there are six presets and Custom, in the design order`() {
        assertEquals(
            listOf("Violet", "Blue", "Teal", "Green", "Magenta", "Silver", "Custom"),
            AccentChoice.entries.map { it.label },
        )
        assertEquals(
            listOf("Dark", "AMOLED black", "Midnight", "Forest", "Plum", "Light"),
            BackgroundChoice.entries.map { it.label },
        )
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
        assertEquals(listOf("FFF2F4F8", "FF9AA3B5"), palette(AccentChoice.VIOLET, BackgroundChoice.DARK).let { listOf(hex(it.onBackground), hex(it.onMuted)) })
        assertEquals(listOf("FFF2F4F8", "FFA0A7B8"), palette(AccentChoice.VIOLET, BackgroundChoice.AMOLED).let { listOf(hex(it.onBackground), hex(it.onMuted)) })
        assertEquals(listOf("FFF2F4F8", "FF9AA3B5"), palette(AccentChoice.VIOLET, BackgroundChoice.MIDNIGHT).let { listOf(hex(it.onBackground), hex(it.onMuted)) })
        assertEquals(listOf("FF12151C", "FF4A5163"), palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT).let { listOf(hex(it.onBackground), hex(it.onMuted)) })
    }

    @Test
    fun `only the Light background is light`() {
        BackgroundChoice.entries.forEach { assertEquals(it.name, it == BackgroundChoice.LIGHT, palette(AccentChoice.BLUE, it).isLight) }
    }

    @Test
    fun `the background does not change the chosen accent and the accent does not change the background`() {
        assertEquals(palette(AccentChoice.TEAL, BackgroundChoice.DARK).accent, palette(AccentChoice.TEAL, BackgroundChoice.AMOLED).accent)
        assertEquals(palette(AccentChoice.TEAL, BackgroundChoice.AMOLED).surface, palette(AccentChoice.GREEN, BackgroundChoice.AMOLED).surface)
    }

    // ---- the contrast rule, with reference values ----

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

    // ---- the clash rule on Like and NEW ----

    @Test
    fun `a yellow accent turns NEW orange and leaves Like alone`() {
        val p = custom(0xFFE600, BackgroundChoice.DARK)
        assertEquals("FFFF8C20", hex(p.newEpisode))
        assertEquals("FFFF4D79", hex(p.like))
    }

    @Test
    fun `a pink accent turns Like coral and leaves NEW alone`() {
        val p = custom(0xFF4D79, BackgroundChoice.DARK)
        assertEquals("FFFF6B4D", hex(p.like))
        assertEquals("FFFFB020", hex(p.newEpisode))
    }

    @Test
    fun `Like and NEW are always at least 24 degrees away from a coloured accent`() {
        for ((name, p) in everyCombination) {
            if (ColorReference.saturation(p.accent) < 0.25) continue
            listOf("like" to p.like, "NEW" to p.newEpisode).forEach { (what, colour) ->
                val distance = ColorReference.hueDistance(ColorReference.hue(colour), ColorReference.hue(p.accent))
                assertTrue("$what vs accent on $name: $distance degrees", distance >= 24.0)
            }
        }
    }

    @Test
    fun `when Like and NEW both clash with the accent they move apart and stay clear of it`() {
        for (background in BackgroundChoice.entries) for (rgb in listOf(0xFF5500L, 0xFF9900L)) {
            val p = custom(rgb, background)
            val between = ColorReference.hueDistance(ColorReference.hue(p.like), ColorReference.hue(p.newEpisode))
            assertTrue("Like and NEW must not look the same: $between degrees ($rgb on $background)", between >= 10.0)
            assertTrue("Like vs accent", ColorReference.hueDistance(ColorReference.hue(p.like), ColorReference.hue(p.accent)) >= 24.0)
            assertTrue("NEW vs accent", ColorReference.hueDistance(ColorReference.hue(p.newEpisode), ColorReference.hue(p.accent)) >= 24.0)
        }
    }

    // ---- label colours on the Like and NEW fills ----

    private val darkText = "FF0B0D12"
    private val white = "FFFFFFFF"

    private fun bestOf(fill: Color) =
        if (ColorReference.contrast(Color(0xFF0B0D12.toInt()), fill) >= ColorReference.contrast(Color.White, fill)) darkText else white

    @Test
    fun `the Like label is white unless white is below 3 to 1 on the Like colour, then dark or white by contrast`() {
        for ((name, p) in everyCombination.filter { !it.second.isLight }) {
            val whiteOk = ColorReference.contrast(Color.White, p.like) >= 3.0
            assertEquals("Like label, $name", if (whiteOk) white else bestOf(p.like), hex(p.onLike))
        }
    }

    @Test
    fun `the NEW label keeps its dark brown while it reaches 3 to 1, then dark or white by contrast`() {
        val brown = Color(0xFF2A1B00.toInt())
        for ((name, p) in everyCombination.filter { !it.second.isLight }) {
            val brownOk = ColorReference.contrast(brown, p.newEpisode) >= 3.0
            assertEquals("NEW label, $name", if (brownOk) "FF2A1B00" else bestOf(p.newEpisode), hex(p.onNewEpisode))
        }
    }

    @Test
    fun `the Like label turns dark on coral`() {
        val p = custom(0xFF4D79, BackgroundChoice.DARK) // pink accent: Like moves to coral, white on coral is about 2.8 to 1
        assertEquals("FFFF6B4D", hex(p.like))
        assertEquals(darkText, hex(p.onLike))
    }

    @Test
    fun `on Light the Like and NEW labels are dark or white by contrast`() {
        for ((name, p) in everyCombination.filter { it.second.isLight }) {
            assertEquals("Like label, $name", bestOf(p.like), hex(p.onLike))
            assertEquals("NEW label, $name", bestOf(p.newEpisode), hex(p.onNewEpisode))
        }
    }

    // ---- the variants for dark and light backgrounds ----

    @Test
    fun `on Light the status colours turn to their light variants`() {
        val p = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertEquals("FFD81B60", hex(p.like))
        assertEquals("FFFFFFFF", hex(p.onLike))
        assertEquals("FFF5A000", hex(p.newEpisode))
        assertEquals("FF0B0D12", hex(p.onNewEpisode))
        assertEquals("FF985B00", hex(p.rating))
        assertEquals("FFB3261E", hex(p.danger))
        assertEquals("FF8A5A00", hex(p.warning))
        assertEquals("FF0B6A99", hex(p.info))
    }

    @Test
    fun `the NEW badge gets a visible outline on Light and none on dark backgrounds`() {
        val light = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertEquals("the outline is opaque", 1f, light.newEpisodeOutline.alpha, 0.001f)
        assertTrue(ColorReference.contrast(light.newEpisodeOutline, light.background) >= 3.0)
        BackgroundChoice.entries.filter { it != BackgroundChoice.LIGHT }.forEach {
            assertEquals(it.name, Color.Transparent, palette(AccentChoice.VIOLET, it).newEpisodeOutline)
        }
    }

    // ---- the contrast contract, worst cases on every background ----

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
    fun `Like and NEW fills stand out from the background and their labels are readable`() {
        for ((name, p) in everyCombination) {
            val light = p.isLight
            assertTrue("Like fill, $name", ColorReference.contrast(p.like, p.background) >= 3.0)
            assertTrue("NEW fill, $name", ColorReference.contrast(p.newEpisode, p.background) >= if (light) 1.5 else 3.0)
            // Bold labels on a fill: 3:1 on dark backgrounds (the original white and dark brown labels are kept), 4.5:1 on Light.
            val labelMin = if (light) 4.5 else 3.0
            assertTrue("Like label, $name", ColorReference.contrast(p.onLike, p.like) >= labelMin)
            assertTrue("NEW label, $name", ColorReference.contrast(p.onNewEpisode, p.newEpisode) >= labelMin)
        }
    }

    @Test
    fun `star and alert colours reach 4 5 to 1 on the card colour, and alert text on its own fill`() {
        for ((name, p) in everyCombination) {
            listOf("star" to p.rating, "danger" to p.danger, "warning" to p.warning, "info" to p.info).forEach { (what, colour) ->
                assertTrue("$what, $name", ColorReference.contrast(colour, p.surfaceVariant) >= 4.5)
            }
            assertTrue("danger on its fill, $name", ColorReference.contrast(p.danger, p.dangerFill) >= 4.5)
            assertTrue("warning on its fill, $name", ColorReference.contrast(p.warning, p.warningFill) >= 4.5)
            assertTrue("info on its fill, $name", ColorReference.contrast(p.info, p.infoFill) >= 4.5)
        }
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

    // ---- status colours of the import, export and collection screens ----

    @Test
    fun `every status colour reads on the fill it is drawn on, on every background`() {
        for ((name, p) in everyCombination) {
            val pairs = listOf(
                "success on its container" to (p.success to p.successContainer),
                "strong danger icon on its container" to (p.dangerStrong to p.dangerContainer),
                "danger text on the danger container" to (p.danger to p.dangerContainer),
                "danger note text on its fill" to (p.dangerNoteText to p.dangerFill),
                "warning icon on its container" to (p.warningIcon to p.warningContainer),
                "label on the NEW (warning) fill" to (p.onWarning to p.newEpisode),
                "label on the strong danger fill" to (p.onDanger to p.dangerStrong),
            )
            pairs.forEach { (what, colours) ->
                val ratio = ColorReference.contrast(colours.first, colours.second)
                assertTrue("$what, $name: $ratio", ratio >= 4.5)
            }
        }
    }

    @Test
    fun `on Light the status borders are tints, not the dark originals`() {
        val light = palette(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        listOf(light.dangerNoteBorder, light.warningNoteBorder, light.infoNoteBorder).forEach {
            assertTrue("${hex(it)} must be light enough for a light page", ColorReference.lightness(it) > 0.6)
        }
        assertTrue(ColorReference.lightness(light.successContainer) > 0.8)
        assertTrue(ColorReference.lightness(light.dangerContainer) > 0.8)
    }

    @Test
    fun `Like and the accent never share a colour, so the label rule can tell them apart`() {
        for ((name, p) in everyCombination) {
            assertTrue("Like fill must differ from the accent, $name", p.like != p.accent)
        }
    }
}
