package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `AppColors` is what all screens read, so it must follow the palette that is shown, while the colours with a fixed
 * meaning (Like pink, amber NEW, the rating star) never change.
 */
class AppColorsThemeTest {
    @After
    fun backToDefault() {
        ThemeState.show(ThemePalette.of(Appearance.DEFAULT))
    }

    private fun show(accent: AccentChoice, background: BackgroundChoice) =
        ThemeState.show(ThemePalette.of(Appearance(accent, background)))

    @Test
    fun `without a choice the app colours are the original violet on dark`() {
        assertEquals(Color(0xFF8B7BFF).toArgb(), AppColors.Accent.toArgb())
        assertEquals(Color(0xFF5EC8FF).toArgb(), AppColors.AccentSecondary.toArgb())
        assertEquals(Color(0xFF0B0D12).toArgb(), AppColors.Background.toArgb())
        assertEquals(Color(0xFF141822).toArgb(), AppColors.Surface.toArgb())
    }

    @Test
    fun `showing a palette changes the accent and background tokens that screens read`() {
        show(AccentChoice.BLUE, BackgroundChoice.AMOLED)

        assertEquals(Color(0xFF4F8DFF).toArgb(), AppColors.Accent.toArgb())
        assertEquals(Color(0xFF7FE3D0).toArgb(), AppColors.AccentSecondary.toArgb())
        assertEquals(Color(0xFF000000).toArgb(), AppColors.Background.toArgb())
        assertEquals(Color(0xFF0A0B0F).toArgb(), AppColors.Surface.toArgb())
        assertEquals(Color(0xFF14161C).toArgb(), AppColors.SurfaceVariant.toArgb())
        assertEquals(Color(0xFF22252E).toArgb(), AppColors.SurfaceHighest.toArgb())
        assertEquals(Color(0xFF22252C).toArgb(), AppColors.Outline.toArgb())
    }

    @Test
    fun `the derived tiles and scrims follow too`() {
        show(AccentChoice.VIOLET, BackgroundChoice.AMOLED)

        assertEquals(Color(0xFF1F1B38).toArgb(), AppColors.AccentTile.toArgb())
        assertEquals(Color(0xF2000000).toArgb(), AppColors.HeroScrimBottom.toArgb())
    }

    @Test
    fun `Like pink, amber NEW and the rating star never change`() {
        for (accent in AccentChoice.entries) for (background in BackgroundChoice.entries) {
            show(accent, background)
            assertEquals("Liked", Color(0xFFFF4D79).toArgb(), AppColors.Liked.toArgb())
            assertEquals("NewEpisode", Color(0xFFFFB020).toArgb(), AppColors.NewEpisode.toArgb())
            assertEquals("Rating", Color(0xFFFFB020).toArgb(), AppColors.Rating.toArgb())
            assertEquals("OnNewEpisode", Color(0xFF2A1B00).toArgb(), AppColors.OnNewEpisode.toArgb())
        }
    }

    @Test
    fun `text on an accent stays the dark colour on every accent`() {
        for (accent in AccentChoice.entries) {
            show(accent, BackgroundChoice.DARK)
            assertEquals(Color(0xFF0B0D12).toArgb(), AppColors.OnAccent.toArgb())
        }
    }
}
