package com.tvguide.app.ui.exchange

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.graphicsLayer
import com.tvguide.app.domain.exchange.CollectionImportResult
import com.tvguide.app.domain.exchange.ImportMode
import com.tvguide.app.ui.collections.CollectionsIcon
import com.tvguide.app.domain.exchange.ImportSession
import com.tvguide.app.domain.exchange.ListPreview
import com.tvguide.app.domain.exchange.TransferList
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.components.fallbackGradient
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing
import java.time.Clock

/** How the Import sheet is shown, chosen from the window: bottom sheet (phone portrait), dialog (tablet), full screen (phone landscape). */
private enum class SheetKind { BOTTOM, DIALOG, FULL }

@Composable
private fun currentSheetKind(): SheetKind {
    val layout = LocalLayoutSpec.current
    return when {
        layout.isShort -> SheetKind.FULL
        layout.useNavRail -> SheetKind.DIALOG
        else -> SheetKind.BOTTOM
    }
}

/**
 * The Import sheet in all its states: review, problem with the file, and result. Draws nothing while [import] is
 * [ImportUi.None].
 */
@Composable
fun ImportOverlay(
    import: ImportUi,
    onChooseFile: () -> Unit,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    onUndo: () -> Unit,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: (TransferList) -> Unit,
    onToggleCollectionExpanded: (String) -> Unit,
) {
    if (import is ImportUi.None) return
    // One frame for all states, so the sheet stays open while its content changes (review, then result).
    SheetFrame(onClose, fillsHeight = import is ImportUi.Review) {
        when (import) {
            ImportUi.None -> Unit
            is ImportUi.Review -> {
                SheetHeader("Import", onClose)
                ReviewBody(import, onUpdateSession, onToggleExpanded, onToggleCollectionExpanded, Modifier.weight(1f))
                ReviewFooter(import.session, onConfirm)
            }
            is ImportUi.Problem -> {
                SheetHeader("Import", onClose)
                ProblemBody(import.problem)
                SheetFooter {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                        ExchangeButton("Close", onClose, Modifier.weight(1f), style = ButtonStyle.SECONDARY)
                        if (import.problem != ImportProblem.EMPTY) ExchangeButton("Choose another file", onChooseFile, Modifier.weight(1f))
                    }
                }
            }
            is ImportUi.Result -> {
                ResultBody(import.lines, import.collections)
                SheetFooter {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                        ExchangeButton("Undo import", onUndo, Modifier.weight(1f), style = ButtonStyle.SECONDARY)
                        ExchangeButton("Done", onClose, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * The container of the sheet. [fillsHeight] makes it as tall as the design allows (92% as a bottom sheet, 86-88% as a
 * dialog) because the list of titles scrolls inside; otherwise it is only as tall as its content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetFrame(onDismiss: () -> Unit, fillsHeight: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val layout = LocalLayoutSpec.current
    when (currentSheetKind()) {
        SheetKind.BOTTOM -> ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AppColors.Surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(if (fillsHeight) Modifier.fillMaxHeight(0.92f) else Modifier, content = content)
        }
        SheetKind.DIALOG -> Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val heightFraction = if (layout.isExpanded) 0.86f else 0.88f
                Column(
                    Modifier
                        .widthIn(max = 660.dp)
                        .fillMaxWidth(0.92f)
                        .then(if (fillsHeight) Modifier.fillMaxHeight(heightFraction) else Modifier.heightIn(max = maxHeight * 0.9f))
                        .clip(RoundedCornerShape(28.dp))
                        .background(AppColors.Surface),
                    content = content,
                )
            }
        }
        SheetKind.FULL -> Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            // Top and side insets (status bar, cutout) are applied here once; the footer adds the bottom inset itself.
            Column(
                Modifier.fillMaxSize().background(AppColors.Surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                content = content,
            )
        }
    }
}

@Composable
internal fun SheetHeader(title: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = Spacing.Sm, top = Spacing.Sm, bottom = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Close" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Close, contentDescription = null, tint = AppColors.OnMuted) }
    }
}

/** Bottom strip of a sheet: a divider line and room for the summary and buttons. */
@Composable
internal fun SheetFooter(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(AppColors.Surface)) {
        Box(Modifier.fillMaxWidth().size(1.dp).background(AppColors.Outline))
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Md, bottom = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            content = content,
        )
    }
}

// ---- review ----

@Composable
private fun ReviewBody(
    review: ImportUi.Review,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: (TransferList) -> Unit,
    onToggleCollectionExpanded: (String) -> Unit,
    modifier: Modifier,
) {
    val clock = Clock.systemDefaultZone()
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        FileRow(review.fileName, ExchangeText.fileDetails(review.exportedAt, review.file.titleCount, clock.zone))
        Text("Switch off anything you do not want. For the rest choose Merge or Replace.", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
        ImportSectionLabel("Lists")
        TransferList.entries.forEach { list ->
            val preview = review.session.preview.lists.firstOrNull { it.list == list }
            if (preview == null) {
                EmptyListCard(list)
            } else {
                ListCard(preview, review.session, list in review.expanded, onUpdateSession) { onToggleExpanded(list) }
            }
        }
        if (review.session.preview.collections.isNotEmpty()) {
            ImportSectionLabel("Collections")
            CollectionsImportCard(review, onUpdateSession, onToggleCollectionExpanded)
        }
    }
}

/** Small upper-case heading in the review ("LISTS", "COLLECTIONS"). */
@Composable
internal fun ImportSectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted, modifier = Modifier.padding(top = Spacing.Xs))
}

@Composable
private fun FileRow(name: String, details: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceVariant).padding(horizontal = Spacing.Md, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FileIcon, contentDescription = null, tint = AppColors.AccentSecondary)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
            Text(details, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
}

internal val ListCardShape = RoundedCornerShape(20.dp)

/** A list that has no titles in the file: shown dimmed, switched off, so the user sees why it cannot be chosen. */
@Composable
private fun EmptyListCard(list: TransferList) {
    Row(
        Modifier.fillMaxWidth().clip(ListCardShape).background(AppColors.Background).border(BorderStroke(1.dp, AppColors.Outline), ListCardShape)
            .semantics { disabled() }
            .padding(horizontal = 14.dp, vertical = Spacing.Md).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListTitleBlock(list.displayName, "Empty in this file", Modifier.weight(1f), dimmed = true)
        SwitchTrack(on = false)
    }
}

@Composable
internal fun ListTitleBlock(name: String, subtitle: String, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Column(modifier) {
        Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (dimmed) AppColors.OnMuted else AppColors.OnBackground)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
    }
}

/** One list of the file: switch, Merge | Replace and what each would do. */
@Composable
private fun ListCard(
    preview: ListPreview,
    session: ImportSession,
    expanded: Boolean,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: () -> Unit,
) {
    val list = preview.list
    val on = session.isEnabled(list)
    Column(
        Modifier.fillMaxWidth().clip(ListCardShape).background(AppColors.Background)
            .border(BorderStroke(1.dp, if (on) AppColors.ListCardOnBorder else AppColors.Outline), ListCardShape),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .toggleable(value = on, role = Role.Switch, onValueChange = { onUpdateSession { s -> s.setEnabled(list, it) } })
                .padding(horizontal = 14.dp, vertical = Spacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListTitleBlock(list.displayName, "${titlesText(preview.fileTitleCount)} in file", Modifier.weight(1f))
            SwitchTrack(on)
        }
        if (on) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                ModeSwitch(session.modeOf(list)) { mode -> onUpdateSession { s -> s.setMode(list, mode) } }
                ClashNote(list, preview.clashCount)
                when {
                    session.modeOf(list) == ImportMode.REPLACE -> ReplaceDetails(preview)
                    preview.newTitles.isEmpty() -> NoteBox(NoteTone.INFO, Icons.Filled.Info) {
                        Text("Nothing new.", fontWeight = FontWeight.Bold)
                        Text("All ${preview.alreadyHaveCount} titles are already in your ${list.displayName}. Nothing will be added.")
                    }
                    else -> MergeDetails(preview, session, expanded, onUpdateSession, onToggleExpanded)
                }
            }
        }
    }
}

/** Amber note: titles that move between Liked and Disliked because a title cannot be both. */
@Composable
private fun ClashNote(list: TransferList, clashCount: Int) {
    if (clashCount == 0) return
    val text = when (list) {
        TransferList.LIKED -> "${titlesText(clashCount)} in the file ${if (clashCount == 1) "is" else "are"} Disliked on this phone. ${if (clashCount == 1) "It" else "They"} will be Liked instead (a title cannot be both)."
        TransferList.DISLIKED -> "$clashCount of these ${if (clashCount == 1) "is" else "are"} in your Liked list. ${if (clashCount == 1) "It" else "They"} will be removed from Liked (a title cannot be both)."
        TransferList.WATCH_LATER -> return
    }
    NoteBox(NoteTone.WARNING, Icons.Filled.Warning) { Text(text) }
}

/** The Merge | Replace choice. Replace is amber because it can remove titles. */
@Composable
internal fun ModeSwitch(mode: ImportMode, onSelect: (ImportMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppColors.SurfaceVariant).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModeButton("Merge", mode == ImportMode.MERGE, AppColors.Accent, AppColors.OnAccent, Modifier.weight(1f)) { onSelect(ImportMode.MERGE) }
        ModeButton("Replace", mode == ImportMode.REPLACE, AppColors.NewEpisode, AppColors.OnWarning, Modifier.weight(1f)) { onSelect(ImportMode.REPLACE) }
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, selectedFill: Color, selectedText: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
            .background(if (selected) selectedFill else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = selectedText, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), color = if (selected) selectedText else AppColors.OnMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplaceDetails(preview: ListPreview) {
    Text("Your ${preview.list.displayName} list becomes exactly the list in the file.", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        DeltaChip("${titlesText(preview.removedTitles.size)} removed", AppColors.DangerContainer, AppColors.DangerText)
        DeltaChip("${titlesText(preview.alreadyHaveCount)} kept", AppColors.SurfaceVariant, AppColors.OnMuted)
        DeltaChip("${preview.newTitles.size} added", AppColors.SuccessContainer, AppColors.Success)
    }
    if (preview.removedTitles.isNotEmpty()) {
        NoteBox(NoteTone.WARNING, Icons.Filled.Warning) {
            Text("${titlesText(preview.removedTitles.size)} you have now but that are not in the file will be removed from ${preview.list.displayName}. You can undo this right after.")
        }
    }
}

@Composable
internal fun DeltaChip(text: String, fill: Color, textColor: Color) {
    Box(Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(16.dp)).background(fill).padding(horizontal = Spacing.Md), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = textColor)
    }
}

@Composable
private fun MergeDetails(
    preview: ListPreview,
    session: ImportSession,
    expanded: Boolean,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: () -> Unit,
) {
    val list = preview.list
    val total = preview.newTitles.size
    val selected = session.tickedCount(list)
    Text("Only titles you do not have yet are added. Nothing is removed.", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$selected of $total selected", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onToggleExpanded)
                .semantics { contentDescription = if (expanded) "Hide titles" else "Show titles" },
            contentAlignment = Alignment.Center,
        ) { Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = AppColors.OnMuted) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ExchangeButton("Select all", { onUpdateSession { it.selectAll(list) } }, Modifier.weight(1f), style = ButtonStyle.SECONDARY, compact = true, dimmed = selected == total)
        ExchangeButton("Select none", { onUpdateSession { it.selectNone(list) } }, Modifier.weight(1f), style = ButtonStyle.SECONDARY, compact = true, dimmed = selected == 0)
    }
    if (expanded) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceVariant)) {
            preview.newTitles.forEach { title ->
                TitleRow(title, session.isTicked(list, title.id)) { onUpdateSession { it.toggleTitle(list, title.id) } }
            }
        }
    }
}

/** One new title: small poster, name, "TV - 2022", tick box. Unticked titles are dimmed. */
@Composable
internal fun TitleRow(title: Title, ticked: Boolean, onToggle: () -> Unit) {
    val dim = if (ticked) 1f else 0.5f
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(start = Spacing.Sm, end = Spacing.Md, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 32.dp, height = 48.dp).clip(RoundedCornerShape(6.dp)).background(fallbackGradient(title.name)).alpha(dim)) {
            if (title.imageUrl != null) AsyncImage(title.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            Text(
                title.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = AppColors.OnBackground.copy(alpha = dim), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(titleFacts(title), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        TickBox(ticked)
    }
}

/** "TV - 2022" or "Movie - 2023" (just the kind when the year is unknown). */
private fun titleFacts(title: Title): String {
    val kind = if (title.kind == TitleKind.TV) "TV" else "Movie"
    return title.year?.let { "$kind - $it" } ?: kind
}

/** Summary line and the one confirm button; the button says what will happen. */
@Composable
private fun ReviewFooter(session: ImportSession, onConfirm: () -> Unit) {
    val enabledItems = session.preview.lists.count { session.isEnabled(it.list) } +
        session.preview.collections.count { session.isCollectionEnabled(it.name) }
    val add = session.addCount
    val remove = session.removeCount
    val created = session.createdCount
    val summary: String?
    val label: String
    var style = ButtonStyle.PRIMARY
    when {
        enabledItems == 0 -> {
            summary = null
            label = "Choose at least one item"
            style = ButtonStyle.DISABLED
        }
        add == 0 && remove == 0 -> {
            summary = if (session.preview.nothingNew) "Every title in this file is already on this phone." else "No titles selected."
            label = "Nothing to import"
            style = ButtonStyle.DISABLED
        }
        else -> {
            val parts = listOfNotNull(
                if (add > 0) "add ${titlesText(add)}" else null,
                if (remove > 0) "remove ${titlesText(remove)}" else null,
                if (created > 0) "create $created ${if (created == 1) "collection" else "collections"}" else null,
            )
            summary = "This will ${joinWithAnd(parts)}."
            label = if (remove > 0) "Import and remove $remove" else "Import ${titlesText(add)}"
            if (remove > 0) style = ButtonStyle.WARNING
        }
    }
    SheetFooter {
        if (summary != null) {
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        ExchangeButton(label, onConfirm, Modifier.fillMaxWidth(), style = style)
    }
}

/** "a", "a and b", "a, b and c". */
private fun joinWithAnd(parts: List<String>): String =
    if (parts.size <= 1) parts.joinToString("") else parts.dropLast(1).joinToString(", ") + " and " + parts.last()

// ---- problem and result ----

@Composable
private fun ProblemBody(problem: ImportProblem) {
    when (problem) {
        ImportProblem.INVALID -> BigState(
            CircleTone.DANGER, Icons.Filled.Warning, "This is not a TV Guide lists file",
            "The file could not be read. Ask your friend to export again from TV Guide, then choose the new file.",
        )
        ImportProblem.NEWER_VERSION -> BigState(
            CircleTone.WARNING, Icons.Filled.Warning, "This file is from a newer version",
            "It was made by a newer version of TV Guide. Update the app, then open the file again. Your lists are unchanged.",
        )
        ImportProblem.EMPTY -> BigState(
            CircleTone.NEUTRAL, Icons.Filled.Info, "This file has no titles",
            "The lists in this file are empty, so there is nothing to import.",
        )
    }
}

@Composable
private fun ResultBody(lines: List<ResultLine>, collections: List<CollectionImportResult>) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        BigState(CircleTone.SUCCESS, Icons.Filled.Check, "Import complete", "Your lists and collections are updated. Liked shows will get new-episode alerts.")
        lines.forEach { ResultRow(it) }
        if (collections.isNotEmpty()) {
            val created = collections.count { it.created }
            val summary = "${collections.size} ${if (collections.size == 1) "collection" else "collections"} imported" +
                if (created > 0) ", $created created" else ""
            ResultRow(CollectionsIcon, "Collections", summary)
            collections.forEach { result ->
                val text = when {
                    result.created -> "Created with ${titlesText(result.added)}"
                    result.removed > 0 -> "Replaced: ${titlesText(result.removed)} removed, ${result.added} added"
                    else -> "${titlesText(result.added)} added"
                }
                ResultRow(CollectionsIcon, result.name, text, Modifier.padding(start = Spacing.Lg))
            }
        }
    }
}

@Composable
private fun ResultRow(line: ResultLine) {
    val text = when (line.mode) {
        ImportMode.MERGE -> "${titlesText(line.added)} added"
        ImportMode.REPLACE -> "Replaced: ${titlesText(line.removed)} removed, ${line.added} added"
    }
    val icon: ImageVector = if (line.list == TransferList.WATCH_LATER) BookmarkFilled else Icons.Filled.ThumbUp
    ResultRow(icon, line.list.displayName, text, iconModifier = if (line.list == TransferList.DISLIKED) Modifier.graphicsLayer { scaleY = -1f } else Modifier)
}

@Composable
private fun ResultRow(icon: ImageVector, name: String, text: String, modifier: Modifier = Modifier, iconModifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppColors.SurfaceVariant).padding(Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AppColors.OnBackground, modifier = iconModifier.size(22.dp))
        Column {
            Text(
                name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
        }
    }
}
