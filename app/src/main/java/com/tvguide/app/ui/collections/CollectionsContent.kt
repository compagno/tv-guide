package com.tvguide.app.ui.collections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.collections.CollectionNameRules
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.fallbackGradient
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** What the Collections page can do. Every action has an empty default so tests can pass only what they check. */
data class CollectionsActions(
    val onOpen: (Long) -> Unit = {},
    /** The New collection button (and the empty state's Create collection button). */
    val onNew: () -> Unit = {},
    val onShare: (Long) -> Unit = {},
    val onShareAll: () -> Unit = {},
    val onSortSelected: (CollectionSort) -> Unit = {},
    val onRename: (Long) -> Unit = {},
    val onDelete: (Long) -> Unit = {},
    val onDialogNameChanged: (String) -> Unit = {},
    val onConfirmDialog: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onUndo: () -> Unit = {},
)

/** Smallest width of a collection card; the grid fits as many columns as there is room for. */
private val CollectionCardMinWidth = 340.dp

/** Room left at the end of a list so the floating button never hides the last row. */
internal val FabClearance = 96.dp

/** Height of the message bar plus a small gap: the floating button rises by this much while a message shows. */
private val MessageBarLift = 56.dp

/**
 * Bottom padding of the floating button. The message bar sits at the bottom like a normal snackbar, so while a
 * message shows the button slides up above it instead of the bar floating high above the screen's bottom edge.
 */
@Composable
internal fun fabBottomPadding(messageShowing: Boolean): Dp =
    androidx.compose.animation.core.animateDpAsState(if (messageShowing) Spacing.Lg + MessageBarLift else Spacing.Lg, label = "fab-lift").value

/**
 * The Collections page without a ViewModel (so it can be tested): title bar, count and sort chip, a grid of collection
 * cards, the New collection button, the name / delete dialogs and the message bar.
 */
@Composable
fun CollectionsContent(state: CollectionsUiState, actions: CollectionsActions, modifier: Modifier = Modifier) {
    val layout = LocalLayoutSpec.current
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            CollectionsTopBar(showShareAll = state.rows.isNotEmpty(), onShareAll = actions.onShareAll)
            when {
                !state.loaded -> Unit // nothing to say before the first read: neither "empty" nor rows
                state.rows.isEmpty() -> EmptyCollections(actions.onNew)
                else -> CollectionsGrid(state, actions)
            }
        }
        // Behind a dialog the button is covered by the scrim anyway; leaving it out keeps one "New collection" on screen.
        if (state.loaded && state.rows.isNotEmpty() && state.dialog == null) {
            NewCollectionFab(actions.onNew, Modifier.align(Alignment.BottomEnd).padding(end = layout.gutter, bottom = fabBottomPadding(state.message != null)))
        }
        state.message?.let { message ->
            MessageBar(message, actions.onUndo, Modifier.align(Alignment.BottomCenter).padding(horizontal = layout.gutter).padding(bottom = Spacing.Lg))
        }
    }
    state.dialog?.let { dialog ->
        when (dialog.mode) {
            DialogMode.DELETE -> DeleteCollectionDialog(dialog, actions.onConfirmDialog, actions.onDismissDialog)
            DialogMode.CREATE -> NameDialog(
                title = "New collection", subtitle = null, confirmLabel = "Create", dialog = dialog,
                onNameChanged = actions.onDialogNameChanged, onConfirm = actions.onConfirmDialog, onDismiss = actions.onDismissDialog,
            )
            DialogMode.RENAME -> NameDialog(
                title = "Rename collection", subtitle = null, confirmLabel = "Save", dialog = dialog,
                onNameChanged = actions.onDialogNameChanged, onConfirm = actions.onConfirmDialog, onDismiss = actions.onDismissDialog,
            )
        }
    }
}

@Composable
private fun CollectionsTopBar(showShareAll: Boolean, onShareAll: () -> Unit) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = layout.gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Collections", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground, modifier = Modifier.weight(1f))
        if (showShareAll) {
            IconButton(onClick = onShareAll) { Icon(Icons.Filled.Share, contentDescription = "Share all collections") }
        }
    }
}

@Composable
private fun CollectionsGrid(state: CollectionsUiState, actions: CollectionsActions) {
    val layout = LocalLayoutSpec.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(CollectionCardMinWidth),
        contentPadding = PaddingValues(start = layout.gutter, end = layout.gutter, top = Spacing.Xs, bottom = FabClearance),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "toolbar", span = { GridItemSpan(maxLineSpan) }, contentType = "toolbar") {
            Toolbar(state.rows.size, state.sort, actions.onSortSelected)
        }
        items(state.rows, key = { it.collection.id }, contentType = { "collection" }) { summary ->
            CollectionCard(summary, actions, Modifier.animateItem())
        }
    }
}

/** "3 collections" on the left, the sort chip on the right. */
@Composable
private fun Toolbar(count: Int, sort: CollectionSort, onSortSelected: (CollectionSort) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = Spacing.Xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$count ${if (count == 1) "collection" else "collections"}",
            style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, modifier = Modifier.weight(1f),
        )
        SortChip(sort, onSortSelected)
    }
}

/** Pill showing the current sort; tapping opens a menu with radio items. */
@Composable
private fun SortChip(sort: CollectionSort, onSortSelected: (CollectionSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(AppColors.SurfaceVariant)
                .border(BorderStroke(1.dp, AppColors.Outline), RoundedCornerShape(18.dp))
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = "Sort collections, now ${sort.label}" }
                .padding(start = 14.dp, end = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(SortIcon, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(18.dp))
            Text(sort.label, style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = AppColors.Surface) {
            Text(
                "SORT BY", style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
            CollectionSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = { RadioDot(selected = option == sort) },
                    onClick = {
                        open = false
                        onSortSelected(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun RadioDot(selected: Boolean) {
    val color = if (selected) AppColors.Accent else AppColors.CheckboxBorder
    Box(Modifier.size(20.dp).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center) {
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(AppColors.Accent))
    }
}

private val CardShape = RoundedCornerShape(20.dp)

/** One collection: mosaic, name, counts, genre chips, and the Share and overflow buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionCard(summary: CollectionSummary, actions: CollectionsActions, modifier: Modifier = Modifier) {
    val collection = summary.collection
    val isEmpty = collection.entries.isEmpty()
    Row(
        modifier.fillMaxWidth().heightIn(min = 96.dp).clip(CardShape).background(AppColors.Surface)
            .border(BorderStroke(1.dp, AppColors.Outline), CardShape)
            .padding(start = Spacing.Md, top = Spacing.Md, bottom = Spacing.Md, end = Spacing.Xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { actions.onOpen(collection.id) },
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Mosaic(summary.mosaicTitles)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(
                    collection.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = AppColors.OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(summary.countsText, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    maxLines = 2,
                ) {
                    if (summary.genreChips.isEmpty()) {
                        GenreChip("No genres yet", outlined = true)
                    } else {
                        summary.genreChips.forEach { GenreChip(it, outlined = false) }
                        if (summary.moreGenres > 0) GenreChip("+${summary.moreGenres}", outlined = true)
                    }
                }
            }
        }
        Column {
            IconButton(onClick = { actions.onShare(collection.id) }, modifier = Modifier.size(40.dp).alpha(if (isEmpty) 0.38f else 1f)) {
                Icon(Icons.Filled.Share, contentDescription = "Share ${collection.name}", tint = AppColors.OnMuted)
            }
            RowMenu(collection.name, { actions.onRename(collection.id) }, { actions.onDelete(collection.id) })
        }
    }
}

@Composable
private fun RowMenu(name: String, onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More actions for $name", tint = AppColors.OnMuted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = AppColors.Surface) {
            MenuItem("Rename", Icons.Filled.Edit, danger = false) { open = false; onRename() }
            MenuItem("Delete", Icons.Filled.Delete, danger = true) { open = false; onDelete() }
        }
    }
}

/** One entry of a collection's overflow menu; [danger] draws it in the warning colour. */
@Composable
internal fun MenuItem(label: String, icon: ImageVector, danger: Boolean, onClick: () -> Unit) {
    val tint = if (danger) AppColors.DangerText else AppColors.OnMuted
    DropdownMenuItem(
        text = { Text(label, color = if (danger) AppColors.DangerText else AppColors.OnBackground) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun GenreChip(text: String, outlined: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = if (outlined) AppColors.OnMuted else AppColors.OnHeroMuted,
        modifier = Modifier.clip(shape)
            .then(if (outlined) Modifier.border(BorderStroke(1.dp, AppColors.Outline), shape) else Modifier.background(AppColors.SurfaceHighest))
            .padding(horizontal = Spacing.Sm, vertical = 2.dp),
    )
}

/** 72dp poster mosaic (2x2, 2dp gaps); a folder-like tile when the collection is empty. */
@Composable
internal fun Mosaic(titles: List<Title>, modifier: Modifier = Modifier, size: Dp = 72.dp) {
    val shape = RoundedCornerShape(12.dp)
    if (titles.isEmpty()) {
        Box(modifier.size(size).clip(shape).background(AppColors.SurfaceVariant), contentAlignment = Alignment.Center) {
            Icon(CollectionsIcon, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(28.dp))
        }
        return
    }
    Column(modifier.size(size).clip(shape).background(Color.Black), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (row in 0..1) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (column in 0..1) {
                    val title = titles.getOrNull(row * 2 + column)
                    Box(Modifier.weight(1f).fillMaxSize().background(AppColors.SurfaceVariant)) {
                        if (title != null) PosterThumb(title, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/** A poster without text on it (the title's gradient while there is no picture). */
@Composable
internal fun PosterThumb(title: Title, modifier: Modifier = Modifier) {
    Box(modifier.background(fallbackGradient(title.name))) {
        if (title.imageUrl != null) {
            AsyncImage(title.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun NewCollectionFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFab("New collection", Icons.Filled.Add, onClick, modifier)
}

/** The 56dp accent button that floats at the bottom end of a page: "New collection", "Add titles". */
@Composable
internal fun ExtendedFab(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.height(56.dp).clip(shape).background(AppColors.Accent).clickable(role = Role.Button, onClick = onClick)
            .padding(start = Spacing.Lg, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnAccent)
    }
}

/** Nothing here yet: explains what collections are and offers to create the first one. */
@Composable
private fun EmptyCollections(onCreate: () -> Unit) {
    EmptyStateColumn(
        title = "No collections yet",
        text = "Group titles into your own collections, like \"Sunday night\" or \"Family movie night\". Add any show or movie from its detail screen.",
        buttonLabel = "Create collection",
        onButton = onCreate,
        primary = true,
    )
}

/** Big round icon, heading, text and a button: the empty states of the collection pages. */
@Composable
internal fun EmptyStateColumn(
    title: String,
    text: String,
    buttonLabel: String,
    onButton: () -> Unit,
    primary: Boolean,
    showIcon: Boolean = true,
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Spacing.Xl, vertical = Spacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md, Alignment.Top),
    ) {
        if (showIcon) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(AppColors.SurfaceVariant), contentAlignment = Alignment.Center) {
                Icon(CollectionsIcon, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(44.dp))
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp))
        Button(
            onClick = onButton,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (primary) AppColors.Accent else AppColors.SurfaceVariant,
                contentColor = if (primary) AppColors.OnAccent else AppColors.OnBackground,
            ),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = Spacing.Sm))
        }
    }
}

// ---- message bar ----

/** The short message at the bottom (like a snackbar): text and, when allowed, an Undo button. */
@Composable
internal fun MessageBar(message: UiMessage, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .background(AppColors.SurfaceHighest).padding(start = Spacing.Lg, end = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message.text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnBackground, modifier = Modifier.weight(1f).padding(vertical = Spacing.Sm))
        if (message.canUndo) {
            TextButton(onClick = onUndo) { Text("Undo", color = AppColors.Accent, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

// ---- dialogs ----

private val DialogShape = RoundedCornerShape(28.dp)

/**
 * A centred dialog card at most 360dp wide. The window is full screen (`usePlatformDefaultWidth = false`) and the
 * card sets its own width; a tap outside the card dismisses.
 */
@Composable
private fun DialogSurface(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().imePadding()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.padding(Spacing.Lg).widthIn(max = 360.dp).heightIn(max = 560.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
            ) { content() }
        }
    }
}

/** Create or rename: one outlined "Name" field with a live duplicate error and a 40 character counter. */
@Composable
internal fun NameDialog(
    title: String,
    subtitle: String?,
    confirmLabel: String,
    dialog: DialogUi,
    onNameChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val error = CollectionText.nameError(dialog.problem, dialog.existingName)
    DialogSurface(onDismiss) {
        // Scrolls when the window is short (phone landscape with the keyboard), so Create / Save are never cut off.
        Column(
            Modifier.fillMaxWidth().clip(DialogShape).background(AppColors.Surface)
                .verticalScroll(rememberScrollState()).padding(Spacing.Xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = AppColors.OnBackground)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted) }
            NameField(dialog.name, isError = error != null, onNameChanged = onNameChanged, onDone = { if (dialog.canConfirm) onConfirm() })
            // The error (left) and the counter (right) sit under the field.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = AppColors.DangerText, modifier = Modifier.weight(1f))
                Text(CollectionText.nameCounter(dialog.name), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            }
            DialogButtons(confirmLabel, enabled = dialog.canConfirm, danger = false, onConfirm = onConfirm, onDismiss = onDismiss)
        }
    }
}

/** Asks before a collection is deleted; says that the titles stay elsewhere. */
@Composable
internal fun DeleteCollectionDialog(dialog: DialogUi, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    DialogSurface(onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(DialogShape).background(AppColors.Surface).padding(Spacing.Xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(AppColors.DangerContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Delete, contentDescription = null, tint = AppColors.Danger) }
            Text("Delete \"${dialog.name}\"?", style = MaterialTheme.typography.headlineSmall, color = AppColors.OnBackground)
            Text(
                "The collection is removed. The titles in it stay in Liked, Watch later and your other collections. You can undo this right after.",
                style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted,
            )
            DialogButtons("Delete", enabled = true, danger = true, onConfirm = onConfirm, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun DialogButtons(confirmLabel: String, enabled: Boolean, danger: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.End)) {
        TextButton(onClick = onDismiss, modifier = Modifier.height(44.dp)) { Text("Cancel", color = AppColors.OnMuted, style = MaterialTheme.typography.labelLarge) }
        Button(
            onClick = onConfirm,
            enabled = enabled,
            modifier = Modifier.height(44.dp).widthIn(min = 96.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (danger) AppColors.Danger else AppColors.Accent,
                contentColor = if (danger) AppColors.OnWarning else AppColors.OnAccent,
                disabledContainerColor = AppColors.SurfaceHighest,
                disabledContentColor = AppColors.OnDisabled,
            ),
        ) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
    }
}

/** The outlined "Name" field of the mockup: a small label above the text, accent border (red on an error), 40 characters at most. */
@Composable
private fun NameField(name: String, isError: Boolean, onNameChanged: (String) -> Unit, onDone: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val accent = if (isError) AppColors.Danger else AppColors.Accent
    Column(
        Modifier.fillMaxWidth().clip(shape).background(AppColors.Background).border(BorderStroke(1.5.dp, accent), shape)
            .padding(start = 14.dp, end = 14.dp, top = Spacing.Sm, bottom = 6.dp),
    ) {
        Text("Name", style = MaterialTheme.typography.labelSmall, color = if (isError) AppColors.DangerText else AppColors.Accent)
        BasicTextField(
            value = name,
            onValueChange = { onNameChanged(it.take(CollectionNameRules.MAX_LENGTH)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppColors.OnBackground),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text("For example Sunday night", style = MaterialTheme.typography.bodyLarge, color = AppColors.OnMuted)
                    inner()
                }
            },
        )
    }
}
