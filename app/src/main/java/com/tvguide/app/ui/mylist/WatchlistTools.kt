package com.tvguide.app.ui.mylist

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlist.WatchlistGenres
import com.tvguide.app.domain.watchlist.WatchlistSort
import com.tvguide.app.ui.collections.SortIcon
import com.tvguide.app.ui.components.FilterChip
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.TintAlpha

/** Row of tool chips: Sort, Genre and (while something is changed) Reset. [panelOpen] says if the genre panel is open. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchlistToolbar(state: MyListUiState, actions: MyListActions, panelOpen: Boolean, onTogglePanel: () -> Unit) {
    val layout = LocalLayoutSpec.current
    val changed = state.sort != WatchlistSort.SMART || state.selectedGenres.isNotEmpty()
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SortChip(state.sort, actions.onSelectSort)
        GenreChip(state.selectedGenres.size, panelOpen, onTogglePanel)
        if (changed) {
            Box(
                Modifier.height(Sizes.ToolChipHeight).clip(PillShape).clickable(role = Role.Button, onClick = actions.onReset)
                    .padding(horizontal = Spacing.Md),
                contentAlignment = Alignment.Center,
            ) {
                Text("Reset", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
            }
        }
    }
}

/** A 36dp pill. Active (a sort or genres chosen) = accent tint and accent outline. */
@Composable
private fun ToolChip(active: Boolean, description: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Sizes.ToolChipHeight / 2)
    Row(
        Modifier
            .height(Sizes.ToolChipHeight)
            .clip(shape)
            .background(if (active) AppColors.Accent.copy(alpha = TintAlpha.ToolChipActive) else AppColors.SurfaceVariant)
            .border(BorderStroke(Sizes.Hairline, if (active) AppColors.Accent else AppColors.Outline), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = Sizes.ToolChipPaddingHorizontal),
        horizontalArrangement = Arrangement.spacedBy(Sizes.ToolChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** The Sort chip: shows "Sort" for smart order, else the chosen option; opens a radio menu. */
@Composable
private fun SortChip(sort: WatchlistSort, onSelect: (WatchlistSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolChip(sort != WatchlistSort.SMART, "Sort, now ${sort.label}", { open = true }) {
            Icon(SortIcon, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(Sizes.ToolIcon))
            Text(if (sort == WatchlistSort.SMART) "Sort" else sort.label, style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(Sizes.ToolIcon))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = AppColors.Surface) {
            WatchlistSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(option.label)
                            if (option == WatchlistSort.SMART) {
                                Text("New episodes first (default)", style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted)
                            }
                        }
                    },
                    leadingIcon = { RadioDot(selected = option == sort) },
                    onClick = {
                        open = false
                        onSelect(option)
                    },
                )
            }
            Text(
                "Titles with no value for the chosen field are listed last.",
                style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
        }
    }
}

/** A round radio indicator for the sort menu: a ring, with an accent dot inside when [selected]. */
@Composable
private fun RadioDot(selected: Boolean) {
    val color = if (selected) AppColors.Accent else AppColors.CheckboxBorder
    Box(Modifier.size(Sizes.RadioOuter).border(Sizes.RadioStroke, color, CircleShape), contentAlignment = Alignment.Center) {
        if (selected) Box(Modifier.size(Sizes.RadioInner).clip(CircleShape).background(AppColors.Accent))
    }
}

/** The Genre chip: opens the genre panel; a count badge shows how many genres are selected. */
@Composable
private fun GenreChip(selectedCount: Int, panelOpen: Boolean, onClick: () -> Unit) {
    val description = if (selectedCount == 0) "Genre filter" else "Genre filter, $selectedCount selected"
    ToolChip(selectedCount > 0, description, onClick) {
        Icon(Icons.Filled.Menu, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(Sizes.ToolIcon))
        Text("Genre", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
        if (selectedCount > 0) {
            Text(
                selectedCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.OnAccent,
                modifier = Modifier.clip(CircleShape).background(AppColors.Accent).padding(horizontal = Sizes.CountBadgePaddingHorizontal, vertical = Sizes.CountBadgePaddingVertical),
            )
        }
        Icon(
            if (panelOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(Sizes.ToolIcon),
        )
    }
}

/** The collapsible genre panel: chips with counts for THIS section only, and a Clear link. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenrePanel(visible: Boolean, state: MyListUiState, actions: MyListActions) {
    val layout = LocalLayoutSpec.current
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(Motion.EXPAND)) + fadeIn(tween(Motion.STATE_CHANGE)),
        exit = shrinkVertically(tween(Motion.EXPAND)) + fadeOut(tween(Motion.STATE_CHANGE)),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(bottom = Spacing.Md)) {
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(AppColors.Surface)
                    .border(BorderStroke(Sizes.Hairline, AppColors.Outline), MaterialTheme.shapes.large).padding(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                Text("GENRE", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    state.genreOptions.forEach { option ->
                        val selected = state.selectedGenres.any { it.equals(option.name, ignoreCase = true) }
                        FilterChip("${option.name}  ${option.count}", selected) { actions.onToggleGenre(option.name) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Shows titles with any selected genre. Only genres of this section are listed.",
                        style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.labelLarge, color = AppColors.Accent,
                        modifier = Modifier.clip(PillShape).clickable(role = Role.Button, onClick = actions.onClearGenres)
                            .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
                    )
                }
            }
        }
    }
}

/** "Showing 4 of 7 TV shows" plus, while sorting by rating or runtime, how many titles lack that value. */
@Composable
internal fun SummaryLine(state: MyListUiState) {
    val layout = LocalLayoutSpec.current
    val line = WatchlistGenres.countLine(state.entries.size, state.count, state.selectedGenres.isNotEmpty(), sectionNoun(state.kind))
    val field = when (state.sort) {
        WatchlistSort.RATING_HIGHEST, WatchlistSort.RATING_LOWEST -> "rating"
        WatchlistSort.RUNTIME_SHORTEST, WatchlistSort.RUNTIME_LONGEST -> "runtime"
        else -> null
    }
    val showNote = field != null && state.missingValueCount > 0 && state.entries.isNotEmpty()
    val note = if (showNote) " - ${state.missingValueCount} without $field, listed last" else ""
    // The first number (shown count, or the total) is bold, as in the design.
    val firstNumber = Regex("[0-9]+").find(line)
    val text = buildAnnotatedString {
        append(line + note)
        firstNumber?.let { addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = AppColors.OnBackground), it.range.first, it.range.last + 1) }
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted,
        modifier = Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
    )
}

/** "TV shows" / "movies" for the count line. */
private fun sectionNoun(kind: TitleKind): String = if (kind == TitleKind.TV) "TV shows" else "movies"

/** Shown when the chosen genres match nothing on the page. */
@Composable
internal fun NoMatchState(state: MyListUiState, actions: MyListActions) {
    val page = if (state.list == TrackingList.WATCH_LATER) "Watch later" else "Liked"
    val section = if (state.kind == TitleKind.TV) "TV Shows" else "Movies"
    val otherSection = if (state.kind == TitleKind.TV) "Movies" else "TV Shows"
    val genres = state.selectedGenres.joinToString(" or ")
    Column(
        Modifier.fillMaxWidth().padding(Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Box(Modifier.size(Sizes.EmptyStateCircle).clip(CircleShape).background(AppColors.Accent.copy(alpha = TintAlpha.EmptyStateCircle)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Menu, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(Sizes.EmptyStateGlyph))
        }
        Text("No titles match", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Nothing in $page $section has the genre $genres. Your $otherSection list is not affected.",
            style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center,
        )
        Button(
            onClick = actions.onClearGenres,
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent, contentColor = AppColors.OnAccent),
        ) { Text("Clear", style = MaterialTheme.typography.labelLarge) }
    }
}
