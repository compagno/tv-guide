package com.tvguide.app.ui.exchange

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.exchange.CollectionPreview
import com.tvguide.app.domain.exchange.ImportMode
import com.tvguide.app.domain.exchange.ImportSession
import com.tvguide.app.domain.exchange.TickState
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Spacing

/**
 * The "Collections" part of the Import review: ONE parent card (a switch with a middle position when only some collections
 * are on, and a chevron that folds it) holding one card per collection of the file. Hierarchy: Collections >
 * collection > titles. A collection that exists here (same name, ignoring case) offers Merge | Replace; a new one is
 * created with the ticked titles.
 */
@Composable
fun CollectionsImportCard(
    review: ImportUi.Review,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: (String) -> Unit,
) {
    val session = review.session
    val collections = session.preview.collections
    var folded by rememberSaveable { mutableStateOf(false) }
    val parentState = session.collectionsState
    Column(
        Modifier.fillMaxWidth().clip(ListCardShape).background(AppColors.Surface)
            .border(BorderStroke(1.dp, if (parentState != TickState.NONE) AppColors.ListCardOnBorder else AppColors.Outline), ListCardShape),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 14.dp, end = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = 64.dp).triStateToggleable(
                    state = when (parentState) {
                        TickState.ALL -> ToggleableState.On
                        TickState.SOME -> ToggleableState.Indeterminate
                        TickState.NONE -> ToggleableState.Off
                    },
                    role = Role.Switch,
                    onClick = { onUpdateSession { it.toggleAllCollections() } },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ListTitleBlock("Collections", "${collections.size} ${if (collections.size == 1) "collection" else "collections"} in file", Modifier.weight(1f))
                SwitchTrack(on = parentState != TickState.NONE, middle = parentState == TickState.SOME)
            }
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button) { folded = !folded }
                    .semantics { contentDescription = if (folded) "Show collections" else "Hide collections" },
                contentAlignment = Alignment.Center,
            ) { Icon(if (folded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = AppColors.OnMuted) }
        }
        if (!folded) {
            Column(
                Modifier.padding(start = Spacing.Md, end = Spacing.Md, bottom = Spacing.Md).drawBehind {
                    drawLine(AppColors.Outline, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 2.dp.toPx())
                }.padding(start = Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                collections.forEach { preview ->
                    CollectionCard(preview, session, preview.name in review.expandedCollections, onUpdateSession) { onToggleExpanded(preview.name) }
                }
            }
        }
    }
}

/** One collection of the file: switch, badge, Merge | Replace (existing) and what would change. */
@Composable
private fun CollectionCard(
    preview: CollectionPreview,
    session: ImportSession,
    expanded: Boolean,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: () -> Unit,
) {
    val name = preview.name
    val on = session.isCollectionEnabled(name)
    Column(
        Modifier.fillMaxWidth().clip(ListCardShape).background(AppColors.Background)
            .border(BorderStroke(1.dp, if (on) AppColors.ListCardOnBorder else AppColors.Outline), ListCardShape),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .toggleable(value = on, role = Role.Switch, onValueChange = { onUpdateSession { s -> s.setCollectionEnabled(name, it) } })
                .padding(horizontal = 14.dp, vertical = Spacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground,
                        maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    CollectionBadge(isNew = preview.isNew)
                }
                Text("${titlesText(preview.fileTitleCount)} in file", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            }
            SwitchTrack(on)
        }
        if (on) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                if (!preview.isNew) ModeSwitch(session.collectionModeOf(name)) { mode -> onUpdateSession { s -> s.setCollectionMode(name, mode) } }
                when {
                    session.collectionModeOf(name) == ImportMode.REPLACE -> ReplaceCollectionDetails(preview)
                    preview.newTitles.isEmpty() -> NoteBox(NoteTone.INFO, Icons.Filled.Info) {
                        Text("Nothing new.", fontWeight = FontWeight.Bold)
                        Text("All ${preview.alreadyHaveCount} titles are already in \"$name\". Nothing will be added.")
                    }
                    else -> MergeCollectionDetails(preview, session, expanded, onUpdateSession, onToggleExpanded)
                }
            }
        }
    }
}

/** "On this phone" (grey) or "New" (green). */
@Composable
private fun CollectionBadge(isNew: Boolean) {
    Text(
        if (isNew) "New" else "On this phone",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = if (isNew) AppColors.Success else AppColors.OnMuted,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (isNew) AppColors.SuccessContainer else AppColors.SurfaceHighest)
            .padding(horizontal = Spacing.Sm, vertical = 2.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplaceCollectionDetails(preview: CollectionPreview) {
    Text("\"${preview.name}\" becomes exactly the collection in the file.", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        DeltaChip("${titlesText(preview.removedTitles.size)} removed", AppColors.DangerContainer, AppColors.DangerText)
        DeltaChip("${titlesText(preview.alreadyHaveCount)} kept", AppColors.SurfaceVariant, AppColors.OnMuted)
        DeltaChip("${preview.newTitles.size} added", AppColors.SuccessContainer, AppColors.Success)
    }
    if (preview.removedTitles.isNotEmpty()) {
        NoteBox(NoteTone.WARNING, Icons.Filled.Warning) {
            Text("${titlesText(preview.removedTitles.size)} you have in this collection now but that are not in the file will be removed from it. You can undo this right after.")
        }
    }
}

@Composable
private fun MergeCollectionDetails(
    preview: CollectionPreview,
    session: ImportSession,
    expanded: Boolean,
    onUpdateSession: ((ImportSession) -> ImportSession) -> Unit,
    onToggleExpanded: () -> Unit,
) {
    val name = preview.name
    val total = preview.newTitles.size
    val selected = session.collectionTickedCount(name)
    Text(
        if (preview.isNew) "Not on this phone yet. It is created with the titles you keep ticked."
        else "Only titles you do not have yet are added. Nothing is removed.",
        style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$selected of $total selected", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onToggleExpanded)
                .semantics { contentDescription = if (expanded) "Hide titles" else "Show titles" },
            contentAlignment = Alignment.Center,
        ) { Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = AppColors.OnMuted) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ExchangeButton("Select all", { onUpdateSession { it.selectAllCollectionTitles(name) } }, Modifier.weight(1f), style = ButtonStyle.SECONDARY, compact = true, dimmed = selected == total)
        ExchangeButton("Select none", { onUpdateSession { it.selectNoCollectionTitles(name) } }, Modifier.weight(1f), style = ButtonStyle.SECONDARY, compact = true, dimmed = selected == 0)
    }
    if (expanded) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceVariant)) {
            preview.newTitles.forEach { title ->
                TitleRow(title, session.isCollectionTitleTicked(name, title.id)) { onUpdateSession { it.toggleCollectionTitle(name, title.id) } }
            }
        }
    }
}
