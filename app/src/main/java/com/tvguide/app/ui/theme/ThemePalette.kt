package com.tvguide.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.NewLabelMode
import kotlin.math.pow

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
    /** True for the Light background: status bar icons turn dark, hard-coded white/black must not be used. */
    val isLight: Boolean,
    /** Text and muted text on the page and cards. */
    val onBackground: Color,
    val onMuted: Color,
    /** The accent exactly as the owner chose it (before it was adjusted for reading). */
    val chosenAccent: Color,
    /** True when [accent] differs from [chosenAccent] because the chosen colour was not readable on this background. */
    val accentAdjusted: Boolean,
    /**
     * Like heart fill and the label on it. Like, NEW, star and the alert colours are the owner's colours: the original app
     * values unless changed, used exactly as chosen. Nothing adapts to the background or the accent.
     */
    val like: Color,
    val onLike: Color,
    /** NEW badge fill and its label. */
    val newEpisode: Color,
    val onNewEpisode: Color,
    /** The rating star and the alert (error, warning, info) text and icon colours. */
    val rating: Color,
    val danger: Color,
    val warning: Color,
    val info: Color,
    /** Fills behind alert text (error, warning, info boxes). */
    val dangerFill: Color,
    val warningFill: Color,
    val infoFill: Color,
    /** Status tokens for the import / export and collection screens (see [StatusColours]). */
    val success: Color,
    val successContainer: Color,
    val dangerStrong: Color,
    val dangerContainer: Color,
    val dangerNoteBorder: Color,
    val dangerNoteText: Color,
    val warningContainer: Color,
    val warningIcon: Color,
    val warningNoteBorder: Color,
    val infoNoteBorder: Color,
    /** Labels on the NEW (warning) fill and on the strong danger fill. */
    val onWarning: Color,
    val onDanger: Color,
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
            isLight = if (t < HALF) from.isLight else to.isLight,
            onBackground = lerp(from.onBackground, to.onBackground, t),
            onMuted = lerp(from.onMuted, to.onMuted, t),
            chosenAccent = lerp(from.chosenAccent, to.chosenAccent, t),
            accentAdjusted = if (t < HALF) from.accentAdjusted else to.accentAdjusted,
            like = lerp(from.like, to.like, t),
            onLike = lerp(from.onLike, to.onLike, t),
            newEpisode = lerp(from.newEpisode, to.newEpisode, t),
            onNewEpisode = lerp(from.onNewEpisode, to.onNewEpisode, t),
            rating = lerp(from.rating, to.rating, t),
            danger = lerp(from.danger, to.danger, t),
            warning = lerp(from.warning, to.warning, t),
            info = lerp(from.info, to.info, t),
            dangerFill = lerp(from.dangerFill, to.dangerFill, t),
            warningFill = lerp(from.warningFill, to.warningFill, t),
            infoFill = lerp(from.infoFill, to.infoFill, t),
            success = lerp(from.success, to.success, t),
            successContainer = lerp(from.successContainer, to.successContainer, t),
            dangerStrong = lerp(from.dangerStrong, to.dangerStrong, t),
            dangerContainer = lerp(from.dangerContainer, to.dangerContainer, t),
            dangerNoteBorder = lerp(from.dangerNoteBorder, to.dangerNoteBorder, t),
            dangerNoteText = lerp(from.dangerNoteText, to.dangerNoteText, t),
            warningContainer = lerp(from.warningContainer, to.warningContainer, t),
            warningIcon = lerp(from.warningIcon, to.warningIcon, t),
            warningNoteBorder = lerp(from.warningNoteBorder, to.warningNoteBorder, t),
            infoNoteBorder = lerp(from.infoNoteBorder, to.infoNoteBorder, t),
            onWarning = lerp(from.onWarning, to.onWarning, t),
            onDanger = lerp(from.onDanger, to.onDanger, t),
        )

        private const val HALF = 0.5f

        /**
         * The palette for [appearance] (docs/designs/appearance-v3). Only the ACCENT is fitted for reading (4.5:1 as text,
         * label dark or white by contrast). Like, NEW, star and the alert colours are exactly what the owner chose, and the
         * original app values on every background by default: the default theme (Violet + Dark) never changes.
         */
        fun of(appearance: Appearance): ThemePalette {
            val v = surfacesOf(appearance.background)
            val light = appearance.background == BackgroundChoice.LIGHT
            val lighter = !light // on dark backgrounds the accent is made lighter to gain contrast, on Light darker
            val chosen = chosenAccentOf(appearance)
            val accent = ColorMath.fitLightness(chosen, v.surfaceVariant, TEXT_CONTRAST, lighter)
            val secondary = ColorMath.fitLightness(secondaryBaseOf(appearance, chosen), v.surfaceVariant, TEXT_CONTRAST, lighter)

            val colours = appearance.colours
            fun colour(kind: ColourKind) = Color(colours.colour(kind))
            val like = colour(ColourKind.LIKE)
            val newFill = colour(ColourKind.NEW)
            val status = statusColours(colours, v.surface, newFill)

            val scrim = if (light) DARK_BACKGROUND else v.background // posters and the hero keep a dark scrim on Light
            val onBackground = if (light) LIGHT_ON_BACKGROUND else DARK_ON_BACKGROUND
            val isDefault = appearance.accent == AccentChoice.VIOLET && appearance.background == BackgroundChoice.DARK
            return ThemePalette(
                background = v.background,
                surface = v.surface,
                surfaceVariant = v.surfaceVariant,
                surfaceHighest = v.surfaceHighest,
                outline = v.outline,
                accent = accent,
                accentSecondary = secondary,
                onAccent = ColorMath.bestTextOn(accent),
                // The default keeps the original hand-picked tile colours; the rule gives the others.
                accentTile = if (isDefault) Color(0xFF2B2660) else ColorMath.mix(accent, ACCENT_TILE_ALPHA, v.background),
                onAccentTile = if (isDefault) Color(0xFFCFC8FF) else ColorMath.mix(accent, ON_ACCENT_TILE_ALPHA, onBackground),
                accentMiddle = if (isDefault) Color(0xFF5B50B8) else ColorMath.mix(accent, ACCENT_MIDDLE_ALPHA, v.background),
                listCardOnBorder = if (isDefault) Color(0xFF4B4290) else ColorMath.mix(accent, LIST_BORDER_ALPHA, v.background),
                heroScrimTop = scrim.copy(alpha = SCRIM_TOP_ALPHA),
                heroScrimMid = scrim.copy(alpha = SCRIM_MID_ALPHA),
                heroScrimBottom = scrim.copy(alpha = SCRIM_BOTTOM_ALPHA),
                detailScrimMid = scrim.copy(alpha = DETAIL_SCRIM_MID_ALPHA),
                isLight = light,
                onBackground = onBackground,
                onMuted = when {
                    light -> LIGHT_ON_MUTED
                    appearance.background == BackgroundChoice.AMOLED -> AMOLED_ON_MUTED
                    else -> DARK_ON_MUTED
                },
                chosenAccent = chosen,
                accentAdjusted = accent != chosen,
                like = like,
                // Auto: the original white label while Like is the original pink, otherwise dark or white by contrast.
                onLike = if (like == Color(ColourKind.LIKE.original)) Color.White else ColorMath.bestTextOn(like),
                newEpisode = newFill,
                onNewEpisode = newLabel(colours.newLabel, newFill),
                rating = colour(ColourKind.STAR),
                danger = status.danger,
                warning = status.warning,
                info = status.info,
                dangerFill = status.dangerFill,
                warningFill = status.warningFill,
                infoFill = status.infoFill,
                success = status.success,
                successContainer = status.successContainer,
                dangerStrong = status.dangerStrong,
                dangerContainer = status.dangerContainer,
                dangerNoteBorder = status.dangerNoteBorder,
                dangerNoteText = status.dangerNoteText,
                warningContainer = status.warningContainer,
                warningIcon = status.warningIcon,
                warningNoteBorder = status.warningNoteBorder,
                infoNoteBorder = status.infoNoteBorder,
                onWarning = status.onWarning,
                onDanger = status.onDanger,
            )
        }

        /** The NEW label: forced dark or light, or Auto = the original label on the original amber, else dark or white by contrast. */
        private fun newLabel(mode: NewLabelMode, fill: Color): Color = when (mode) {
            NewLabelMode.DARK -> DARK_TEXT
            NewLabelMode.LIGHT -> Color.White
            NewLabelMode.AUTO -> if (fill == Color(ColourKind.NEW.original)) ORIGINAL_ON_NEW else ColorMath.bestTextOn(fill)
        }

        /** Every alert token: the original fixed value while the colour is the original, otherwise derived from the chosen colour. */
        private data class StatusColours(
            val danger: Color, val dangerFill: Color, val dangerContainer: Color, val dangerNoteBorder: Color,
            val dangerNoteText: Color, val dangerStrong: Color, val onDanger: Color,
            val warning: Color, val warningFill: Color, val warningContainer: Color, val warningNoteBorder: Color,
            val warningIcon: Color, val onWarning: Color,
            val info: Color, val infoFill: Color, val infoNoteBorder: Color,
            val success: Color, val successContainer: Color,
        )

        /**
         * A changed alert colour is the text and icon colour; its fill and container are that colour at 16% over the
         * [surface], its border at 40%. An unchanged one keeps the original fixed tokens (pixel identical to the original app).
         */
        private fun statusColours(colours: ColourChoices, surface: Color, newFill: Color): StatusColours {
            fun chosen(kind: ColourKind) = Color(colours.colour(kind))
            fun tint(kind: ColourKind, original: Long) = if (colours.isChanged(kind)) ColorMath.mix(chosen(kind), ALERT_TINT_ALPHA, surface) else Color(original)
            fun border(kind: ColourKind, original: Long) = if (colours.isChanged(kind)) ColorMath.mix(chosen(kind), ALERT_BORDER_ALPHA, surface) else Color(original)
            fun orChosen(kind: ColourKind, original: Long) = if (colours.isChanged(kind)) chosen(kind) else Color(original)
            val error = chosen(ColourKind.ERROR)
            return StatusColours(
                danger = error,
                dangerFill = tint(ColourKind.ERROR, 0xFF2A1D22),
                dangerContainer = tint(ColourKind.ERROR, 0xFF3A2024),
                dangerNoteBorder = border(ColourKind.ERROR, 0xFF5B2F3A),
                dangerNoteText = orChosen(ColourKind.ERROR, 0xFFFFD5D5),
                dangerStrong = orChosen(ColourKind.ERROR, 0xFFFF6B6B),
                onDanger = if (colours.isChanged(ColourKind.ERROR)) ColorMath.bestTextOn(error) else ORIGINAL_ON_WARNING,
                warning = chosen(ColourKind.WARNING),
                warningFill = tint(ColourKind.WARNING, 0xFF2C2313),
                warningContainer = tint(ColourKind.WARNING, 0xFF3A2D12),
                warningNoteBorder = border(ColourKind.WARNING, 0xFF5B4513),
                warningIcon = orChosen(ColourKind.WARNING, 0xFFFFB020),
                // The Replace button uses the NEW fill, so its label follows the NEW fill.
                onWarning = if (newFill == Color(ColourKind.NEW.original)) ORIGINAL_ON_WARNING else ColorMath.bestTextOn(newFill),
                info = chosen(ColourKind.INFO),
                infoFill = tint(ColourKind.INFO, 0xFF14283A),
                infoNoteBorder = border(ColourKind.INFO, 0xFF264A66),
                success = chosen(ColourKind.SUCCESS),
                successContainer = tint(ColourKind.SUCCESS, 0xFF143A2E),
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

        private fun surfacesOf(background: BackgroundChoice): Surfaces = when (background) {
            BackgroundChoice.DARK -> Surfaces(DARK_BACKGROUND, Color(0xFF141822), Color(0xFF1E2330), Color(0xFF2A3040), Color(0xFF2F3647))
            // Pure black page; the surfaces are lifted a little so cards stay visible.
            BackgroundChoice.AMOLED -> Surfaces(Color(0xFF000000), Color(0xFF0A0B0F), Color(0xFF14161C), Color(0xFF22252E), Color(0xFF22252C))
            BackgroundChoice.MIDNIGHT -> tinted(Color(0xFF0A1024))
            BackgroundChoice.FOREST -> tinted(Color(0xFF0A1510))
            BackgroundChoice.PLUM -> tinted(Color(0xFF150C1A))
            BackgroundChoice.LIGHT -> Surfaces(Color(0xFFF6F7FB), Color(0xFFFFFFFF), Color(0xFFEBEEF5), Color(0xFFDADFEA), Color(0xFFC3C9D8))
        }

        /** A dark tint: the cards are the page colour with 5%, 10% and 17% white, the outline 20% (design-system.md). */
        private fun tinted(page: Color) = Surfaces(
            page,
            ColorMath.mix(Color.White, 0.05, page),
            ColorMath.mix(Color.White, 0.10, page),
            ColorMath.mix(Color.White, 0.17, page),
            ColorMath.mix(Color.White, 0.20, page),
        )

        /** The accent as the owner chose it: a preset's colour or the custom colour. */
        private fun chosenAccentOf(appearance: Appearance): Color = when (appearance.accent) {
            AccentChoice.VIOLET -> Color(0xFF8B7BFF)
            AccentChoice.BLUE -> Color(0xFF4F8DFF)
            AccentChoice.TEAL -> Color(0xFF2CD3C0)
            AccentChoice.GREEN -> Color(0xFF5BD67A)
            AccentChoice.MAGENTA -> Color(0xFFE26BFF)
            AccentChoice.SILVER -> Color(0xFFC9D0DE)
            AccentChoice.CUSTOM -> Color(appearance.customColor or OPAQUE)
        }

        /** The secondary accent (kickers, reasons): a preset has its own; Custom uses hue + 160 degrees at 80% saturation, 65% lightness. */
        private fun secondaryBaseOf(appearance: Appearance, chosen: Color): Color = when (appearance.accent) {
            AccentChoice.VIOLET -> Color(0xFF5EC8FF)
            AccentChoice.BLUE -> Color(0xFF7FE3D0)
            AccentChoice.TEAL -> Color(0xFF8FB5FF)
            AccentChoice.GREEN -> Color(0xFF7FD0FF)
            AccentChoice.MAGENTA -> Color(0xFF8FD0FF)
            AccentChoice.SILVER -> Color(0xFF7FC8FF)
            AccentChoice.CUSTOM -> ColorMath.fromHsl(ColorMath.toHsl(chosen).hue + CUSTOM_SECONDARY_HUE_OFFSET, CUSTOM_SECONDARY_SATURATION, CUSTOM_SECONDARY_LIGHTNESS)
        }

        private val DARK_BACKGROUND = Color(0xFF0B0D12)
        private val DARK_ON_BACKGROUND = Color(0xFFF2F4F8)
        private val DARK_ON_MUTED = Color(0xFF9AA3B5)
        private val AMOLED_ON_MUTED = Color(0xFFA0A7B8)
        private val LIGHT_ON_BACKGROUND = Color(0xFF12151C)
        private val LIGHT_ON_MUTED = Color(0xFF4A5163)
        private val ORIGINAL_ON_NEW = Color(0xFF2A1B00)
        private val ORIGINAL_ON_WARNING = Color(0xFF1A1200)
        private val DARK_TEXT = Color(0xFF0B0D12)
        private const val ALERT_TINT_ALPHA = 0.16
        private const val ALERT_BORDER_ALPHA = 0.40
        private const val OPAQUE = 0xFF000000.toInt()

        /** The accent used as text or icon must reach this contrast (WCAG 4.5:1) against the card colour. */
        private const val TEXT_CONTRAST = 4.5
        private const val CUSTOM_SECONDARY_HUE_OFFSET = 160.0
        private const val CUSTOM_SECONDARY_SATURATION = 0.8
        private const val CUSTOM_SECONDARY_LIGHTNESS = 0.65
        private const val ACCENT_TILE_ALPHA = 0.22
        private const val ON_ACCENT_TILE_ALPHA = 0.60
        private const val ACCENT_MIDDLE_ALPHA = 0.65
        private const val LIST_BORDER_ALPHA = 0.45
        private const val SCRIM_TOP_ALPHA = 0x33 / 255f
        private const val SCRIM_MID_ALPHA = 0x66 / 255f
        private const val SCRIM_BOTTOM_ALPHA = 0xF2 / 255f
        private const val DETAIL_SCRIM_MID_ALPHA = 0xB3 / 255f
    }
}

/** Colour calculations behind the theme (docs/designs/appearance-v2, "colour maths"). Works on opaque colours. */
object ColorMath {
    /** [top] painted with opacity [alpha] (0..1) over [bottom], rounded per channel; the result is opaque. */
    fun over(top: Color, alpha: Float, bottom: Color): Color = mix(top, alpha.toDouble(), bottom)

    /** Same as [over] with a precise [alpha]; halves round up so the result matches a designer's hex calculation. */
    fun mix(top: Color, alpha: Double, bottom: Color): Color {
        fun channel(t: Int, b: Int) = Math.round(b * (1 - alpha) + t * alpha).toInt().coerceIn(0, CHANNEL_MAX)
        return rgb(channel(red(top), red(bottom)), channel(green(top), green(bottom)), channel(blue(top), blue(bottom)))
    }

    /** Hue (0..360), HSL saturation and HSL lightness (both 0..1) of an opaque colour. */
    data class Hsl(val hue: Double, val saturation: Double, val lightness: Double)

    /** Hue (0..360), HSV saturation and HSV brightness (both 0..1): what the Custom colour sliders show. */
    data class Hsv(val hue: Float, val saturation: Float, val value: Float)

    fun toHsl(color: Color): Hsl {
        val r = red(color) / MAX
        val g = green(color) / MAX
        val b = blue(color) / MAX
        val top = maxOf(r, g, b)
        val bottom = minOf(r, g, b)
        val d = top - bottom
        val lightness = (top + bottom) / 2
        if (d == 0.0) return Hsl(0.0, 0.0, lightness)
        val saturation = d / (1 - Math.abs(2 * lightness - 1))
        val sector = when (top) {
            r -> ((g - b) / d) % SECTORS
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
        return Hsl((sector * DEGREES_PER_SECTOR + FULL_TURN) % FULL_TURN, saturation, lightness)
    }

    fun toHsv(color: Color): Hsv {
        val hsl = toHsl(color)
        val value = hsl.lightness + hsl.saturation * minOf(hsl.lightness, 1 - hsl.lightness)
        val saturation = if (value == 0.0) 0.0 else 2 * (1 - hsl.lightness / value)
        return Hsv(hsl.hue.toFloat(), saturation.toFloat(), value.toFloat())
    }

    /** The opaque colour for the slider values; [hue] wraps around, saturation and value are 0..1. */
    fun fromHsv(hue: Float, saturation: Float, value: Float): Color {
        val lightness = value * (1 - saturation / 2.0)
        val hslSaturation = if (lightness == 0.0 || lightness == 1.0) 0.0 else (value - lightness) / minOf(lightness, 1 - lightness)
        return fromHsl(hue.toDouble(), hslSaturation, lightness)
    }

    /** The opaque colour of an HSL value; [hue] wraps around. */
    fun fromHsl(hue: Double, saturation: Double, lightness: Double): Color {
        val h = ((hue % FULL_TURN) + FULL_TURN) % FULL_TURN
        val chroma = (1 - Math.abs(2 * lightness - 1)) * saturation
        val x = chroma * (1 - Math.abs((h / DEGREES_PER_SECTOR) % 2 - 1))
        val m = lightness - chroma / 2
        val (r, g, b) = when {
            h < 60 -> Triple(chroma, x, 0.0)
            h < 120 -> Triple(x, chroma, 0.0)
            h < 180 -> Triple(0.0, chroma, x)
            h < 240 -> Triple(0.0, x, chroma)
            h < 300 -> Triple(x, 0.0, chroma)
            else -> Triple(chroma, 0.0, x)
        }
        fun channel(v: Double) = Math.round((v + m) * MAX).toInt().coerceIn(0, CHANNEL_MAX)
        return rgb(channel(r), channel(g), channel(b))
    }

    /**
     * Keeps hue and HSL saturation of [color] and moves its lightness in steps of 0.01 (lighter when [lighter], else
     * darker) until the contrast with [reference] is at least [minContrast]. A colour that already passes is returned unchanged.
     */
    fun fitLightness(color: Color, reference: Color, minContrast: Double, lighter: Boolean): Color {
        val hsl = toHsl(color)
        var lightness = hsl.lightness
        var result = color
        var steps = 0
        while (contrast(result, reference) < minContrast && steps++ < MAX_FIT_STEPS) {
            lightness = (lightness + if (lighter) FIT_STEP else -FIT_STEP).coerceIn(0.0, 1.0)
            result = fromHsl(hsl.hue, hsl.saturation, lightness)
        }
        return result
    }

    /** The dark text colour (#0B0D12) or white, whichever has the higher contrast with [background]. */
    fun bestTextOn(background: Color): Color =
        if (contrast(DARK_TEXT, background) >= contrast(Color.White, background)) DARK_TEXT else Color.White

    /** WCAG contrast ratio between two opaque colours (1 = identical, 21 = black on white). */
    fun contrast(a: Color, b: Color): Double {
        val (lighter, darker) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (lighter + CONTRAST_OFFSET) / (darker + CONTRAST_OFFSET)
    }

    private fun red(c: Color) = (c.toArgb() shr RED_SHIFT) and CHANNEL_MAX
    private fun green(c: Color) = (c.toArgb() shr GREEN_SHIFT) and CHANNEL_MAX
    private fun blue(c: Color) = c.toArgb() and CHANNEL_MAX
    private fun rgb(r: Int, g: Int, b: Int) = Color(OPAQUE_ALPHA or (r shl RED_SHIFT) or (g shl GREEN_SHIFT) or b)

    private fun luminance(color: Color): Double =
        LUMA_RED * linear(red(color)) + LUMA_GREEN * linear(green(color)) + LUMA_BLUE * linear(blue(color))

    private fun linear(channel255: Int): Double {
        val v = channel255 / MAX
        return if (v <= LINEAR_CUTOFF) v / LINEAR_DIVISOR else ((v + GAMMA_OFFSET) / GAMMA_DIVISOR).pow(GAMMA)
    }

    private val DARK_TEXT = Color(0xFF0B0D12)
    private const val CHANNEL_MAX = 255
    private const val MAX = 255.0
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val OPAQUE_ALPHA = 0xFF000000.toInt()
    private const val FULL_TURN = 360.0
    private const val SECTORS = 6.0
    private const val DEGREES_PER_SECTOR = 60.0
    private const val FIT_STEP = 0.01
    private const val MAX_FIT_STEPS = 100
    private const val CONTRAST_OFFSET = 0.05
    private const val LUMA_RED = 0.2126
    private const val LUMA_GREEN = 0.7152
    private const val LUMA_BLUE = 0.0722
    private const val LINEAR_CUTOFF = 0.03928
    private const val LINEAR_DIVISOR = 12.92
    private const val GAMMA_OFFSET = 0.055
    private const val GAMMA_DIVISOR = 1.055
    private const val GAMMA = 2.4
}

/** The palette that is on screen right now (it moves during the 220 ms cross-fade). `AppColors` reads it. */
object ThemeState {
    /** The palette before anything was shown: the default, so a cold start never flashes another colour. */
    val initialPalette: ThemePalette = ThemePalette.of(Appearance.DEFAULT)

    private var shown by mutableStateOf(initialPalette)

    /** The palette on screen right now. Reading it inside a composable or a draw block follows later changes. */
    val palette: ThemePalette get() = shown

    /** Shows [palette] at once. */
    fun show(palette: ThemePalette) {
        shown = palette
    }
}
