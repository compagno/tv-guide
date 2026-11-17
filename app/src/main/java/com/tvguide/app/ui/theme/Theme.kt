package com.tvguide.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvguide.app.domain.appearance.Appearance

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
    val OnBackground: Color get() = ThemeState.palette.onBackground
    val OnMuted: Color get() = ThemeState.palette.onMuted
    val Accent: Color get() = ThemeState.palette.accent
    val AccentSecondary: Color get() = ThemeState.palette.accentSecondary
    val OnAccent: Color get() = ThemeState.palette.onAccent
    val Liked: Color get() = ThemeState.palette.like

    /** Fill of the thumbs-down button and the "Disliked" marker: a calm slate, so it never looks like an error. */
    val Disliked = Color(0xFF5A6478)
    val NewEpisode: Color get() = ThemeState.palette.newEpisode

    /** [NewEpisode] at 55% over the surface: border, kicker and control of a new episode marked as watched. */
    val NewEpisodeWatched: Color get() = ColorMath.mix(NewEpisode, NEW_WATCHED_ALPHA, Surface)

    /** The star next to a rating (amber). */
    val Rating: Color get() = ThemeState.palette.rating

    /** Translucent black behind round buttons on top of a poster backdrop. */
    val ScrimLight = Color(0x66000000)

    /** Translucent white fills for pills and secondary buttons on a hero or backdrop. */
    val GlassFill = Color(0x26FFFFFF)
    val GlassFillStrong = Color(0x2EFFFFFF)

    /** Muted white for small facts (year, rating) on a hero. */
    val OnHeroMuted = Color(0xFFC9D0DE)

    /** Text and icons on an accent, liked or disliked coloured fill. */
    val OnFilled = Color.White // only on fills that stay the same on every theme (poster overlays, the slate Disliked fill)

    /** Label on the Like fill: dark or white, whichever reads better on the current Like colour. */
    val OnLiked: Color get() = ThemeState.palette.onLike

    /** Label on the strong danger fill (delete button) and the warning icon on its container. */
    val OnDanger: Color get() = ThemeState.palette.onDanger
    val WarningIcon: Color get() = ThemeState.palette.warningIcon

    /** True on the Light background. */
    val IsLight: Boolean get() = ThemeState.palette.isLight


    /** Text and icons over a poster or a hero scrim: near-white on every theme, because those scrims stay dark. */
    val OnScrim = Color(0xFFF2F4F8)

    /** Where the detail hero fades to: the page colour on dark themes, the dark scrim colour on Light. */
    val DetailScrimEnd: Color get() = ThemeState.palette.heroScrimBottom.copy(alpha = 1f)

    /** The widget has its own dark background, so its text colours do not follow the theme. */
    val WidgetOnNew = Color(0xFF2A1B00)
    val WidgetDate = Color(0xFF5EC8FF)

    /**
     * The label colour for text or an icon on a filled pill of the given [kind]: Like and the accent each have their own
     * readable label colour, every other fill (the slate Disliked fill) keeps white.
     */
    fun onFill(kind: FillKind): Color = when (kind) {
        FillKind.LIKE -> OnLiked
        FillKind.ACCENT -> OnAccent
        FillKind.OTHER -> OnFilled
    }

    private const val NEW_WATCHED_ALPHA = 0.55

    /** Hero and detail backdrops fade to the page colour through these steps. */
    val HeroScrimTop: Color get() = ThemeState.palette.heroScrimTop
    val HeroScrimMid: Color get() = ThemeState.palette.heroScrimMid
    val HeroScrimBottom: Color get() = ThemeState.palette.heroScrimBottom
    val DetailScrimMid: Color get() = ThemeState.palette.detailScrimMid

    /** Hero page dots: the other slides. */
    val DotInactive = Color(0x66FFFFFF)

    /** Dark text on the amber NEW badge. */
    val OnNewEpisode: Color get() = ThemeState.palette.onNewEpisode

    /** Export and import page (docs/designs/export-import): good / bad / warning tones for chips, notes and big icons. */
    val Success: Color get() = ThemeState.palette.success
    val SuccessContainer: Color get() = ThemeState.palette.successContainer
    val Danger: Color get() = ThemeState.palette.dangerStrong
    val DangerText: Color get() = ThemeState.palette.danger
    val DangerContainer: Color get() = ThemeState.palette.dangerContainer
    val DangerNoteFill: Color get() = ThemeState.palette.dangerFill
    val DangerNoteBorder: Color get() = ThemeState.palette.dangerNoteBorder
    val DangerNoteText: Color get() = ThemeState.palette.dangerNoteText
    val WarningContainer: Color get() = ThemeState.palette.warningContainer
    val WarningNoteFill: Color get() = ThemeState.palette.warningFill
    val WarningNoteBorder: Color get() = ThemeState.palette.warningNoteBorder
    val WarningNoteText: Color get() = ThemeState.palette.warning
    val InfoNoteFill: Color get() = ThemeState.palette.infoFill
    val InfoNoteBorder: Color get() = ThemeState.palette.infoNoteBorder
    val InfoNoteText: Color get() = ThemeState.palette.info

    /** Dark text on the amber Replace button. */
    val OnWarning: Color get() = ThemeState.palette.onWarning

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

/** Which fill a button or pill has, so its label colour can be chosen (see [AppColors.onFill]). */
enum class FillKind { LIKE, ACCENT, OTHER }

/** Spacing on a 4dp grid. */
object Spacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
}

/** Alpha values of tinted fills (a colour laid over a surface). */
object TintAlpha {
    /** Sort / Genre pill while active. */
    const val ToolChipActive = 0.28f

    /** Icon circle of the "No titles match" state. */
    const val EmptyStateCircle = 0.25f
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

    /** Outline of the auto-hide strip and other hairlines. */
    val Hairline = 1.dp

    /** Gap between the strip's outline and its handle (the handle sits 5dp inside the strip, past the 1dp outline). */
    val StripHandleInset = 6.dp

    /** Watch later tools: height of the Sort / Genre pills, their icons, horizontal padding and icon gap. */
    val ToolChipHeight = 36.dp
    val ToolIcon = 18.dp
    val ToolChipPaddingHorizontal = 14.dp
    val ToolChipGap = 6.dp

    /** Count badge on the Genre chip. */
    val CountBadgePaddingHorizontal = 6.dp
    val CountBadgePaddingVertical = 1.dp

    /** Radio dot in the sort menu: outer ring (with its stroke) and inner dot. */
    val RadioOuter = 20.dp
    val RadioInner = 10.dp
    val RadioStroke = 2.dp

    /** Icon circle and glyph of the "No titles match" state. */
    val EmptyStateCircle = 72.dp
    val EmptyStateGlyph = 36.dp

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

    /** The accent dot at the end of the Theme row (design: appearance-v2). */
    val AccentDot = 24.dp

    /** Hairline borders and the ring around a selected swatch or card. */
    val HairlineBorder = 1.dp
    val SelectedBorder = 2.dp
    val SelectedRing = 3.dp

    /** Appearance and Colours pages: width of the options, the smallest background card, the card corner. */
    val OptionsMaxWidth = 680.dp
    val BackgroundCardMinWidth = 112.dp
    val AppearanceCardCorner = 16.dp

    /** Colours page: the dot in a row, the small dots of the Colours row, preset swatches and their touch cell. */
    val ColourDot = 24.dp
    val ColourDotSmall = 14.dp
    val PresetSwatch = 40.dp
    val PresetCell = 48.dp

    /** The compact preview (short screens): the hero strip, and the little switch of the sample. */
    val CompactHero = 44.dp
    val SampleSwitchWidth = 40.dp
    val SampleSwitchHeight = 22.dp

    /** Colour sliders: label and value column widths and the thickness of the coloured track. */
    val SliderLabelWidth = 84.dp
    val SliderValueWidth = 32.dp
    val SliderTrackHeight = 14.dp

    /** The gap between the accent dot and its ring. */
    val AccentDotGap = 2.dp
    val AccentDotRing = 1.dp

    /** The detail hero gets rounded bottom corners on Light so its dark scrim ends in a clean edge above the light page. */
    val DetailHeroLightCorner = 20.dp

    /** Appearance page: colour swatch, the small "You chose / Shown as" swatch, notice icon, background card thumbnail, preview frame. */
    val Swatch = 48.dp
    val PairSwatch = 20.dp
    val NoticeIcon = 20.dp
    val BackgroundThumb = 40.dp
    val PreviewBorder = 2.dp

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

/** The Material colour scheme for the palette that is on screen (a light base on Light, so defaults like ripples fit). */
private fun colorSchemeOf(palette: ThemePalette): ColorScheme {
    val base = if (palette.isLight) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        secondary = palette.accentSecondary,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.surface,
        onSurface = palette.onBackground,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.onMuted,
        outline = palette.outline,
        error = palette.like,
    )
}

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
