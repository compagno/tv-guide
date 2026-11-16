package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `AppColors` is what all screens read, so it must follow the palette that is shown. Like, NEW, star and the alerts are the
 * original colours unless the owner changed them (appearance-v3); the default theme is pinned in DefaultThemePinTest.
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
    fun `on Light only the page and text colours change, the original Like, NEW, star and alert colours stay`() {
        show(AccentChoice.VIOLET, BackgroundChoice.LIGHT)

        assertColour(0xFFF6F7FB, AppColors.Background)
        assertColour(0xFF12151C, AppColors.OnBackground)
        assertColour(0xFF4A5163, AppColors.OnMuted)
        assertColour(0xFFFF4D79, AppColors.Liked)
        assertColour(0xFFFFFFFF, AppColors.OnLiked)
        assertColour(0xFFFFB020, AppColors.NewEpisode)
        assertColour(0xFF2A1B00, AppColors.OnNewEpisode)
        assertColour(0xFFFFB020, AppColors.Rating)
        assertColour(0xFFFF9A9A, AppColors.DangerText)
    }

    @Test
    fun `a chosen Like colour is what screens read, exactly`() {
        ThemeState.show(ThemePalette.of(Appearance(colours = ColourChoices().with(ColourKind.LIKE, 0xFF00C853.toInt()))))
        assertColour(0xFF00C853, AppColors.Liked)
        assertColour(0xFF0B0D12, AppColors.OnLiked)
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
        // Pink accent and the original pink Like are the same colour: the kind of fill still decides the label.
        ThemeState.show(ThemePalette.of(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, customColor = 0xFFFF4D79.toInt())))
        assertColour(0xFFFFFFFF, AppColors.onFill(FillKind.LIKE)) // the original Like label is white
        assertColour(0xFF0B0D12, AppColors.onFill(FillKind.ACCENT)) // the accent label is dark by contrast
    }
}
