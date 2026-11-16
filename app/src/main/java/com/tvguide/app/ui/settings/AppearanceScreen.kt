package com.tvguide.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.ui.exchange.IconTile
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.ColorMath
import com.tvguide.app.ui.theme.ColourContrast
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.ThemePalette
import java.util.Locale

/** The Appearance page with its ViewModel. [onBack] is the arrow in the top bar. */
@Composable
fun AppearanceScreen(onBack: () -> Unit, onOpenColours: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    AppearanceContent(
        appearance = appearance,
        onSelectAccent = viewModel::selectAccent,
        onSelectCustom = viewModel::selectCustomAccent,
        onCustomColorChange = viewModel::setCustomColor,
        onApplyHex = viewModel::applyHex,
        onSelectBackground = viewModel::selectBackground,
        onOpenColours = onOpenColours,
        onReset = viewModel::resetAccentAndBackground,
        onBack = onBack,
    )
}

/**
 * The Appearance page body (design docs/designs/appearance-v3): a titled live preview, six accent swatches plus Custom (a
 * hue / saturation / brightness panel and a hex field), six background cards, the Colours row and "Reset accent and
 * background". Portrait phones use one column; from 700dp wide or in any landscape the preview stays in its own pane on
 * the left while the options scroll on the right ([AppearanceLayoutRule]).
 */
@Composable
fun AppearanceContent(
    appearance: Appearance,
    onSelectAccent: (AccentChoice) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onApplyHex: (String) -> Boolean,
    onSelectBackground: (BackgroundChoice) -> Unit,
    onOpenColours: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = ThemePalette.of(appearance)
    val lowContrast = ColourContrast.lowKinds(appearance)
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = "Appearance", subtitle = "Changes apply at once", onBack = onBack)
        AppearanceLayoutHost(
            preview = { compact -> PreviewCard(palette, compact, lowContrast) },
            options = {
                Options(appearance, onSelectAccent, onSelectCustom, onCustomColorChange, onApplyHex, onSelectBackground, onOpenColours, onReset)
            },
        )
    }
}

/**
 * Lays out a preview and the options: one scrolling column on a portrait phone, otherwise two independent panes (the
 * preview pane stays put, each pane scrolls only if its own content is taller than the screen).
 */
@Composable
internal fun AppearanceLayoutHost(
    preview: @Composable (compact: Boolean) -> Unit,
    options: @Composable () -> Unit,
    stickyTop: (@Composable () -> Unit)? = null,
) {
    val config = LocalConfiguration.current
    val layout = AppearanceLayoutRule.of(config.screenWidthDp.toFloat(), config.screenHeightDp.toFloat())
    val gutter = LocalLayoutSpec.current.gutter
    val vertical = if (layout.compactPreview) Spacing.Sm else Spacing.Md
    if (layout.twoPanes) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(layout.previewFraction).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(horizontal = gutter, vertical = vertical),
            ) { preview(layout.compactPreview) }
            Box(Modifier.width(Sizes.HairlineBorder).fillMaxHeight().background(AppColors.Outline))
            Column(
                Modifier.weight(1f - layout.previewFraction).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(horizontal = gutter, vertical = vertical),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                Box(Modifier.widthIn(max = Sizes.OptionsMaxWidth)) { Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) { options() } }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            stickyTop?.invoke()
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter, vertical = vertical),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = Sizes.OptionsMaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                    if (stickyTop == null) preview(false)
                    options()
                }
            }
        }
    }
}

@Composable
private fun Options(
    appearance: Appearance,
    onSelectAccent: (AccentChoice) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onApplyHex: (String) -> Boolean,
    onSelectBackground: (BackgroundChoice) -> Unit,
    onOpenColours: () -> Unit,
    onReset: () -> Unit,
) {
    OptionCard("Accent colour") {
        AccentSwatches(appearance, onSelectAccent, onSelectCustom)
        AnimatedVisibility(
            visible = appearance.accent == AccentChoice.CUSTOM,
            enter = expandVertically(tween(Motion.STATE_CHANGE)) + fadeIn(tween(Motion.STATE_CHANGE)),
            exit = shrinkVertically(tween(Motion.STATE_CHANGE)) + fadeOut(tween(Motion.STATE_CHANGE)),
        ) {
            CustomColorPanel(appearance, onCustomColorChange, onApplyHex)
        }
    }
    OptionCard("Background") {
        BackgroundGrid(appearance.background, onSelectBackground)
    }
    OptionCard(title = null) { ColoursRow(appearance, onOpenColours) }
    Box(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ActionButtonHeight)
            .background(AppColors.SurfaceVariant, CircleShape).border(BorderStroke(Sizes.HairlineBorder, AppColors.Outline), CircleShape)
            .clickable(role = Role.Button, onClick = onReset),
        contentAlignment = Alignment.Center,
    ) {
        Text("Reset accent and background", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
    }
}

@Composable
internal fun OptionCard(title: String?, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Sizes.AppearanceCardCorner)
    Column(
        Modifier.fillMaxWidth().background(AppColors.Surface, shape).border(BorderStroke(Sizes.HairlineBorder, AppColors.Outline), shape).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
        content()
    }
}

/** The "Colours" row: tile, "Original" or "N changed", four colour dots and a chevron; it opens the Colours page. */
@Composable
private fun ColoursRow(appearance: Appearance, onOpen: () -> Unit) {
    val colours = appearance.colours
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight).clickable(role = Role.Button, onClick = onOpen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(SettingsIcons.Palette)
        Column(Modifier.weight(1f)) {
            Text("Colours", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
            Text(colours.summary, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            listOf(com.tvguide.app.domain.appearance.ColourKind.LIKE, com.tvguide.app.domain.appearance.ColourKind.NEW,
                com.tvguide.app.domain.appearance.ColourKind.STAR, com.tvguide.app.domain.appearance.ColourKind.ERROR).forEach {
                Box(Modifier.size(Sizes.ColourDotSmall).background(Color(colours.colour(it)), CircleShape).border(Sizes.HairlineBorder, AppColors.OnMuted, CircleShape))
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.OnMuted)
    }
}

// ---- accent swatches ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentSwatches(appearance: Appearance, onSelectAccent: (AccentChoice) -> Unit, onSelectCustom: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        AccentChoice.entries.forEach { choice ->
            val selected = choice == appearance.accent
            if (choice == AccentChoice.CUSTOM) {
                // A selected Custom swatch shows the colour the app really uses; unselected it shows a rainbow ring.
                val shown = ThemePalette.of(appearance).accent
                Swatch(choice, selected, fill = if (selected) SolidFill(shown) else RainbowFill, onClick = onSelectCustom)
            } else {
                val base = ThemePalette.of(Appearance(choice, BackgroundChoice.DARK)).chosenAccent
                Swatch(choice, selected, fill = SolidFill(base), onClick = { onSelectAccent(choice) })
            }
        }
    }
}

private sealed interface SwatchFill
private data class SolidFill(val color: Color) : SwatchFill
private data object RainbowFill : SwatchFill

/** The rainbow ring of the Custom swatch: the hue wheel a little softer than the slider track, as in the mockup. */
private val RainbowColors = rainbowColours(saturation = 0.73f)

/** A round colour swatch with its name; the selected one has a ring and a tick. */
@Composable
private fun Swatch(choice: AccentChoice, selected: Boolean, fill: SwatchFill, onClick: () -> Unit) {
    val ringColor = (fill as? SolidFill)?.color ?: AppColors.Accent
    Column(
        Modifier.widthIn(min = Sizes.TouchTarget).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = if (choice == AccentChoice.CUSTOM) "Custom accent colour" else "${choice.label} accent" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        val fillModifier = when (fill) {
            is SolidFill -> Modifier.background(fill.color, CircleShape)
            RainbowFill -> Modifier.background(Brush.sweepGradient(RainbowColors), CircleShape)
        }
        Box(
            Modifier.size(Sizes.Swatch).then(if (selected) Modifier.border(BorderStroke(Sizes.SelectedRing, ringColor), CircleShape).padding(Spacing.Xs) else Modifier)
                .then(fillModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                val tick = if (fill is SolidFill) ColorMath.bestTextOn(fill.color) else AppColors.OnScrim
                Icon(Icons.Filled.Check, contentDescription = null, tint = tick)
            }
        }
        Text(choice.label, style = MaterialTheme.typography.bodySmall, color = if (selected) AppColors.OnBackground else AppColors.OnMuted)
    }
}

// ---- custom accent panel ----

/** The Custom panel: the colour picker, "You chose / Shown as" and the contrast message. */
@Composable
private fun CustomColorPanel(appearance: Appearance, onCustomColorChange: (Int) -> Unit, onApplyHex: (String) -> Boolean) {
    // The pair and the message follow the finger; the theme and DataStore get the colour when the drag ends.
    var live by remember(appearance.customColor) { mutableIntStateOf(appearance.customColor) }
    val palette = ThemePalette.of(appearance.copy(customColor = live))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ColourPicker(
            colour = appearance.customColor, thumb = palette.accent, pickerKey = "accent",
            onLiveChange = { live = it }, onFinished = onCustomColorChange, onApplyHex = onApplyHex,
        )
        ChosenAndShown(chosen = Color(live), shown = palette.accent)
        ContrastNotice(palette, appearance.background)
    }
}

/** The "You chose / Shown as" pair of swatches. */
@Composable
private fun ChosenAndShown(chosen: Color, shown: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        PairSwatch(chosen)
        Text("You chose", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        PairSwatch(shown)
        Text("Shown as ${HexColor.format(shown.toOpaqueArgb())}", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}

@Composable
private fun PairSwatch(color: Color) {
    Box(Modifier.size(Sizes.PairSwatch).background(color, CircleShape).border(Sizes.HairlineBorder, AppColors.OnMuted, CircleShape))
}

/** Says whether the chosen colour is used as it is or was adjusted for reading (hue is kept, only the lightness moves). */
@Composable
private fun ContrastNotice(palette: ThemePalette, background: BackgroundChoice) {
    val ratio = String.format(Locale.ENGLISH, "%.1f", ColorMath.contrast(palette.accent, palette.surfaceVariant))
    val text = if (palette.accentAdjusted) {
        val where = if (background == BackgroundChoice.LIGHT) "a light" else "this"
        "Adjusted for $where background so text in this colour stays readable ($ratio:1). Hue is kept, only the lightness moved."
    } else {
        "Readable on this background ($ratio:1). Used exactly as chosen."
    }
    Row(
        Modifier.fillMaxWidth().background(AppColors.SurfaceVariant, MaterialTheme.shapes.small).padding(Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(if (palette.accentAdjusted) Icons.Filled.Info else Icons.Filled.Check, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(Sizes.NoticeIcon))
        Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.OnBackground)
    }
}

// ---- backgrounds ----

@Composable
private fun BackgroundGrid(selected: BackgroundChoice, onSelect: (BackgroundChoice) -> Unit) {
    BoxWithConstraints {
        // Cards are at least BackgroundCardMinWidth wide, so they flow into 2 to 4 columns.
        val columns = (maxWidth / Sizes.BackgroundCardMinWidth).toInt().coerceIn(2, 4)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            BackgroundChoice.entries.chunked(columns).forEach { rowChoices ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    rowChoices.forEach { choice ->
                        BackgroundOption(choice, choice == selected, { onSelect(choice) }, Modifier.weight(1f))
                    }
                    repeat(columns - rowChoices.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun BackgroundOption(choice: BackgroundChoice, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val page = ThemePalette.of(Appearance(AccentChoice.VIOLET, choice)).background
    val shape = RoundedCornerShape(Spacing.Md)
    Column(
        modifier.heightIn(min = Sizes.ListRowMinHeight)
            .border(BorderStroke(if (selected) Sizes.SelectedBorder else Sizes.HairlineBorder, if (selected) AppColors.Accent else AppColors.Outline), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Box(Modifier.fillMaxWidth().height(Sizes.BackgroundThumb).background(page, RoundedCornerShape(Spacing.Sm)).border(BorderStroke(Sizes.HairlineBorder, AppColors.Outline), RoundedCornerShape(Spacing.Sm)))
        Text(choice.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
        Text(choice.description, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}
