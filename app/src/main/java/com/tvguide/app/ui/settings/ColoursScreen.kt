package com.tvguide.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.ColourGroup
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.ColorMath
import com.tvguide.app.ui.theme.ColourContrast
import com.tvguide.app.ui.theme.ColourPresets
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.ThemePalette
import kotlinx.coroutines.delay
import java.util.Locale

/** The Colours page with its ViewModel. [onBack] is the arrow in the top bar. */
@Composable
fun ColoursScreen(onBack: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    ColoursContent(
        appearance = appearance,
        onSetColour = viewModel::setColour,
        onApplyHex = viewModel::applyColourHex,
        onResetColour = viewModel::resetColour,
        onResetAll = viewModel::resetAllColours,
        onNewLabel = viewModel::setNewLabel,
        onMakeReadable = viewModel::makeReadable,
        onBack = onBack,
    )
}

/** Everything a colour row can do, so the row composables do not carry a long list of callbacks. */
private class ColourActions(
    val onSetColour: (ColourKind, Int) -> Unit,
    val onApplyHex: (ColourKind, String) -> Boolean,
    val onResetColour: (ColourKind) -> Unit,
    val onNewLabel: (NewLabelMode) -> Unit,
    val onMakeReadable: (ColourKind) -> Unit,
    /** The colour follows the finger while a slider moves (not saved yet). */
    val onLive: (ColourKind, Int) -> Unit,
)

/** A request to scroll to the row of [kind]; [id] makes two taps on the same colour two requests. */
private data class ScrollRequest(val kind: ColourKind, val id: Int)

/**
 * The Colours page (design docs/designs/appearance-v3): Like, NEW and the star, the alert colours and, folded away, Info and
 * Success. Each colour is an accordion row (one open at a time). On a portrait phone a sticky live strip at the top shows
 * all of them; tapping an element acts like tapping that colour's section: its row opens (and "More status colours"
 * expands for Info and Success) and scrolls into view, so the next pick changes that colour. From 700dp wide or in
 * landscape the full preview stays in its own pane instead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColoursContent(
    appearance: Appearance,
    onSetColour: (ColourKind, Int) -> Unit,
    onApplyHex: (ColourKind, String) -> Boolean,
    onResetColour: (ColourKind) -> Unit,
    onResetAll: () -> Unit,
    onNewLabel: (NewLabelMode) -> Unit,
    onMakeReadable: (ColourKind) -> Unit,
    onBack: () -> Unit,
) {
    var accordion by rememberSaveable(stateSaver = AccordionState.Saver) { mutableStateOf(AccordionState()) }
    var scrollRequest by remember { mutableStateOf<ScrollRequest?>(null) }
    var requestCounter by rememberSaveable { mutableIntStateOf(0) }

    // Colours follow the finger while a slider moves; they are saved when the finger lifts.
    var live by remember { mutableStateOf(LiveColours()) }
    // Any change of the saved colours makes the lifted live values stale (see LiveColours).
    LaunchedEffect(appearance.colours) { live = live.onSavedChanged() }
    val effective = appearance.copy(colours = live.merge(appearance.colours))
    val palette = ThemePalette.of(effective)
    val lowContrast = ColourContrast.lowKinds(effective)
    val requesters = remember { ColourKind.entries.associateWith { BringIntoViewRequester() } }
    val actions = ColourActions(
        onSetColour = { kind, argb ->
            onSetColour(kind, argb)
            live = live.lift(kind)
        },
        onApplyHex = onApplyHex, onResetColour = onResetColour, onNewLabel = onNewLabel, onMakeReadable = onMakeReadable,
        onLive = { kind, argb -> live = live.drag(kind, argb) },
    )
    // Tapping the strip (or, in two panes, the preview) works like tapping that colour's section.
    val reveal: (StripElement) -> Unit = { element ->
        val kind = ColourStrip.kindFor(element)
        accordion = accordion.reveal(kind)
        scrollRequest = ScrollRequest(kind, ++requestCounter)
    }
    LaunchedEffect(scrollRequest) {
        scrollRequest?.let {
            requesters.getValue(it.kind).bringIntoView()
            // The row grows while it opens: scroll once more when that animation is over so the editor is fully visible.
            delay(Motion.STATE_CHANGE.toLong() + SCROLL_SETTLE_MS)
            requesters.getValue(it.kind).bringIntoView()
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = "Colours", subtitle = "Changes apply at once", onBack = onBack)
        AppearanceLayoutHost(
            preview = { compact -> PreviewCard(palette, compact, lowContrast, onTap = reveal) },
            stickyTop = {
                Column {
                    ColourStripBar(palette, onTap = reveal)
                    if (lowContrast.isNotEmpty()) LowContrastLine(palette, lowContrast, Modifier.padding(horizontal = Spacing.Lg))
                }
            },
            options = {
                val toggle: (ColourKind) -> Unit = { accordion = accordion.toggle(it) }
                ColourGroupCard("Highlights", ColourGroup.HIGHLIGHTS, effective, palette, lowContrast, accordion, requesters, actions, toggle)
                ColourGroupCard("Alerts", ColourGroup.ALERTS, effective, palette, lowContrast, accordion, requesters, actions, toggle)
                MoreStatusColours(effective, palette, lowContrast, accordion, requesters, actions, { accordion = accordion.toggleMore() }, toggle)
                ResetAllButton(appearance, onResetAll)
            },
        )
    }
}

@Composable
private fun ResetAllButton(appearance: Appearance, onResetAll: () -> Unit) {
    val enabled = appearance.colours.changedCount > 0
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = Sizes.ActionButtonHeight)
                .background(AppColors.SurfaceVariant, CircleShape).border(BorderStroke(Sizes.HairlineBorder, AppColors.Outline), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onResetAll),
            contentAlignment = Alignment.Center,
        ) {
            Text("Reset all colours", style = MaterialTheme.typography.labelLarge, color = if (enabled) AppColors.OnBackground else AppColors.OnDisabled)
        }
        Text("Reset puts the original app colours back. Accent and background are not touched.", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}

@Composable
private fun ColourGroupCard(
    title: String,
    group: ColourGroup,
    appearance: Appearance,
    palette: ThemePalette,
    lowContrast: List<ColourKind>,
    accordion: AccordionState,
    requesters: Map<ColourKind, BringIntoViewRequester>,
    actions: ColourActions,
    onToggle: (ColourKind) -> Unit,
) {
    OptionCard(title) {
        ColourKind.entries.filter { it.group == group }.forEach {
            ColourRow(it, appearance, palette, it in lowContrast, accordion.open == it, requesters.getValue(it), actions) { onToggle(it) }
        }
    }
}

@Composable
private fun MoreStatusColours(
    appearance: Appearance,
    palette: ThemePalette,
    lowContrast: List<ColourKind>,
    accordion: AccordionState,
    requesters: Map<ColourKind, BringIntoViewRequester>,
    actions: ColourActions,
    onToggleMore: () -> Unit,
    onToggle: (ColourKind) -> Unit,
) {
    val turn by animateFloatAsState(if (accordion.moreExpanded) CHEVRON_OPEN_DEGREES else 0f, tween(Motion.STATE_CHANGE), label = "moreChevron")
    OptionCard(title = null) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Sizes.TouchTarget)
                .clickable(role = Role.Button, onClick = onToggleMore)
                .semantics { contentDescription = "More status colours, ${if (accordion.moreExpanded) "expanded" else "collapsed"}" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.rotate(turn))
            Text("More status colours (Info, Success)", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
        }
        if (accordion.moreExpanded) {
            ColourKind.entries.filter { it.group == ColourGroup.MORE }.forEach {
                ColourRow(it, appearance, palette, it in lowContrast, accordion.open == it, requesters.getValue(it), actions) { onToggle(it) }
            }
        }
    }
}

private const val CHEVRON_OPEN_DEGREES = 90f

/** Extra wait after the row animation before the second scroll. */
private const val SCROLL_SETTLE_MS = 50L

/** One accordion row: a header (dot, name, use, hex, tags) and, when open, the presets, the picker and the hints. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColourRow(
    kind: ColourKind,
    appearance: Appearance,
    palette: ThemePalette,
    low: Boolean,
    open: Boolean,
    requester: BringIntoViewRequester,
    actions: ColourActions,
    onHeaderTap: () -> Unit,
) {
    val colours = appearance.colours
    val colour = colours.colour(kind)
    val turn by animateFloatAsState(if (open) CHEVRON_OPEN_DEGREES else 0f, tween(Motion.STATE_CHANGE), label = "rowChevron")
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(requester).animateContentSize(tween(Motion.STATE_CHANGE))) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight)
                .selectable(selected = open, role = Role.Button, onClick = onHeaderTap)
                .semantics { contentDescription = "${kind.label}, ${HexColor.format(colour)}${if (colours.isChanged(kind)) ", changed" else ""}${if (low) ", low contrast" else ""}" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Box(Modifier.size(Sizes.ColourDot).background(Color(colour), CircleShape).border(Sizes.HairlineBorder, AppColors.OnMuted, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(kind.label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
                Text(kind.usage, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            }
            if (colours.isChanged(kind)) Tag("Changed")
            if (low) LowMark()
            Text(HexColor.format(colour), style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.rotate(turn))
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(Motion.STATE_CHANGE)) + fadeIn(tween(Motion.STATE_CHANGE)),
            exit = shrinkVertically(tween(Motion.STATE_CHANGE)) + fadeOut(tween(Motion.STATE_CHANGE)),
        ) {
            ColourEditor(kind, appearance, palette, actions)
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = AppColors.OnAccentTile,
        modifier = Modifier.background(AppColors.AccentTile, CircleShape).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}

/** The dashed "!" mark of a colour that is hard to see. */
@Composable
private fun LowMark() {
    Text(
        "!", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = AppColors.OnBackground,
        modifier = Modifier.semantics { contentDescription = "Low contrast" }
            .dashedBox(AppColors.OnMuted, AppColors.SurfaceHighest).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}

/** What is inside an open row. */
@Composable
private fun ColourEditor(
    kind: ColourKind,
    appearance: Appearance,
    palette: ThemePalette,
    actions: ColourActions,
) {
    val colours = appearance.colours
    val colour = colours.colour(kind)
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.Md), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        Presets(kind, colour) { actions.onSetColour(kind, it) }
        ColourPicker(
            colour = colour, thumb = Color(colour), pickerKey = kind.name,
            onLiveChange = { actions.onLive(kind, it) }, onFinished = { actions.onSetColour(kind, it) }, onApplyHex = { actions.onApplyHex(kind, it) },
        )
        if (kind == ColourKind.NEW) NewLabelControl(colours.newLabel, actions.onNewLabel)
        ContrastHint(kind, colour, palette, onMakeReadable = { actions.onMakeReadable(kind) })
        Box(
            Modifier.heightIn(min = Sizes.TouchTarget).background(AppColors.SurfaceVariant, CircleShape).border(BorderStroke(Sizes.HairlineBorder, AppColors.Outline), CircleShape)
                .clickable(enabled = colours.isChanged(kind), role = Role.Button) { actions.onResetColour(kind) }.padding(horizontal = Spacing.Lg),
            contentAlignment = Alignment.Center,
        ) {
            Text("Reset", style = MaterialTheme.typography.labelLarge, color = if (colours.isChanged(kind)) AppColors.OnBackground else AppColors.OnDisabled)
        }
    }
}

/** "Original" first, then the twelve quick colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Presets(kind: ColourKind, current: Int, onPick: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        PresetSwatch("Original", kind.original, current == kind.original) { onPick(kind.original) }
        ColourPresets.ALL.filter { it != kind.original }.forEach {
            PresetSwatch(HexColor.format(it).removePrefix("#"), it, current == it) { onPick(it) }
        }
    }
}

@Composable
private fun PresetSwatch(label: String, colour: Int, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.widthIn(min = Sizes.PresetCell).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = if (label == "Original") "Original colour" else "Colour $label" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Box(
            Modifier.size(Sizes.PresetSwatch).then(if (selected) Modifier.border(BorderStroke(Sizes.SelectedRing, Color(colour)), CircleShape).padding(Spacing.Xs) else Modifier)
                .background(Color(colour), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = ColorMath.bestTextOn(Color(colour)))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted)
    }
}

/** Auto, Dark or Light label on the NEW badge. */
@Composable
private fun NewLabelControl(mode: NewLabelMode, onChange: (NewLabelMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text("Label on the NEW badge", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            NewLabelMode.entries.forEach {
                val selected = it == mode
                Text(
                    it.name.lowercase().replaceFirstChar { c -> c.titlecase(Locale.ENGLISH) },
                    style = MaterialTheme.typography.labelLarge, color = if (selected) AppColors.OnAccent else AppColors.OnBackground,
                    modifier = Modifier.heightIn(min = Sizes.TouchTarget)
                        .background(if (selected) AppColors.Accent else AppColors.SurfaceVariant, CircleShape)
                        .selectable(selected = selected, role = Role.RadioButton) { onChange(it) }
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
                )
            }
        }
        Text(
            "Auto picks black or white for the best contrast (the original label while the fill is the original colour).",
            style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
        )
    }
}

/**
 * The non-blocking contrast hint (a neutral dashed box that stays readable whatever colours are chosen). A hard-to-see
 * colour is never changed by the app; "Make it readable" is an optional one-tap fix.
 */
@Composable
private fun ContrastHint(kind: ColourKind, colour: Int, palette: ThemePalette, onMakeReadable: () -> Unit) {
    val value = Color(colour)
    val ratio = ColourContrast.ratio(kind, value, palette)
    val low = ColourContrast.isLow(kind, value, palette)
    val minimum = ColourContrast.minimumFor(kind)
    val labelRatio = ColorMath.contrast(palette.onNewEpisode, palette.newEpisode)
    val labelLow = kind == ColourKind.NEW && ColourContrast.isNewLabelLow(palette.onNewEpisode, palette.newEpisode)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (low) {
            HintBox(
                Icons.Filled.Warning, "Warning",
                "Low contrast on this background (${format(ratio)}:1, ${format(minimum)}:1 or more is easy to see). It may be hard to see. Kept exactly as you chose.",
                action = "Make it readable", onAction = onMakeReadable,
            )
        } else {
            HintBox(Icons.Filled.Check, "OK", "Easy to see on this background (${format(ratio)}:1).")
        }
        if (labelLow) HintBox(Icons.Filled.Warning, "Warning", "The label is hard to read on this fill (${format(labelRatio)}:1). Try Dark or Light, or Auto.")
    }
}

private fun format(value: Double) = String.format(Locale.ENGLISH, "%.1f", value)

@Composable
private fun HintBox(icon: ImageVector, iconDescription: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().dashedBox(AppColors.OnMuted, AppColors.SurfaceHighest).padding(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = iconDescription, tint = AppColors.OnBackground, modifier = Modifier.size(Sizes.NoticeIcon))
            Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.OnBackground)
        }
        if (action != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.Accent,
                modifier = Modifier.heightIn(min = Sizes.TouchTarget).clickable(role = Role.Button, onClick = onAction).padding(vertical = Spacing.Sm),
            )
        }
    }
}
