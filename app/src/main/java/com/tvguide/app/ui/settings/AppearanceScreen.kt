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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.ui.exchange.SwitchTrack
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.ColorMath
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.ThemePalette
import java.util.Locale

/** The Appearance page with its ViewModel. [onBack] is the arrow in the top bar. */
@Composable
fun AppearanceScreen(onBack: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    AppearanceContent(
        appearance = appearance,
        onSelectAccent = viewModel::selectAccent,
        onSelectCustom = viewModel::selectCustomAccent,
        onCustomColorChange = viewModel::setCustomColor,
        onApplyHex = viewModel::applyHex,
        onSelectBackground = viewModel::selectBackground,
        onReset = viewModel::resetToDefaults,
        onBack = onBack,
    )
}

/**
 * The Appearance page body (design docs/designs/appearance-v2): a titled live preview, six accent swatches plus Custom (a
 * hue / saturation / brightness panel and a hex field), six background cards and "Reset to defaults". Single column on
 * narrow screens; preview left and options right from [Sizes.SideBySideMinWidth]. Every choice applies at once everywhere.
 */
@Composable
fun AppearanceContent(
    appearance: Appearance,
    onSelectAccent: (AccentChoice) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onApplyHex: (String) -> Boolean,
    onSelectBackground: (BackgroundChoice) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val gutter = LocalLayoutSpec.current.gutter
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = "Appearance", subtitle = "Changes apply at once", onBack = onBack)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sideBySide = maxWidth >= Sizes.SideBySideMinWidth
            val options = @Composable { modifier: Modifier ->
                Options(appearance, onSelectAccent, onSelectCustom, onCustomColorChange, onApplyHex, onSelectBackground, onReset, modifier)
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter, vertical = Spacing.Md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.widthIn(max = Sizes.AppearanceMaxWidth).fillMaxWidth()) {
                    if (sideBySide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                            Column(Modifier.weight(1f)) { PreviewCard() }
                            options(Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                            PreviewCard()
                            options(Modifier)
                        }
                    }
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
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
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
        Box(
            Modifier.fillMaxWidth().heightIn(min = Sizes.ActionButtonHeight)
                .background(AppColors.SurfaceVariant, CircleShape).border(BorderStroke(1.dp, AppColors.Outline), CircleShape)
                .clickable(role = Role.Button, onClick = onReset),
            contentAlignment = Alignment.Center,
        ) {
            Text("Reset to defaults", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
        }
    }
}

@Composable
private fun OptionCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Sizes.AppearanceCardCorner)
    Column(
        Modifier.fillMaxWidth().background(AppColors.Surface, shape).border(BorderStroke(1.dp, AppColors.Outline), shape).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
        content()
    }
}

// ---- accent swatches ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentSwatches(appearance: Appearance, onSelectAccent: (AccentChoice) -> Unit, onSelectCustom: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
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
private val RainbowColors = (0..HUE_STOPS).map { ColorMath.fromHsv(it * HUE_STEP, RAINBOW_SATURATION, 1f) }

private const val RAINBOW_SATURATION = 0.73f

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
            Modifier.size(Sizes.Swatch).then(if (selected) Modifier.border(BorderStroke(3.dp, ringColor), CircleShape).padding(Spacing.Xs) else Modifier)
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

// ---- custom colour panel ----

/** The Custom panel: Hue, Saturation and Brightness sliders, a hex field, "You chose / Shown as" and the contrast message. */
@Composable
private fun CustomColorPanel(appearance: Appearance, onCustomColorChange: (Int) -> Unit, onApplyHex: (String) -> Boolean) {
    val chosen = Color(appearance.customColor)
    // The sliders keep their own HSV values while dragging: a round trip through hex would lose the hue of grey colours.
    // rememberSaveable keeps the grey hue over a rotation; the colour is only saved when the finger lifts (see below).
    var hsv by rememberSaveable(stateSaver = HsvSaver) { mutableStateOf(ColorMath.toHsv(chosen)) }
    LaunchedEffect(appearance.customColor) {
        if (ColorMath.fromHsv(hsv.hue, hsv.saturation, hsv.value).toOpaqueArgb() != appearance.customColor) hsv = ColorMath.toHsv(chosen)
    }
    val live = ColorMath.fromHsv(hsv.hue, hsv.saturation, hsv.value)
    // The panel follows the finger at once; the theme and DataStore get the colour when the drag ends.
    val palette = ThemePalette.of(appearance.copy(customColor = live.toOpaqueArgb()))
    fun move(hue: Float = hsv.hue, saturation: Float = hsv.saturation, value: Float = hsv.value) {
        hsv = ColorMath.Hsv(hue, saturation, value)
    }
    fun save() = onCustomColorChange(live.toOpaqueArgb())
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ColorSlider("Hue", hsv.hue, 0f..MAX_HUE, palette.accent, hueTrack(), onFinished = ::save) { move(hue = it) }
        ColorSlider(
            "Saturation", hsv.saturation * PERCENT, 0f..PERCENT, palette.accent,
            listOf(ColorMath.fromHsv(hsv.hue, 0f, hsv.value), ColorMath.fromHsv(hsv.hue, 1f, hsv.value)),
            onFinished = ::save,
        ) { move(saturation = it / PERCENT) }
        ColorSlider(
            "Brightness", hsv.value * PERCENT, MIN_BRIGHTNESS..PERCENT, palette.accent,
            listOf(Color.Black, ColorMath.fromHsv(hsv.hue, hsv.saturation, 1f)),
            onFinished = ::save,
        ) { move(value = it / PERCENT) }
        HexField(HexColor.format(appearance.customColor), onApplyHex)
        ChosenAndShown(chosen = live, shown = palette.accent)
        ContrastNotice(palette, appearance.background)
    }
}

private const val MAX_HUE = 359f
private const val PERCENT = 100f
private const val MIN_BRIGHTNESS = 10f
/** The hue track: every 60 degrees at full saturation and brightness, wrapping back to the start. */
private fun hueTrack(): List<Color> = (0..HUE_STOPS).map { ColorMath.fromHsv(it * HUE_STEP, 1f, 1f) }

private const val HUE_STOPS = 6
private const val HUE_STEP = 60f

/** Keeps the HSV values over a rotation (hex alone would lose the hue of a grey colour). */
private val HsvSaver = listSaver<ColorMath.Hsv, Float>(
    save = { listOf(it.hue, it.saturation, it.value) },
    restore = { ColorMath.Hsv(it[0], it[1], it[2]) },
)

private fun Color.toOpaqueArgb(): Int = toArgb() or OPAQUE_ALPHA

private const val OPAQUE_ALPHA = 0xFF000000.toInt()

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    thumb: Color,
    track: List<Color>,
    onFinished: () -> Unit,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.widthIn(min = Sizes.SliderLabelWidth))
        Slider(
            value = value.coerceIn(range), onValueChange = onChange, onValueChangeFinished = onFinished, valueRange = range,
            modifier = Modifier.weight(1f).heightIn(min = Sizes.TouchTarget).semantics { contentDescription = label }
                .drawBehind {
                    // The coloured track the mockup shows: a thin bar behind the slider.
                    val y = size.height / 2
                    drawLine(Brush.horizontalGradient(track), Offset(0f, y), Offset(size.width, y), strokeWidth = Sizes.SliderTrackHeight.toPx())
                },
            colors = SliderDefaults.colors(thumbColor = thumb, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
        )
        Text(value.toInt().toString(), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.widthIn(min = Sizes.SliderValueWidth))
    }
}

@Composable
private fun HexField(saved: String, onApplyHex: (String) -> Boolean) {
    // Saveable: a half-typed colour and the error message survive a rotation.
    var text by rememberSaveable { mutableStateOf(saved) }
    var focused by remember { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    // Follow the sliders while the owner is not typing.
    LaunchedEffect(saved) { if (!focused) text = saved }
    val invalid = HexColor.parse(text) == null
    Column {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.take(MAX_HEX_LENGTH).uppercase(Locale.ENGLISH)
                // A valid colour is applied at once; a half-typed one only complains when the owner is done.
                if (onApplyHex(text)) showError = false
            },
            label = { Text("Hex colour") },
            singleLine = true,
            isError = showError && invalid,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { showError = invalid }),
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (focused && !it.isFocused) showError = invalid
                focused = it.isFocused
            },
        )
        if (showError && invalid) {
            Text("Enter 6 hex digits, for example #3A7BFF", style = MaterialTheme.typography.bodySmall, color = AppColors.DangerText)
        }
    }
}

private const val MAX_HEX_LENGTH = 7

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
    Box(Modifier.size(Sizes.PairSwatch).background(color, CircleShape).border(1.dp, AppColors.OnMuted, CircleShape))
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
        val columns = if (maxWidth >= Sizes.ThreeColumnsMinWidth) 3 else 2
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
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AppColors.Accent else AppColors.Outline), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Box(Modifier.fillMaxWidth().height(Sizes.BackgroundThumb).background(page, RoundedCornerShape(Spacing.Sm)).border(BorderStroke(1.dp, AppColors.Outline), RoundedCornerShape(Spacing.Sm)))
        Text(choice.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
        Text(choice.description, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}

// ---- preview ----

/**
 * The titled PREVIEW card: a bordered frame (muted text colour), a header and a dashed divider around a small sample
 * screen drawn with the live theme. Nothing in it is tappable.
 */
@Composable
private fun PreviewCard() {
    val frame = RoundedCornerShape(Sizes.AppearanceCardCorner)
    val muted = AppColors.OnMuted
    Column(
        Modifier.fillMaxWidth().background(AppColors.Surface, frame).border(BorderStroke(Sizes.PreviewBorder, muted), frame)
            .semantics { contentDescription = "Preview" },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.Md + Spacing.Xs, vertical = Spacing.Sm)
                .drawBehind {
                    // The dashed divider under the header.
                    drawLine(muted, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("PREVIEW", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2f.sp), color = AppColors.OnBackground)
            Text("Sample only, nothing here is tappable", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
        }
        SampleScreen(Modifier.padding(Spacing.Md))
    }
}

@Composable
private fun SampleScreen(modifier: Modifier) {
    val shape = RoundedCornerShape(Spacing.Md)
    Column(modifier.fillMaxWidth().background(AppColors.Background, shape).border(BorderStroke(1.dp, AppColors.Outline), shape)) {
        Column(
            Modifier.fillMaxWidth().background(AppColors.AccentTile).padding(Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            Text("New episode S2E4 - Streaming service", style = MaterialTheme.typography.labelMedium, color = AppColors.AccentSecondary)
            Text("Slow Horses", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground)
        }
        Column(Modifier.padding(Spacing.Lg), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            SampleRow {
                SamplePill("Watch trailer", AppColors.Accent, AppColors.OnAccent)
                SamplePill("Like", AppColors.Liked, AppColors.OnLiked)
                SamplePill("NEW", AppColors.NewEpisode, AppColors.OnNewEpisode, outline = AppColors.NewEpisodeOutline)
                Icon(Icons.Filled.Star, contentDescription = null, tint = AppColors.Rating, modifier = Modifier.size(Sizes.NoticeIcon))
                Text("8.1", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
            }
            SampleRow {
                SamplePill("Drama", AppColors.AccentTile, AppColors.OnAccentTile)
                SamplePill("Thriller", AppColors.SurfaceVariant, AppColors.OnBackground)
                SwitchTrack(on = true)
                Text("See all", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
            }
            SampleRow {
                SampleNote("Offline", AppColors.DangerText, AppColors.DangerNoteFill)
                SampleNote("Mobile data", AppColors.WarningNoteText, AppColors.WarningNoteFill)
                SampleNote("Scan done", AppColors.InfoNoteText, AppColors.InfoNoteFill)
            }
        }
        Row(Modifier.fillMaxWidth().background(AppColors.Surface).padding(Spacing.Md), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            SamplePill("Home", AppColors.AccentTile, AppColors.OnBackground)
            Text("Liked", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
            Text("Watch later", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SampleRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm), itemVerticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun SamplePill(text: String, background: Color, content: Color, outline: Color = Color.Transparent) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = content,
        modifier = Modifier.background(background, CircleShape)
            .then(if (outline.alpha > 0f) Modifier.border(1.dp, outline, CircleShape) else Modifier)
            .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    )
}

@Composable
private fun SampleNote(text: String, content: Color, fill: Color) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = content,
        modifier = Modifier.background(fill, MaterialTheme.shapes.small).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}
