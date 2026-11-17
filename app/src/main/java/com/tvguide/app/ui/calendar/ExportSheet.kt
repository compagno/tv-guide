package com.tvguide.app.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tvguide.app.domain.calendar.ExportPeriod
import com.tvguide.app.domain.calendar.ExportScope
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing

private val InfoNoteText =
    "Creates a calendar file with all-day events. Open it with Google Calendar or any calendar app. " +
        "Nothing is synced and no sign-in is needed. Adding the same file again updates the events instead of duplicating them."

/** The "Add to calendar" sheet: a bottom sheet on phones, a centred card on tablets and phones in landscape. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportSheet(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    if (layout.useNavRail || layout.isShort) {
        Dialog(onDismissRequest = actions.onCloseExport) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = CalendarStyle.CardMaxHeight).clip(RoundedCornerShape(CalendarStyle.SheetCorner)).background(AppColors.Surface)
                    .verticalScroll(rememberScrollState()).padding(Spacing.Lg),
            ) { ExportSheetBody(state, actions) }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = actions.onCloseExport,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AppColors.Surface,
            shape = RoundedCornerShape(topStart = CalendarStyle.SheetCorner, topEnd = CalendarStyle.SheetCorner),
        ) {
            Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.Lg).padding(bottom = Spacing.Lg)) {
                ExportSheetBody(state, actions)
            }
        }
    }
}

@Composable
private fun ExportSheetBody(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions) {
    val export = state.export
    val isTv = state.kind == TitleKind.TV
    val nothing = export.count == 0
    Text("Add to calendar", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground)
    val section = if (isTv) "TV Shows" else "Movies"
    val countText = when {
        nothing -> "nothing to add"
        export.count == 1 -> "1 event"
        else -> "${export.count} events"
    }
    Text("$section - $countText", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, modifier = Modifier.padding(bottom = Spacing.Md))

    GroupLabel("What to add")
    RadioOption(export.scope == ExportScope.LIKED_ONLY, if (isTv) "Liked shows only" else "Liked movies only", "Episodes and releases of your Liked titles") {
        actions.onExportScope(ExportScope.LIKED_ONLY)
    }
    RadioOption(export.scope == ExportScope.EVERYTHING_SHOWN, "Everything shown", "Also \"More to watch\", with your filters applied") {
        actions.onExportScope(ExportScope.EVERYTHING_SHOWN)
    }
    GroupLabel("Period")
    RadioOption(export.period == ExportPeriod.SHOWN_MONTH, "This month", CalendarDateText.monthTitle(state.month)) {
        actions.onExportPeriod(ExportPeriod.SHOWN_MONTH)
    }
    RadioOption(export.period == ExportPeriod.NEXT_THREE_MONTHS, "Next 3 months", "From today") {
        actions.onExportPeriod(ExportPeriod.NEXT_THREE_MONTHS)
    }
    InfoNote()
    CreateButton(enabled = !nothing, onClick = actions.onCreateFile)
    TextButton(onClick = actions.onCloseExport, modifier = Modifier.fillMaxWidth()) { Text("Cancel", color = AppColors.OnMuted) }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AppColors.OnMuted,
        modifier = Modifier.padding(top = Spacing.Md, bottom = 2.dp),
    )
}

@Composable
private fun RadioOption(selected: Boolean, label: String, hint: String, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CalendarStyle.CellShape).selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).border(BorderStroke(2.dp, if (selected) AppColors.Accent else AppColors.OnMuted), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(AppColors.Accent)) }
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnBackground)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
}

@Composable
private fun InfoNote() {
    Text(
        InfoNoteText, style = MaterialTheme.typography.bodySmall, color = AppColors.OnBackground,
        modifier = Modifier.padding(vertical = Spacing.Md).fillMaxWidth().clip(CalendarStyle.CellShape)
            .background(AppColors.SurfaceVariant).padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun CreateButton(enabled: Boolean, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else CalendarStyle.DISABLED_ALPHA
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(PillShape).background(AppColors.Accent.copy(alpha = alpha))
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.semantics(mergeDescendants = true) { disabled() }),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (enabled) "Create calendar file" else "Nothing to add for this choice",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnAccent,
        )
    }
}
