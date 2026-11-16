package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * `AppColors` is what all screens read, so it must follow the palette that is shown. Since appearance-v2 the Like,
 * NEW, star and alert colours adapt to the background too (they no longer "never change"); the default theme is pinned in
 * DefaultThemePinTest.
 */
class AppColorsThemeTest {
    @After
    fun backToDefault() {
        ThemeState.show(ThemePalette.of(Appearance.DEFAULT))
    }

    private fun show(accent: AccentChoice, background: BackgroundChoice) =
        ThemeState.show(ThemePalette.of(Appearance(accent, background)))

    private fun assertColour(expected: Long, actual: Color) = assertEquals(Color(expected.toInt()).toArgb(), actual.toArgb())

    @Test
    fun `showing a palette changes the accent and background tokens that screens read`() {
        show(AccentChoice.BLUE, BackgroundChoice.AMOLED)

        assertColour(0xFF4F8DFF, AppColors.Accent)
        assertColour(0xFF7FE3D0, AppColors.AccentSecondary)
        assertColour(0xFF000000, AppColors.Background)
        assertColour(0xFF0A0B0F, AppColors.Surface)
        assertColour(0xFF14161C, AppColors.SurfaceVariant)
        assertColour(0xFF22252E, AppColors.SurfaceHighest)
        assertColour(0xFF22252C, AppColors.Outline)
        assertColour(0xFFA0A7B8, AppColors.OnMuted)
    }

    @Test
    fun `the derived tiles and scrims follow too`() {
        show(AccentChoice.VIOLET, BackgroundChoice.AMOLED)

        assertColour(0xFF1F1B38, AppColors.AccentTile)
        assertColour(0xF2000000, AppColors.HeroScrimBottom)
    }

    @Test
    fun `on Light the page text, Like, NEW, star and alert colours switch to their light variants`() {
        show(AccentChoice.VIOLET, BackgroundChoice.LIGHT)

        assertColour(0xFFF6F7FB, AppColors.Background)
        assertColour(0xFF12151C, AppColors.OnBackground)
        assertColour(0xFF4A5163, AppColors.OnMuted)
        assertColour(0xFFD81B60, AppColors.Liked)
        assertColour(0xFFFFFFFF, AppColors.OnLiked)
        assertColour(0xFFF5A000, AppColors.NewEpisode)
        assertColour(0xFF0B0D12, AppColors.OnNewEpisode)
        assertColour(0xFF985B00, AppColors.Rating)
        assertColour(0xFFB3261E, AppColors.DangerText)
    }

    @Test
    fun `Like and NEW adapt to a clashing accent instead of staying fixed`() {
        ThemeState.show(ThemePalette.of(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, customColor = 0xFFFF4D79.toInt())))
        assertNotEquals(Color(0xFFFF4D79).toArgb(), AppColors.Liked.toArgb())
        assertColour(0xFFFF6B4D, AppColors.Liked)
    }

    @Test
    fun `text on an accent is dark on the presets of the dark backgrounds and white on Light`() {
        for (accent in AccentChoice.entries.filter { it != AccentChoice.CUSTOM }) {
            show(accent, BackgroundChoice.DARK)
            assertColour(0xFF0B0D12, AppColors.OnAccent)
            show(accent, BackgroundChoice.LIGHT)
            assertColour(0xFFFFFFFF, AppColors.OnAccent)
        }
    }

    @Test
    fun `the label colour follows the kind of fill, not the fill colour`() {
        show(AccentChoice.VIOLET, BackgroundChoice.LIGHT)
        assertColour(0xFFFFFFFF, AppColors.onFill(FillKind.LIKE))
        assertEquals(AppColors.OnAccent.toArgb(), AppColors.onFill(FillKind.ACCENT).toArgb())
        assertColour(0xFFFFFFFF, AppColors.onFill(FillKind.OTHER))
    }

    @Test
    fun `a Like fill that equals the accent still gets the Like label`() {
        // Even if a colour were ever the same, the kind decides: pink accent on dark, Like turned coral gets a dark label.
        ThemeState.show(ThemePalette.of(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, customColor = 0xFFFF4D79.toInt())))
        assertColour(0xFF0B0D12, AppColors.onFill(FillKind.LIKE))
        assertColour(0xFF0B0D12, AppColors.onFill(FillKind.ACCENT))
    }
}
