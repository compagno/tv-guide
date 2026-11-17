package com.tvguide.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.calendar.ExportPeriod
import com.tvguide.app.domain.calendar.ExportScope
import com.tvguide.app.domain.calendar.Release
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.FilterButton
import com.tvguide.app.ui.components.FilterPanel
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing
import java.time.LocalDate

/** Everything the screen can ask for. Every callback has a default so a test only names what it uses. */
data class ReleaseCalendarActions(
    val onBack: () -> Unit = {},
    val onSelectKind: (TitleKind) -> Unit = {},
    val onSetFilters: (Filters) -> Unit = {},
    /** Called when "Show filters" (under a day with hidden releases) opens the filter panel. */
    val onOpenFilters: () -> Unit = {},
    val onSelectDay: (LocalDate) -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onToday: () -> Unit = {},
    val onGoToNextMonthWithReleases: () -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    val onAddOne: (Release) -> Unit = {},
    val onOpenExport: () -> Unit = {},
    val onCloseExport: () -> Unit = {},
    val onExportScope: (ExportScope) -> Unit = {},
    val onExportPeriod: (ExportPeriod) -> Unit = {},
    val onCreateFile: () -> Unit = {},
)

/** Test tag of the day panel (and of the empty-month state that replaces it). */
const val DAY_PANEL_TAG = "dayPanel"

/**
 * The release calendar page (design docs/designs/release-calendar). A phone in portrait scrolls one column: header, month
 * grid, day panel. A window wider than tall (phone landscape, tablet landscape) shows two panes: grid left, day panel right.
 */
@Composable
fun ReleaseCalendarContent(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions, modifier: Modifier = Modifier) {
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val openFilters = {
        filtersOpen = true
        actions.onOpenFilters()
    }
    BoxWithConstraints(modifier.fillMaxSize().background(AppColors.Background)) {
        // Two panes whenever the window is wider than tall (a window size class would not tell phone landscape from a tablet portrait).
        val twoPanes = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            CalendarTopBar(state, filtersOpen, { filtersOpen = !filtersOpen }, actions)
            if (twoPanes) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(LEFT_PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                        CalendarHeader(state, filtersOpen, actions)
                        MonthGridView(state, actions.onSelectDay)
                    }
                    Box(Modifier.width(1.dp).fillMaxSize().background(AppColors.Outline))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { DayArea(state, actions, openFilters) }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    CalendarHeader(state, filtersOpen, actions)
                    MonthGridView(state, actions.onSelectDay)
                    DayArea(state, actions, openFilters)
                }
            }
        }
        if (state.export.isOpen) ExportSheet(state, actions)
    }
}

/** The grid pane is a little wider than the day panel in landscape (design: 1.15 to 1). */
private const val LEFT_PANE_WEIGHT = 1.15f

@Composable
private fun CalendarTopBar(state: ReleaseCalendarUiState, filtersOpen: Boolean, onToggleFilters: () -> Unit, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = layout.gutter / 2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Text("Release calendar", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground, modifier = Modifier.weight(1f))
        FilterButton(state.filters.forKind(state.kind).activeCount, filtersOpen, onToggleFilters)
        IconButton(onClick = actions.onOpenExport) {
            Icon(CalendarPlusIcon, contentDescription = "Add to calendar", tint = AppColors.OnBackground)
        }
    }
}

/** Section toggle, Today chip, filter panel, offline line, month arrows and the colour key. */
@Composable
private fun CalendarHeader(state: ReleaseCalendarUiState, filtersOpen: Boolean, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentedToggle(state.kind, actions.onSelectKind)
        Spacer(Modifier.weight(1f))
        TodayChip(actions.onToday)
    }
    FilterPanel(
        visible = filtersOpen,
        kind = state.kind,
        filters = state.filters,
        onToggleService = { actions.onSetFilters(state.filters.toggleService(it)) },
        onToggleGenre = { actions.onSetFilters(state.filters.toggleGenre(it)) },
        onClear = { actions.onSetFilters(Filters.NONE) },
        onToggleShowDisliked = { actions.onSetFilters(state.filters.toggleShowDisliked()) },
    )
    if (state.isOffline) OfflineLine()
    if (state.isLoading) LoadingLine()
    MonthNavigation(state, actions)
    ColourKey(state.kind)
}

@Composable
private fun TodayChip(onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 36.dp).clip(PillShape).background(AppColors.SurfaceVariant)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text("Today", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground) }
}

/** The design's amber line; the same words as on the other pages, with a plain hyphen as in the mockup. */
@Composable
private fun OfflineLine() {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(AppColors.NewEpisode))
        Text("Offline - showing saved data", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
    }
}

@Composable
private fun LoadingLine() {
    val layout = LocalLayoutSpec.current
    Text(
        "Loading release dates...",
        style = MaterialTheme.typography.labelMedium,
        color = AppColors.OnMuted,
        modifier = Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
    )
}

@Composable
private fun MonthNavigation(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(start = layout.gutter, end = layout.gutter / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            CalendarDateText.monthTitle(state.month),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = AppColors.OnBackground,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = actions.onPreviousMonth, enabled = state.canGoPrevious, modifier = Modifier.size(44.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        IconButton(onClick = actions.onNextMonth, modifier = Modifier.size(44.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

/** What the dot colours mean. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColourKey(kind: TitleKind) {
    val layout = LocalLayoutSpec.current
    FlowRow(
        Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KeyItem(AppColors.Accent, if (kind == TitleKind.TV) "Episode of a Liked show" else "Liked movie")
        KeyItem(AppColors.AccentSecondary, "More to watch")
        KeyItem(AppColors.OnMuted, "Already out")
    }
}

@Composable
private fun KeyItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted)
    }
}
