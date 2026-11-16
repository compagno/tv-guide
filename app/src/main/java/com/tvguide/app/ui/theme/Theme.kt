package com.tvguide.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tvguide.app.domain.appearance.Appearance
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Colour tokens from docs/designs/design-system.md. All colours of the app live here. The ones that follow the owner's
 * theme choice (background, surfaces, accents and their tiles and scrims) are read from [ThemeState]; the rest are fixed.
 */
object AppColors {
    val Background: Color get() = ThemeState.palette.background
    val Surface: Color get() = ThemeState.palette.surface
    val SurfaceVariant: Color get() = ThemeState.palette.surfaceVariant
    val SurfaceHighest: Color get() = ThemeState.palette.surfaceHighest
    val Outline: Color get() = ThemeState.palette.outline
    val OnBackground = Color(0xFFF2F4F8)
    val OnMuted = Color(0xFF9AA3B5)
    val Accent: Color get() = ThemeState.palette.accent
    val AccentSecondary: Color get() = ThemeState.palette.accentSecondary
    val OnAccent: Color get() = ThemeState.palette.onAccent
    val Liked = Color(0xFFFF4D79)

    /** Fill of the thumbs-down button and the "Disliked" marker: a calm slate, so it never looks like an error. */
    val Disliked = Color(0xFF5A6478)
    val NewEpisode = Color(0xFFFFB020)

    /** [NewEpisode] amber at 55% over the surface: border, kicker and control of a new episode marked as watched. */
    val NewEpisodeWatched = Color(0xFF956C21)

    /** The star next to a rating (amber). */
    val Rating = Color(0xFFFFB020)

    /** Translucent black behind round buttons on top of a poster backdrop. */
    val ScrimLight = Color(0x66000000)

    /** Translucent white fills for pills and secondary buttons on a hero or backdrop. */
    val GlassFill = Color(0x26FFFFFF)
    val GlassFillStrong = Color(0x2EFFFFFF)

    /** Muted white for small facts (year, rating) on a hero. */
    val OnHeroMuted = Color(0xFFC9D0DE)

    /** Text and icons on an accent, liked or disliked coloured fill. */
    val OnFilled = Color.White

    /** Hero and detail backdrops fade to the page colour through these steps. */
    val HeroScrimTop: Color get() = ThemeState.palette.heroScrimTop
    val HeroScrimMid: Color get() = ThemeState.palette.heroScrimMid
    val HeroScrimBottom: Color get() = ThemeState.palette.heroScrimBottom
    val DetailScrimMid: Color get() = ThemeState.palette.detailScrimMid

    /** Hero page dots: the other slides. */
    val DotInactive = Color(0x66FFFFFF)

    /** Dark text on the amber NEW badge. */
    val OnNewEpisode = Color(0xFF2A1B00)

    /** Export and import page (docs/designs/export-import): good / bad / warning tones for chips, notes and big icons. */
    val Success = Color(0xFF4CD6A0)
    val SuccessContainer = Color(0xFF143A2E)
    val Danger = Color(0xFFFF6B6B)
    val DangerText = Color(0xFFFF9A9A)
    val DangerContainer = Color(0xFF3A2024)
    val DangerNoteFill = Color(0xFF2A1D22)
    val DangerNoteBorder = Color(0xFF5B2F3A)
    val DangerNoteText = Color(0xFFFFD5D5)
    val WarningContainer = Color(0xFF3A2D12)
    val WarningNoteFill = Color(0xFF2C2313)
    val WarningNoteBorder = Color(0xFF5B4513)
    val WarningNoteText = Color(0xFFFFE3A8)
    val InfoNoteFill = Color(0xFF14283A)
    val InfoNoteBorder = Color(0xFF264A66)
    val InfoNoteText = Color(0xFFCFE8FF)

    /** Dark text on the amber Replace button. */
    val OnWarning = Color(0xFF1A1200)

    /** Icon tiles on the page cards: accent tile (Export) and blue tile (Import). */
    /** Track of a parent switch with only some children on (design: collections). */
    val AccentMiddle: Color get() = ThemeState.palette.accentMiddle
    val AccentTile: Color get() = ThemeState.palette.accentTile
    val OnAccentTile: Color get() = ThemeState.palette.onAccentTile
    val InfoTile = Color(0xFF12384A)

    /** Switch and checkbox off state, and disabled button text. */
    val ControlOff = Color(0xFF8A93A8)
    val CheckboxBorder = Color(0xFF7B8397)
    val OnDisabled = Color(0xFF7B8397)

    /** Border of an import list card that is switched on. */
    val ListCardOnBorder: Color get() = ThemeState.palette.listCardOnBorder

    /** Palette for the deterministic poster fallback gradient. */
    val PosterFallback = listOf(
        Color(0xFF6D3DF0), Color(0xFFE0457B), Color(0xFF1FA2C9), Color(0xFFF08A2E),
        Color(0xFF2BB673), Color(0xFFC0392B), Color(0xFF5B6EE1), Color(0xFF9B59B6),
    )
}

/** Spacing on a 4dp grid. */
object Spacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
}

/** Fixed component sizes that are not spacing (touch targets, avatars, hero details). */
object Sizes {
    /** Smallest comfortable tap target. */
    val TouchTarget = 48.dp
    val ActionButtonHeight = 48.dp

    /** Rows of lists and menus (settings rows, More menu items, navigation bar minimum). */
    val ListRowMinHeight = 64.dp

    /** The thin pill that marks an auto-hidden bar: long side and short side. */
    val HandlePillLong = 36.dp
    val HandlePillShort = 4.dp

    /** How far the hint pill floats above the bottom edge, clear of the handle. */
    val HintPillLift = 36.dp
    val HeroButtonHeight = 40.dp

    /** Square badge boxes (trailer play icon, service letter). */
    val IconBox = 40.dp
    val CastAvatar = 64.dp
    val CastItemWidth = 84.dp

    /** Room reserved at the top of the detail hero for the back button. */
    val DetailTopClearance = 64.dp

    /** The detail top bar turns solid after this much scrolling. */
    val DetailBarSolidAfter = 230.dp

    /** The small refresh icon of a Home row: icon size, and how far its 48dp touch target sticks out on each side. */
    val RefreshIcon = 16.dp
    val RefreshTargetOverhang = 14.dp

    /** New cards rise this far while they fade in after a refresh. */
    val RefreshCardRise = 8.dp

    /** The notification time dialog (design: notification-time-and-themes, "Time picker"). */
    val TimeDialogCornerRadius = 28.dp
    val TimeDialogWidth = 328.dp

    /** A screen shorter than this (a phone held sideways) opens the time picker as typed input. */
    const val ShortScreenHeightDp = 500

    val HeroDotSize = 6.dp
    val HeroDotSelectedWidth = 18.dp
}

/** Animation durations in milliseconds (design-system.md "Motion"). */
object Motion {
    const val PRESS = 120
    const val STATE_CHANGE = 220
    const val EXPAND = 280
    const val CONTENT_REVEAL = 450
    const val HERO_CROSS_FADE = 600
    const val HEART_POP = 300
    const val HERO_ADVANCE_MS = 5_000L
    const val SNACKBAR_MS = 3_000L

    /** Confirmations without Undo (created, added): short, and a tap anywhere closes them sooner. */
    const val BRIEF_MESSAGE_MS = 1_500L

    /** A Home row growing, fading in and rising in after the first like. */
    const val ROW_REVEAL_MS = 300

    /** The first "Because you liked" row starts this much later than "Your picks". */
    const val ROW_REVEAL_STAGGER_MS = 80

    /** A Home row collapsing out after the last like was removed. */
    const val ROW_COLLAPSE_MS = 220

    /** One spin of the refresh icon. */
    const val REFRESH_SPIN_MS = 500

    /** A refreshed card fading in and rising. */
    const val REFRESH_CARD_REVEAL_MS = 280

    /** Delay between two neighbouring refreshed cards. */
    const val REFRESH_CARD_STAGGER_MS = 40

    /** How long the "Updated - N new suggestions" subtitle stays. */
    const val REFRESH_FEEDBACK_MS = 2_500L

    /** The first-like hint fading out. */
    const val HINT_FADE_MS = 150
}

/** The Material colour scheme for the palette that is on screen. */
private fun colorSchemeOf(palette: ThemePalette) = darkColorScheme(
    primary = palette.accent,
    onPrimary = palette.onAccent,
    secondary = palette.accentSecondary,
    background = palette.background,
    onBackground = AppColors.OnBackground,
    surface = palette.surface,
    onSurface = AppColors.OnBackground,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = AppColors.OnMuted,
    outline = palette.outline,
    error = AppColors.Liked,
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp), // hero title
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),                              // screen title
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),                             // row title
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 13.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),                          // chips, buttons
    labelMedium = TextStyle(fontSize = 11.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp), // badges
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),   // chips, badges
    medium = RoundedCornerShape(12.dp), // posters
    large = RoundedCornerShape(20.dp),  // hero, panels
)

/** Pill shape for search field, buttons and the segmented toggle. */
val PillShape = CircleShape

/**
 * The app theme: dark and cinematic, with the owner's accent colour and background ([appearance]). A change fades over
 * [Motion.STATE_CHANGE] ms. The first frame already has the right colours, because the palette is set before drawing.
 */
@Composable
fun TvGuideTheme(appearance: Appearance = Appearance.DEFAULT, content: @Composable () -> Unit) {
    val target = ThemePalette.of(appearance)
    remember { ThemeState.show(target) } // first composition: no fade from the default
    val progress = remember { Animatable(1f) }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = ThemeState.palette // continue from what is on screen if a fade is still running
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.STATE_CHANGE)) { ThemeState.show(ThemePalette.blend(from, to, value)) }
    }
    MaterialTheme(colorScheme = colorSchemeOf(ThemeState.palette), typography = AppTypography, shapes = AppShapes, content = content)
}
