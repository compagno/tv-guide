package com.tvguide.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.ColourGroup
import com.tvguide.app.domain.appearance.ColourKind

/**
 * The non-blocking low-contrast hint of the Colours page. Nothing here ever changes a colour by itself; [makeReadable]
 * only runs when the owner taps "Make it readable".
 */
object ColourContrast {
    /** Like, NEW and the star must reach this against the page background. */
    const val FILL_MINIMUM = 3.0

    /** Alert colours (text) and the NEW label must reach this. */
    const val TEXT_MINIMUM = 4.5

    /** The ratio [kind] has to reach: 3:1 for Like, NEW, star; 4.5:1 for the four alert colours. */
    fun minimumFor(kind: ColourKind): Double = if (kind.group == ColourGroup.HIGHLIGHTS) FILL_MINIMUM else TEXT_MINIMUM

    /** Contrast of [colour] against what it sits on: the page background (Like, NEW, star) or the surface (alerts). */
    fun ratio(kind: ColourKind, colour: Color, palette: ThemePalette): Double =
        ColorMath.contrast(colour, if (kind.group == ColourGroup.HIGHLIGHTS) palette.background else palette.surface)

    /** True when [colour] is below [minimumFor] on this palette's background. */
    fun isLow(kind: ColourKind, colour: Color, palette: ThemePalette): Boolean = ratio(kind, colour, palette) < minimumFor(kind)

    /** True when the NEW [label] is below 4.5:1 on its [fill]. */
    fun isNewLabelLow(label: Color, fill: Color): Boolean = ColorMath.contrast(label, fill) < TEXT_MINIMUM

    /**
     * The colours that are hard to see with the current [appearance] (in list order): a colour below its minimum, or NEW
     * when its label is below 4.5:1. Used for the "!" on the row and the line under the preview.
     */
    fun lowKinds(appearance: Appearance): List<ColourKind> {
        val palette = ThemePalette.of(appearance)
        return ColourKind.entries.filter { kind ->
            val low = isLow(kind, Color(appearance.colours.colour(kind)), palette)
            low || (kind == ColourKind.NEW && isNewLabelLow(palette.onNewEpisode, palette.newEpisode))
        }
    }

    /** The same hue and saturation with the lightness moved (lighter on dark backgrounds, darker on Light) until [isLow] is false. */
    fun makeReadable(kind: ColourKind, colour: Color, palette: ThemePalette): Color {
        val reference = if (kind.group == ColourGroup.HIGHLIGHTS) palette.background else palette.surface
        return ColorMath.fitLightness(colour, reference, minimumFor(kind), lighter = !palette.isLight)
    }
}
