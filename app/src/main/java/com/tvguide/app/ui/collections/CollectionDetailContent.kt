package com.tvguide.app.ui.collections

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as columnItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.collections.PickerFilter
import com.tvguide.app.domain.collections.PickerRow
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.ui.exchange.ButtonStyle
import com.tvguide.app.ui.exchange.ExchangeButton
import com.tvguide.app.ui.exchange.SheetFooter
import com.tvguide.app.ui.exchange.SheetFrame
import com.tvguide.app.ui.exchange.SheetHeader
import com.tvguide.app.ui.exchange.TickBox
import com.tvguide.app.ui.home.metaLine
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** What one collection's page can do. Every action has an empty default so tests can pass only what they check. */
data class CollectionDetailActions(
    val onBack: () -> Unit = {},
    val onSelectKind: (TitleKind) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onAddTitles: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDialogNameChanged: (String) -> Unit = {},
    val onConfirmDialog: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onPickerQuery: (String) -> Unit = {},
    val onPickerFilter: (PickerFilter) -> Unit = {},
    val onPickerToggle: (String) -> Unit = {},
    val onPickerConfirm: () -> Unit = {},
    val onClosePicker: () -> Unit = {},
)

/**
 * Content width from which the TV Shows | Movies toggle moves into the top bar (about a 900dp window next to the rail);
 * narrower pages put it under the counts.
 */
private val WideContentWidth = 820.dp

private val ListCardMinWidth = 320.dp

/**
 * One collection's page without a ViewModel (so it can be tested): top bar with Back, name, Share and a menu; counts and
 * genre chips; the section toggle; the titles (each with a remove button) or an empty state; the Add titles button, the
 * dialogs, the picker sheet and the message bar.
 */
@Composable
fun CollectionDetailContent(state: CollectionDetailUiState, actions: CollectionDetailActions, modifier: Modifier = Modifier) {
    val collection = state.collection
    if (collection == null) {
        Box(modifier.fillMaxSize()) // not loaded yet, or the collection is gone (the app frame leaves this page)
        return
    }
    val layout = LocalLayoutSpec.current
    val isEmpty = collection.entries.isEmpty()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= WideContentWidth
        val summary = CollectionSummary.of(collection)
        Column(Modifier.fillMaxSize()) {
            DetailTopBar(collection.name, isEmpty, wide, state.kind, actions)
            when {
                isEmpty -> EmptyCollectionState(actions.onAddTitles)
                else -> TitlesGrid(state, summary, wide, actions)
            }
        }
        if (!isEmpty && state.dialog == null && state.picker == null) {
            ExtendedFab(
                "Add titles", Icons.Filled.Add, actions.onAddTitles,
                Modifier.align(Alignment.BottomEnd).padding(end = layout.gutter, bottom = fabBottomPadding(state.message != null)),
            )
        }
        state.message?.let { message ->
            MessageBar(message, actions.onUndo, Modifier.align(Alignment.BottomCenter).padding(horizontal = layout.gutter).padding(bottom = Spacing.Lg))
        }
    }
    state.dialog?.let { dialog ->
        when (dialog.mode) {
            DialogMode.DELETE -> DeleteCollectionDialog(dialog, actions.onConfirmDialog, actions.onDismissDialog)
            else -> NameDialog(
                title = "Rename collection", subtitle = null, confirmLabel = "Save", dialog = dialog,
                onNameChanged = actions.onDialogNameChanged, onConfirm = actions.onConfirmDialog, onDismiss = actions.onDismissDialog,
            )
        }
    }
    state.picker?.let { picker -> AddTitlesSheet(collection.name, picker, actions) }
}

@Composable
private fun DetailTopBar(name: String, isEmpty: Boolean, wide: Boolean, kind: TitleKind, actions: CollectionDetailActions) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = Spacing.Xs, end = layout.gutter - Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Text(
            name, style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = Spacing.Xs),
        )
        if (wide && !isEmpty) SegmentedToggle(kind, actions.onSelectKind, Modifier.width(300.dp))
        IconButton(onClick = actions.onShare, modifier = Modifier.alpha(if (isEmpty) 0.38f else 1f)) {
            Icon(Icons.Filled.Share, contentDescription = "Share collection")
        }
        DetailMenu(actions)
    }
}

@Composable
private fun DetailMenu(actions: CollectionDetailActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More actions") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = AppColors.Surface) {
            MenuItem("Rename", Icons.Filled.Edit, danger = false) { open = false; actions.onRename() }
            MenuItem("Delete", Icons.Filled.Delete, danger = true) { open = false; actions.onDelete() }
        }
    }
}

/** A collection without any title: explains itself and offers to add some. */
@Composable
private fun EmptyCollectionState(onAddTitles: () -> Unit) {
    EmptyStateColumn(
        title = "This collection is empty",
        text = "Add shows and movies you have liked or saved for later, or search for any title.",
        buttonLabel = "Add titles",
        onButton = onAddTitles,
        primary = true,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TitlesGrid(state: CollectionDetailUiState, summary: CollectionSummary, wide: Boolean, actions: CollectionDetailActions) {
    val layout = LocalLayoutSpec.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(ListCardMinWidth),
        contentPadding = PaddingValues(start = layout.gutter, end = layout.gutter, top = Spacing.Xs, bottom = FabClearance),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "info", span = { GridItemSpan(maxLineSpan) }, contentType = "info") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Text(summary.countsText, style = MaterialTheme.typography.bodyLarge, color = AppColors.OnMuted)
                if (summary.genreChips.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                        summary.genreChips.forEach { InfoChip(it, outlined = false) }
                        if (summary.moreGenres > 0) InfoChip("+${summary.moreGenres}", outlined = true)
                    }
                }
                if (!wide) SegmentedToggle(state.kind, actions.onSelectKind, Modifier.widthIn(max = 420.dp).padding(top = Spacing.Xs, bottom = Spacing.Xs))
            }
        }
        if (state.titles.isEmpty()) {
            item(key = "empty-section", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                val noun = if (state.kind == TitleKind.TV) "TV shows" else "movies"
                Column(Modifier.fillMaxWidth().padding(top = Spacing.Xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Text("No $noun in this collection", style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground, textAlign = TextAlign.Center)
                    Text(
                        "${noun.replaceFirstChar { it.uppercase() }} you add will be listed here.",
                        style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            items(state.titles, key = { it.id }, contentType = { "title" }) { title ->
                TitleCard(title, actions, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun InfoChip(text: String, outlined: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = if (outlined) AppColors.OnMuted else AppColors.OnHeroMuted,
        modifier = Modifier.clip(shape)
            .then(if (outlined) Modifier.border(BorderStroke(1.dp, AppColors.Outline), shape) else Modifier.background(AppColors.SurfaceHighest))
            .padding(horizontal = Spacing.Sm, vertical = 2.dp),
    )
}

/** One title of the collection: poster, name, facts, and a close button that takes it out of the collection. */
@Composable
private fun TitleCard(title: Title, actions: CollectionDetailActions, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(AppColors.Surface).border(BorderStroke(1.dp, AppColors.Outline), shape)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = Spacing.Xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { actions.onOpenTitle(title) },
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            PosterThumb(title, Modifier.width(64.dp).heightIn(min = 96.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title.name, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = metaLine(title)
                if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            }
        }
        IconButton(
            onClick = { actions.onRemove(title.id) },
            modifier = Modifier.size(40.dp).semantics { contentDescription = "Remove ${title.name} from collection" },
        ) { Icon(Icons.Filled.Close, contentDescription = null, tint = AppColors.OnMuted) }
    }
}

// ---- Add titles picker ----

/** The picker as a sheet: search, filter chips, tick rows and a confirm button that states the count. */
@Composable
private fun AddTitlesSheet(collectionName: String, picker: PickerUi, actions: CollectionDetailActions) {
    SheetFrame(onDismiss = actions.onClosePicker, fillsHeight = true) {
        SheetHeader("Add to $collectionName", actions.onClosePicker)
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Spacing.Lg), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            SearchField(picker.query, actions.onPickerQuery)
            FilterChips(picker.filter, actions.onPickerFilter)
            if (picker.rows.isEmpty()) {
                Text(
                    if (picker.query.isBlank()) "Nothing saved yet. Like a title or add one to Watch later first." else "No saved title matches your search.",
                    style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, modifier = Modifier.padding(vertical = Spacing.Lg),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceVariant)) {
                    columnItems(picker.rows, key = { it.title.id }, contentType = { "picker-row" }) { row ->
                        PickerRowItem(row, ticked = row.title.id in picker.tickedIds) { actions.onPickerToggle(row.title.id) }
                    }
                }
            }
        }
        SheetFooter {
            ExchangeButton(
                picker.confirmLabel, actions.onPickerConfirm, Modifier.fillMaxWidth(),
                style = if (picker.tickedCount > 0) ButtonStyle.PRIMARY else ButtonStyle.DISABLED,
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(AppColors.SurfaceVariant).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppColors.OnBackground),
            cursorBrush = SolidColor(AppColors.Accent),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Search titles" },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search saved titles", style = MaterialTheme.typography.bodyLarge, color = AppColors.OnMuted)
                    inner()
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(selected: PickerFilter, onSelect: (PickerFilter) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        PickerFilter.entries.forEach { filter ->
            val on = filter == selected
            val shape = RoundedCornerShape(8.dp)
            Box(
                Modifier.heightIn(min = 48.dp).selectable(selected = on, role = Role.RadioButton) { onSelect(filter) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    filter.label, style = MaterialTheme.typography.labelLarge, color = if (on) AppColors.OnBackground else AppColors.OnMuted,
                    modifier = Modifier.clip(shape)
                        .background(if (on) AppColors.AccentTile else androidx.compose.ui.graphics.Color.Transparent)
                        .border(BorderStroke(1.dp, if (on) AppColors.Accent else AppColors.Outline), shape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** One saved title: small poster, name, facts, tick box. A title that is already inside is dimmed and labelled. */
@Composable
private fun PickerRowItem(row: PickerRow, ticked: Boolean, onToggle: () -> Unit) {
    val title = row.title
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .alpha(if (row.alreadyInside) 0.55f else 1f)
            .then(if (row.alreadyInside) Modifier else Modifier.toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onToggle() }))
            .padding(start = Spacing.Sm, end = Spacing.Md, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterThumb(title, Modifier.size(width = 32.dp, height = 48.dp).clip(RoundedCornerShape(6.dp)))
        Column(Modifier.weight(1f)) {
            Text(
                title.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val kind = if (title.kind == TitleKind.TV) "TV" else "Movie"
            Text(kind + (title.year?.let { " - $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            if (row.alreadyInside) Text("In this collection", style = MaterialTheme.typography.labelSmall, color = AppColors.AccentSecondary)
        }
        TickBox(ticked || row.alreadyInside)
    }
}
