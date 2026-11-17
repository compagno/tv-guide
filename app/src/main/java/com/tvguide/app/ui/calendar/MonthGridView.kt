package com.tvguide.app.ui.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.calendar.MarkerDot
import com.tvguide.app.domain.calendar.MonthGrid
import com.tvguide.app.ui.components.SkeletonBlock
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private const val DAYS_IN_WEEK = 7
private val CellShape = RoundedCornerShape(12.dp)
private val CellGap = 3.dp
private val DotSize = 7.dp

/** Cell height compared with its width on phones (design: 1 to 1.08). */
private const val CELL_HEIGHT_RATIO = 1.08f

/** A day cell is at least this tall on wide screens, where it holds two title chips. */
private val WideCellMinHeight = 104.dp

/** A day cell in a phone in landscape (short window) is a low fixed strip so the whole month fits. */
private val ShortCellHeight = 40.dp

/** The weekday headings and the month's day cells (or grey placeholders while loading). */
@Composable
internal fun MonthGridView(state: ReleaseCalendarUiState, onSelectDay: (LocalDate) -> Unit) {
    val layout = LocalLayoutSpec.current
    Column(Modifier.padding(horizontal = layout.gutter), verticalArrangement = Arrangement.spacedBy(CellGap)) {
        WeekdayHeadings()
        val rows = state.cells.chunked(DAYS_IN_WEEK)
        rows.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                week.forEach { cell ->
                    val cellModifier = Modifier.weight(1f)
                    when {
                        cell == null -> Box(cellModifier)
                        state.isLoading -> SkeletonBlock(cellModifier.cellHeight(), CellShape)
                        else -> DayCellView(cell, state.today, onSelectDay, cellModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.cellHeight(): Modifier {
    val layout = LocalLayoutSpec.current
    return when {
        layout.isShort -> height(ShortCellHeight)
        layout.isExpanded -> heightIn(min = WideCellMinHeight)
        else -> aspectRatio(1f / CELL_HEIGHT_RATIO)
    }
}

@Composable
private fun WeekdayHeadings() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
        (0 until DAYS_IN_WEEK).forEach { offset ->
            val day: DayOfWeek = MonthGrid.DEFAULT_FIRST_DAY.plus(offset.toLong())
            Text(
                day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.OnMuted,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(bottom = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DayCellView(cell: DayCell, today: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier) {
    val layout = LocalLayoutSpec.current
    val background by animateColorAsState(
        if (cell.isSelected) AppColors.Accent.copy(alpha = 0.28f).compositeOver(AppColors.Surface) else AppColors.Surface,
        tween(Motion.STATE_CHANGE),
        label = "cellBackground",
    )
    val borderColor = if (cell.isSelected) AppColors.Accent else Color.Transparent
    val isPast = cell.date.isBefore(today)
    Column(
        modifier
            .cellHeight()
            .clip(CellShape)
            .background(background)
            .border(BorderStroke(1.dp, borderColor), CellShape)
            .clickable(role = Role.Button) { onSelect(cell.date) }
            .semantics(mergeDescendants = true) { contentDescription = cellDescription(cell) }
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = if (layout.isExpanded) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (layout.isShort) 1.dp else Spacing.Xs),
    ) {
        DayNumber(cell, isPast)
        if (layout.isExpanded) CellChips(cell) else if (!layout.isShort || cell.releaseCount > 0) CellDots(cell)
    }
}

private fun cellDescription(cell: DayCell): String {
    val releases = when (cell.releaseCount) {
        0 -> "no releases"
        1 -> "1 release"
        else -> "${cell.releaseCount} releases"
    }
    return "${CalendarDateText.dayLong(cell.date)}, $releases"
}

/** The day number; today is a filled accent circle. */
@Composable
private fun DayNumber(cell: DayCell, isPast: Boolean) {
    val layout = LocalLayoutSpec.current
    val size = if (layout.isShort) 20.dp else 24.dp
    Box(
        Modifier.size(size).clip(CircleShape).background(if (cell.isToday) AppColors.Accent else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            cell.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = when {
                cell.isToday -> AppColors.OnAccent
                isPast -> AppColors.OnMuted
                else -> AppColors.OnBackground
            },
        )
    }
}

/** Up to three dots and "+n" (phones). */
@Composable
private fun CellDots(cell: DayCell) {
    Row(Modifier.height(DotSize), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        cell.markers.dots.forEach { Dot(it) }
        if (cell.markers.extra > 0) Text("+${cell.markers.extra}", style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted)
    }
}

@Composable
private fun Dot(dot: MarkerDot) {
    Box(
        Modifier.size(DotSize).clip(CircleShape).alpha(if (dot.isOut) OUT_ALPHA else 1f)
            .background(if (dot.isLiked) AppColors.Accent else AppColors.AccentSecondary),
    )
}

/** Releases that are already out are drawn at half strength (design). */
private const val OUT_ALPHA = 0.5f

/** Two title chips and "+n more" (tablets). */
@Composable
private fun CellChips(cell: DayCell) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cell.chips.forEach { chip ->
            val tint = if (chip.isLiked) AppColors.Accent else AppColors.AccentSecondary
            Text(
                chip.name,
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.OnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().alpha(if (chip.isOut) 0.6f else 1f).clip(RoundedCornerShape(6.dp))
                    .background(tint.copy(alpha = 0.24f)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        val more = cell.releaseCount - cell.chips.size
        if (more > 0) Text("+$more more", style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted, modifier = Modifier.padding(start = 5.dp))
    }
}
