package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.testutil.ColorReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Owner rule: the default theme (Violet + Dark) must look exactly as the app did before themes existed. Every expected
 * value below is copied from `Theme.kt` as it was before the first themes commit (git: 7b2e1e3~1). None of the new
 * rules (contrast fitting, label choice, clash shift, variants, outline) may change anything for the default.
 */
class DefaultThemePinTest {
    @After
    fun backToDefault() {
        ThemeState.show(ThemePalette.of(Appearance.DEFAULT))
    }

    private fun hex(color: Color) = ColorReference.hex(color)
    private val palette get() = ThemePalette.of(Appearance.DEFAULT)

    @Test
    fun `page and card colours are the original ones`() {
        val p = palette
        assertEquals(
            listOf("FF0B0D12", "FF141822", "FF1E2330", "FF2A3040", "FF2F3647"),
            listOf(p.background, p.surface, p.surfaceVariant, p.surfaceHighest, p.outline).map(::hex),
        )
        assertEquals(listOf("FFF2F4F8", "FF9AA3B5"), listOf(p.onBackground, p.onMuted).map(::hex))
    }

    @Test
    fun `accent colours and the text on them are the original ones`() {
        val p = palette
        assertEquals("FF8B7BFF", hex(p.accent))
        assertEquals("FF5EC8FF", hex(p.accentSecondary))
        assertEquals("FF0B0D12", hex(p.onAccent))
        assertFalse(p.accentAdjusted)
        assertEquals(p.accent, p.chosenAccent)
    }

    @Test
    fun `the derived tiles keep their original values, not the rule values`() {
        val p = palette
        assertEquals("FF2B2660", hex(p.accentTile))
        assertEquals("FFCFC8FF", hex(p.onAccentTile))
        assertEquals("FF5B50B8", hex(p.accentMiddle))
        assertEquals("FF4B4290", hex(p.listCardOnBorder))
    }

    @Test
    fun `scrims are the original ones`() {
        val p = palette
        assertEquals(
            listOf("330B0D12", "660B0D12", "F20B0D12", "B30B0D12"),
            listOf(p.heroScrimTop, p.heroScrimMid, p.heroScrimBottom, p.detailScrimMid).map(::hex),
        )
    }

    @Test
    fun `Like, NEW, star and alert colours are the original ones with no outline and no light mode`() {
        val p = palette
        assertEquals("FFFF4D79", hex(p.like))
        assertEquals("FFFFFFFF", hex(p.onLike)) // the label on the Like fill was white
        assertEquals("FFFFB020", hex(p.newEpisode))
        assertEquals("FF2A1B00", hex(p.onNewEpisode))
        assertEquals("FFFFB020", hex(p.rating)) // the star was amber, not the lighter #FFC83D of the mockup
        assertEquals("FFFF9A9A", hex(p.danger))
        assertEquals("FFFFE3A8", hex(p.warning))
        assertEquals("FFCFE8FF", hex(p.info))
        assertEquals(listOf("FF2A1D22", "FF2C2313", "FF14283A"), listOf(p.dangerFill, p.warningFill, p.infoFill).map(::hex))
        assertEquals(Color.Transparent, p.newEpisodeOutline)
        assertFalse(p.isLight)
    }

    @Test
    fun `the status colours of the import, export and collection screens are the original ones`() {
        val p = palette
        assertEquals(
            listOf("FF4CD6A0", "FF143A2E", "FFFF6B6B", "FF3A2024", "FF5B2F3A", "FFFFD5D5"),
            listOf(p.success, p.successContainer, p.dangerStrong, p.dangerContainer, p.dangerNoteBorder, p.dangerNoteText).map(::hex),
        )
        assertEquals(
            listOf("FF3A2D12", "FFFFB020", "FF5B4513", "FF264A66", "FF1A1200", "FF1A1200"),
            listOf(p.warningContainer, p.warningIcon, p.warningNoteBorder, p.infoNoteBorder, p.onWarning, p.onDanger).map(::hex),
        )
    }

    @Test
    fun `AppColors shows the original value of every token that follows the theme`() {
        ThemeState.show(palette)
        val expected = mapOf(
            "Background" to (AppColors.Background to 0xFF0B0D12),
            "Surface" to (AppColors.Surface to 0xFF141822),
            "SurfaceVariant" to (AppColors.SurfaceVariant to 0xFF1E2330),
            "SurfaceHighest" to (AppColors.SurfaceHighest to 0xFF2A3040),
            "Outline" to (AppColors.Outline to 0xFF2F3647),
            "OnBackground" to (AppColors.OnBackground to 0xFFF2F4F8),
            "OnMuted" to (AppColors.OnMuted to 0xFF9AA3B5),
            "Accent" to (AppColors.Accent to 0xFF8B7BFF),
            "AccentSecondary" to (AppColors.AccentSecondary to 0xFF5EC8FF),
            "OnAccent" to (AppColors.OnAccent to 0xFF0B0D12),
            "Liked" to (AppColors.Liked to 0xFFFF4D79),
            "OnLiked" to (AppColors.OnLiked to 0xFFFFFFFF),
            "NewEpisode" to (AppColors.NewEpisode to 0xFFFFB020),
            "OnNewEpisode" to (AppColors.OnNewEpisode to 0xFF2A1B00),
            "Rating" to (AppColors.Rating to 0xFFFFB020),
            "DangerText" to (AppColors.DangerText to 0xFFFF9A9A),
            "Success" to (AppColors.Success to 0xFF4CD6A0),
            "SuccessContainer" to (AppColors.SuccessContainer to 0xFF143A2E),
            "Danger" to (AppColors.Danger to 0xFFFF6B6B),
            "DangerContainer" to (AppColors.DangerContainer to 0xFF3A2024),
            "DangerNoteBorder" to (AppColors.DangerNoteBorder to 0xFF5B2F3A),
            "DangerNoteText" to (AppColors.DangerNoteText to 0xFFFFD5D5),
            "WarningContainer" to (AppColors.WarningContainer to 0xFF3A2D12),
            "WarningNoteBorder" to (AppColors.WarningNoteBorder to 0xFF5B4513),
            "InfoNoteBorder" to (AppColors.InfoNoteBorder to 0xFF264A66),
            "OnWarning" to (AppColors.OnWarning to 0xFF1A1200),
            "OnDanger" to (AppColors.OnDanger to 0xFF1A1200),
            "WarningIcon" to (AppColors.WarningIcon to 0xFFFFB020),
            "WarningNoteText" to (AppColors.WarningNoteText to 0xFFFFE3A8),
            "InfoNoteText" to (AppColors.InfoNoteText to 0xFFCFE8FF),
            "AccentTile" to (AppColors.AccentTile to 0xFF2B2660),
            "OnAccentTile" to (AppColors.OnAccentTile to 0xFFCFC8FF),
            "AccentMiddle" to (AppColors.AccentMiddle to 0xFF5B50B8),
            "ListCardOnBorder" to (AppColors.ListCardOnBorder to 0xFF4B4290),
            "HeroScrimTop" to (AppColors.HeroScrimTop to 0x330B0D12),
            "HeroScrimMid" to (AppColors.HeroScrimMid to 0x660B0D12),
            "HeroScrimBottom" to (AppColors.HeroScrimBottom to 0xF20B0D12),
            "DetailScrimMid" to (AppColors.DetailScrimMid to 0xB30B0D12),
        )
        expected.forEach { (name, pair) ->
            assertEquals(name, "%08X".format(pair.second), hex(pair.first))
        }
    }

    @Test
    fun `before anything is shown the theme state already holds the original default, so a cold start has no flash`() {
        val initial = ThemeState.initialPalette
        assertEquals(ThemePalette.of(Appearance.DEFAULT), initial)
        assertEquals(
            listOf("FF0B0D12", "FF8B7BFF", "FF2B2660", "FFFF4D79", "FFF2F4F8"),
            listOf(initial.background, initial.accent, initial.accentTile, initial.like, initial.onBackground).map(::hex),
        )
    }
}
