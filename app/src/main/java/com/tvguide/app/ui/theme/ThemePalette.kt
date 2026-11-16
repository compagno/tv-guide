package com.tvguide.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.BackgroundChoice
import kotlin.math.pow
import com.tvguide.app.domain.appearance.Appearance

/** The colours that change with the owner's theme choice (docs/designs/design-system.md, "Themes"). */
data class ThemePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceHighest: Color,
    val outline: Color,
    val accent: Color,
    val accentSecondary: Color,
    /** Text on an accent fill. Always the dark Dark-background colour, so it passes 4.5:1 on every accent. */
    val onAccent: Color,
    val accentTile: Color,
    val onAccentTile: Color,
    val accentMiddle: Color,
    val listCardOnBorder: Color,
    /** Hero and detail backdrops fade to the page colour through these translucent steps (pure black on AMOLED). */
    val heroScrimTop: Color,
    val heroScrimMid: Color,
    val heroScrimBottom: Color,
    val detailScrimMid: Color,
) {
    companion object {
        /** Every colour of [from] moved the fraction [t] (0..1) of the way to [to]; used for the 220 ms cross-fade. */
        fun blend(from: ThemePalette, to: ThemePalette, t: Float) = ThemePalette(
            background = lerp(from.background, to.background, t),
            surface = lerp(from.surface, to.surface, t),
            surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, t),
            surfaceHighest = lerp(from.surfaceHighest, to.surfaceHighest, t),
            outline = lerp(from.outline, to.outline, t),
            accent = lerp(from.accent, to.accent, t),
            accentSecondary = lerp(from.accentSecondary, to.accentSecondary, t),
            onAccent = lerp(from.onAccent, to.onAccent, t),
            accentTile = lerp(from.accentTile, to.accentTile, t),
            onAccentTile = lerp(from.onAccentTile, to.onAccentTile, t),
            accentMiddle = lerp(from.accentMiddle, to.accentMiddle, t),
            listCardOnBorder = lerp(from.listCardOnBorder, to.listCardOnBorder, t),
            heroScrimTop = lerp(from.heroScrimTop, to.heroScrimTop, t),
            heroScrimMid = lerp(from.heroScrimMid, to.heroScrimMid, t),
            heroScrimBottom = lerp(from.heroScrimBottom, to.heroScrimBottom, t),
            detailScrimMid = lerp(from.detailScrimMid, to.detailScrimMid, t),
        )

        /** The palette for [appearance]. */
        fun of(appearance: Appearance): ThemePalette {
            val surfaces = surfacesOf(appearance.background)
            val (accent, secondary) = accentsOf(appearance.accent)
            val onAccent = DARK_BACKGROUND
            val bg = surfaces.background
            return ThemePalette(
                background = bg,
                surface = surfaces.surface,
                surfaceVariant = surfaces.surfaceVariant,
                surfaceHighest = surfaces.surfaceHighest,
                outline = surfaces.outline,
                accent = accent,
                accentSecondary = secondary,
                onAccent = onAccent,
                accentTile = ColorMath.over(accent, ACCENT_TILE_ALPHA, bg),
                onAccentTile = ColorMath.over(accent, ON_ACCENT_TILE_ALPHA, Color.White),
                accentMiddle = ColorMath.over(accent, ACCENT_MIDDLE_ALPHA, bg),
                listCardOnBorder = ColorMath.over(accent, LIST_BORDER_ALPHA, bg),
                heroScrimTop = bg.copy(alpha = SCRIM_TOP_ALPHA),
                heroScrimMid = bg.copy(alpha = SCRIM_MID_ALPHA),
                heroScrimBottom = bg.copy(alpha = SCRIM_BOTTOM_ALPHA),
                detailScrimMid = bg.copy(alpha = DETAIL_SCRIM_MID_ALPHA),
            )
        }

        /** The page and card colours of one background style. */
        private data class Surfaces(
            val background: Color,
            val surface: Color,
            val surfaceVariant: Color,
            val surfaceHighest: Color,
            val outline: Color,
        )

        private fun surfacesOf(background: BackgroundChoice) = when (background) {
            BackgroundChoice.DARK -> Surfaces(DARK_BACKGROUND, Color(0xFF141822), Color(0xFF1E2330), Color(0xFF2A3040), Color(0xFF2F3647))
            // Pure black page; the surfaces are lifted a little so cards stay visible.
            BackgroundChoice.AMOLED -> Surfaces(Color(0xFF000000), Color(0xFF0A0B0F), Color(0xFF14161C), Color(0xFF22252E), Color(0xFF22252C))
        }

        /** Primary accent and the secondary accent chosen to go with it (kickers, reasons). */
        private fun accentsOf(accent: AccentChoice): Pair<Color, Color> = when (accent) {
            AccentChoice.VIOLET -> Color(0xFF8B7BFF) to Color(0xFF5EC8FF)
            AccentChoice.BLUE -> Color(0xFF4F8DFF) to Color(0xFF7FE3D0)
            AccentChoice.TEAL -> Color(0xFF2CD3C0) to Color(0xFF8FB5FF)
            AccentChoice.GREEN -> Color(0xFF5BD67A) to Color(0xFF7FD0FF)
            AccentChoice.MAGENTA -> Color(0xFFE26BFF) to Color(0xFF8FD0FF)
            AccentChoice.SILVER -> Color(0xFFC9D0DE) to Color(0xFF7FC8FF)
        }

        /** Also the text colour on every accent, whatever the background. */
        private val DARK_BACKGROUND = Color(0xFF0B0D12)
        private const val ACCENT_TILE_ALPHA = 0.22f
        private const val ON_ACCENT_TILE_ALPHA = 0.60f
        private const val ACCENT_MIDDLE_ALPHA = 0.65f
        private const val LIST_BORDER_ALPHA = 0.45f
        private const val SCRIM_TOP_ALPHA = 0x33 / 255f
        private const val SCRIM_MID_ALPHA = 0x66 / 255f
        private const val SCRIM_BOTTOM_ALPHA = 0xF2 / 255f
        private const val DETAIL_SCRIM_MID_ALPHA = 0xB3 / 255f
    }
}

/** Small colour calculations used to derive tiles from the accent. */
object ColorMath {
    /** [top] painted with opacity [alpha] (0..1) over [bottom], rounded per channel; the result is opaque. */
    fun over(top: Color, alpha: Float, bottom: Color): Color {
        fun mix(t: Float, b: Float) = (t * alpha + b * (1 - alpha)).coerceIn(0f, 1f)
        // Round on the 0-255 scale so the result matches the hex value a designer would calculate.
        fun rounded(v: Float) = Math.round(v * CHANNEL_MAX) / CHANNEL_MAX
        return Color(rounded(mix(top.red, bottom.red)), rounded(mix(top.green, bottom.green)), rounded(mix(top.blue, bottom.blue)))
    }

    /** WCAG contrast ratio between two opaque colours (1 = identical, 21 = black on white). */
    fun contrast(a: Color, b: Color): Double {
        val (lighter, darker) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (lighter + CONTRAST_OFFSET) / (darker + CONTRAST_OFFSET)
    }

    private fun luminance(color: Color): Double =
        LUMA_RED * linear(color.red) + LUMA_GREEN * linear(color.green) + LUMA_BLUE * linear(color.blue)

    private fun linear(channel: Float): Double =
        if (channel <= LINEAR_CUTOFF) channel / LINEAR_DIVISOR else ((channel + GAMMA_OFFSET) / GAMMA_DIVISOR).pow(GAMMA)

    private const val CHANNEL_MAX = 255f
    private const val CONTRAST_OFFSET = 0.05
    private const val LUMA_RED = 0.2126
    private const val LUMA_GREEN = 0.7152
    private const val LUMA_BLUE = 0.0722
    private const val LINEAR_CUTOFF = 0.03928f
    private const val LINEAR_DIVISOR = 12.92
    private const val GAMMA_OFFSET = 0.055
    private const val GAMMA_DIVISOR = 1.055
    private const val GAMMA = 2.4
}

/** The palette that is on screen right now (it moves during the 220 ms cross-fade). `AppColors` reads it. */
object ThemeState {
    private var shown by mutableStateOf(ThemePalette.of(Appearance.DEFAULT))

    /** The palette on screen right now. Reading it inside a composable or a draw block follows later changes. */
    val palette: ThemePalette get() = shown

    /** Shows [palette] at once. */
    fun show(palette: ThemePalette) {
        shown = palette
    }
}
