package com.tvguide.app.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing

/** True when the user turned animations off in Android settings; we then skip decorative motion. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * TV Shows / Movies toggle with a sliding thumb. Both options get the width of the wider label, so
 * large font sizes never clip the text.
 */
@Composable
fun SegmentedToggle(selected: TitleKind, onSelect: (TitleKind) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(TitleKind.TV to "TV Shows", TitleKind.MOVIE to "Movies")
    val density = LocalDensity.current
    var totalWidthPx by remember { mutableIntStateOf(0) }
    val optionWidth = with(density) { (totalWidthPx / 2).toDp() }
    // Animate a 0..1 position, not the width in dp: the width is 0 until the first measure, and animating
    // that jump made the thumb slide from TV to Movies every time a page opened with Movies selected.
    val thumbPosition by animateFloatAsState(
        if (selected == TitleKind.TV) 0f else 1f,
        tween(Motion.STATE_CHANGE),
        label = "toggleThumb",
    )
    val thumbOffset = optionWidth * thumbPosition
    Box(modifier.clip(PillShape).background(AppColors.SurfaceVariant).padding(3.dp)) {
        Box(Modifier.offset(x = thumbOffset).width(optionWidth).height(34.dp).clip(PillShape).background(AppColors.Accent))
        Row(Modifier.width(IntrinsicSize.Max).onSizeChanged { totalWidthPx = it.width }) {
            options.forEach { (kind, label) ->
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                        .clip(PillShape)
                        .selectable(selected = kind == selected, role = Role.Tab, onClick = { onSelect(kind) })
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (kind == selected) AppColors.OnAccent else AppColors.OnMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Pill search field with a clear button. */
@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(44.dp).clip(PillShape).background(AppColors.SurfaceVariant).padding(horizontal = Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search shows and movies", style = MaterialTheme.typography.bodyLarge, color = AppColors.OnMuted)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = AppColors.OnBackground, fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                cursorBrush = SolidColor(AppColors.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Filled.Clear,
                contentDescription = "Clear search",
                tint = AppColors.OnMuted,
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { onQueryChange("") },
            )
        }
    }
}

/** Round filter button with a count badge. */
@Composable
fun FilterButton(activeCount: Int, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = if (activeCount == 0) "Filters" else "Filters, $activeCount active"
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (expanded) AppColors.Accent.copy(alpha = 0.35f) else AppColors.SurfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Menu, contentDescription = null, tint = AppColors.OnBackground)
        if (activeCount > 0) {
            Text(
                activeCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.OnAccent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(AppColors.Accent)
                    .padding(horizontal = 5.dp),
            )
        }
    }
}

/** A selectable filter chip. The touch target is 48dp tall; the visible chip is smaller. */
@Composable
fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .background(if (selected) AppColors.Accent.copy(alpha = 0.30f) else AppColors.Surface)
                .border(BorderStroke(1.dp, if (selected) AppColors.Accent else AppColors.Outline), MaterialTheme.shapes.small)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The tick means the state is not shown by colour alone.
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Box(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
        }
    }
}

/** Genres offered in the filter panel (same list as the design). */
val FilterGenres = listOf(
    "Drama", "Comedy", "Action", "Thriller", "Sci-Fi", "Fantasy", "Crime", "Horror", "Mystery", "Adventure",
)

/**
 * Collapsible panel with service chips (TV only: movies have no service filter) and genre chips.
 * The animation is 280ms expand/collapse.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterPanel(
    visible: Boolean,
    kind: TitleKind,
    filters: Filters,
    onToggleService: (Service) -> Unit,
    onToggleGenre: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleShowDisliked: () -> Unit = {},
) {
    val layout = LocalLayoutSpec.current
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(Motion.EXPAND)) + fadeIn(tween(Motion.STATE_CHANGE)),
        exit = shrinkVertically(tween(Motion.EXPAND)) + fadeOut(tween(Motion.STATE_CHANGE)),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Sm, bottom = Spacing.Md)) {
            androidx.compose.foundation.layout.Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(AppColors.Surface)
                    .border(BorderStroke(1.dp, AppColors.Outline), MaterialTheme.shapes.large)
                    .padding(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                // The chip groups scroll when the panel would be taller than 55% of the screen,
                // so "Clear all filters" below stays reachable (e.g. phone in landscape).
                val maxChipsHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp
                androidx.compose.foundation.layout.Column(
                    Modifier.heightIn(max = maxChipsHeight).verticalScroll(rememberScrollState()),
                ) {
                // Wide windows put the two groups side by side.
                if (layout.isExpanded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                        if (kind == TitleKind.TV) {
                            FilterGroup("Network / service", Modifier.weight(1f)) { ServiceChips(filters, onToggleService) }
                        }
                        FilterGroup("Genre", Modifier.weight(1f)) { GenreChips(filters, onToggleGenre) }
                    }
                } else {
                    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                        if (kind == TitleKind.TV) {
                            FilterGroup("Network / service") { ServiceChips(filters, onToggleService) }
                        }
                        FilterGroup("Genre") { GenreChips(filters, onToggleGenre) }
                    }
                }
                }
                // Outside the scrolling chips, so it is always reachable (the genre list can be long).
                FilterGroup("Disliked titles") { ShowDislikedChip(filters, onToggleShowDisliked) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(PillShape)
                        .background(AppColors.SurfaceVariant)
                        .border(BorderStroke(1.dp, AppColors.Outline), PillShape)
                        .clickable(role = Role.Button, onClick = onClear),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Clear all filters", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** The "Show disliked" option (off by default): when on, disliked titles are no longer hidden from Top, the Because rows and the hero. */
@Composable
private fun ShowDislikedChip(filters: Filters, onToggle: () -> Unit) {
    FilterChip("Show disliked", filters.showDisliked, onToggle)
}

@Composable
private fun ServiceChips(filters: Filters, onToggle: (Service) -> Unit) {
    Service.entries.forEach { service ->
        FilterChip(service.displayName, service in filters.services) { onToggle(service) }
    }
}

@Composable
private fun GenreChips(filters: Filters, onToggle: (String) -> Unit) {
    FilterGenres.forEach { genre ->
        FilterChip(genre, filters.genres.any { it.equals(genre, ignoreCase = true) }) { onToggle(genre) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            chips()
        }
    }
}

/** 40dp accent circle that jumps to the top; fades and scales in and out (the caller wraps it in AnimatedVisibility). */
@Composable
fun BackToTopButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(AppColors.Accent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Back to top" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = AppColors.OnAccent)
    }
}

/** Small line shown when saved data is displayed because the device is not on Wi-Fi. */
@Composable
fun OfflineIndicator(modifier: Modifier = Modifier) {
    // The mobile-data strip above the screen already says it, so this line steps aside while the strip shows.
    if (com.tvguide.app.ui.notice.LocalMobileDataNoticeShown.current) return
    val layout = LocalLayoutSpec.current
    Row(
        modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(AppColors.NewEpisode))
        Text("Offline – showing saved data", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
    }
}

/** Pill shown while a scan runs. */
@Composable
fun ScanStatusPill(label: String, modifier: Modifier = Modifier) {
    val layout = LocalLayoutSpec.current
    Row(
        modifier
            .padding(horizontal = layout.gutter)
            .padding(top = Spacing.Sm, bottom = Spacing.Md)
            .clip(PillShape)
            .background(AppColors.Surface)
            .border(BorderStroke(1.dp, AppColors.Outline), PillShape)
            .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AppColors.Accent)
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}

/** A dashed-looking message box for empty rows. */
@Composable
fun EmptyMessage(text: String, modifier: Modifier = Modifier, withGutter: Boolean = true) {
    val layout = LocalLayoutSpec.current
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = AppColors.OnMuted,
        modifier = modifier
            .padding(horizontal = if (withGutter) layout.gutter else 0.dp, vertical = Spacing.Sm)
            .fillMaxWidth()
            .border(BorderStroke(1.dp, AppColors.Outline), MaterialTheme.shapes.medium)
            .padding(Spacing.Lg),
    )
}
