package com.tvguide.app.ui.exchange

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import com.tvguide.app.ui.collections.CollectionsIcon
import com.tvguide.app.domain.exchange.TickState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.TransferList
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Clock

/**
 * The "Export and import lists" page (docs/designs/export-import): an Import card, an Export card, and the sheets
 * that open from them. [snackbarHost] is the app's shared snackbar (used for "Lists imported" with Undo).
 */
@Composable
fun ExportImportScreen(
    snackbarHost: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: ExportImportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.refresh() } // the lists may have changed since the page was last open

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onFilePicked(uri.toString())
    }
    // Some apps hand over .json files with an unusual type, so every type is offered.
    val chooseFile = { picker.launch(arrayOf("*/*")) }

    LaunchedEffect(state.fileToShare) {
        val file = state.fileToShare ?: return@LaunchedEffect
        if (openShareSheet(context, file)) viewModel.shareSheetOpened() else viewModel.shareSheetFailed()
    }
    MessageSnackbar(state.message, snackbarHost, onUndo = viewModel::undoImport, onShown = viewModel::messageShown)

    ExchangePage(
        state = state,
        onToggleList = viewModel::toggleExportList,
        onToggleCollection = viewModel::toggleExportCollection,
        onToggleAllCollections = viewModel::toggleAllExportCollections,
        onExport = viewModel::export,
        onChooseFile = chooseFile,
        modifier = modifier,
    )
    if (state.exportPhase == ExportPhase.CREATING) CreatingFileDialog()
    ImportOverlay(
        import = state.import,
        onChooseFile = chooseFile,
        onClose = viewModel::closeImport,
        onConfirm = viewModel::confirmImport,
        onUndo = viewModel::undoImport,
        onUpdateSession = viewModel::updateSession,
        onToggleExpanded = viewModel::toggleExpanded,
        onToggleCollectionExpanded = viewModel::toggleCollectionExpanded,
    )
}

/** Shows [message] in the shared snackbar for 3 seconds, with Undo when it allows it. */
@Composable
private fun MessageSnackbar(message: ExchangeMessage?, host: SnackbarHostState, onUndo: () -> Unit, onShown: () -> Unit) {
    LaunchedEffect(message) {
        val shown = message ?: return@LaunchedEffect
        val autoDismiss = launch {
            delay(Motion.SNACKBAR_MS)
            host.currentSnackbarData?.dismiss()
        }
        val result = host.showSnackbar(
            shown.text,
            actionLabel = if (shown.canUndo) "Undo" else null,
            duration = SnackbarDuration.Indefinite,
        )
        autoDismiss.cancel()
        if (result == SnackbarResult.ActionPerformed) onUndo() else onShown()
    }
}

/** Opens the Android share sheet for [file]. False when the phone has no app that can take it. */
internal fun openShareSheet(context: Context, file: ExportedFile): Boolean {
    val uri = Uri.parse(file.location)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.fileName)
        clipData = ClipData.newRawUri(file.fileName, uri) // lets the chosen app read the file
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(Intent.createChooser(send, file.fileName))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

@Composable
internal fun ExchangePage(
    state: ExportImportUiState,
    onToggleList: (TransferList) -> Unit,
    onToggleCollection: (Long) -> Unit,
    onToggleAllCollections: () -> Unit,
    onExport: () -> Unit,
    onChooseFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gutter = LocalLayoutSpec.current.gutter
    Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = gutter), contentAlignment = Alignment.CenterStart) {
            Text("Export and import", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Side by side on expanded windows and on medium ones that are tall (tablet portrait); a phone in landscape is single.
            val spec = LocalLayoutSpec.current
            val sideBySide = spec.isExpanded || (spec.useNavRail && !spec.isShort)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter).padding(bottom = Spacing.Xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                if (sideBySide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Lg), verticalAlignment = Alignment.Top) {
                        ImportCard(onChooseFile, Modifier.weight(1f))
                        ExportCard(state, onToggleList, onToggleCollection, onToggleAllCollections, onExport, Modifier.weight(1f))
                    }
                } else {
                    ImportCard(onChooseFile)
                    ExportCard(state, onToggleList, onToggleCollection, onToggleAllCollections, onExport)
                }
            }
        }
    }
}

/** The rounded card both halves of the page use. */
@Composable
private fun PageCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(AppColors.Surface).border(BorderStroke(1.dp, AppColors.Outline), shape).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) { content() }
}

@Composable
private fun CardHeader(icon: ImageVector, title: String, subtitle: String, tile: Color, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, background = tile, tint = tint)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
        }
    }
}

@Composable
private fun ImportCard(onChooseFile: () -> Unit, modifier: Modifier = Modifier) {
    PageCard(modifier) {
        CardHeader(
            FolderIcon, "Import",
            "Open a file someone sent you. You choose what to import before anything changes.",
            tile = AppColors.InfoTile, tint = AppColors.AccentSecondary,
        )
        ExchangeButton("Choose file", onChooseFile, Modifier.fillMaxWidth(), style = ButtonStyle.SECONDARY, icon = FileIcon)
    }
}

@Composable
private fun ExportCard(
    state: ExportImportUiState,
    onToggleList: (TransferList) -> Unit,
    onToggleCollection: (Long) -> Unit,
    onToggleAllCollections: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selection = state.selection
    val nothingAtAll = TransferList.entries.none { selection.canTick(it) } && state.collections.none { selection.canTickCollection(it.id) }
    val failed = state.exportPhase == ExportPhase.FAILED
    PageCard(modifier) {
        CardHeader(
            Icons.Filled.Share, "Export",
            if (nothingAtAll) "Create a file with your lists and collections." else "Everything is selected. Untick what you want to leave out.",
            tile = AppColors.AccentTile, tint = AppColors.OnAccentTile,
        )
        SectionLabel("Lists")
        TransferList.entries.forEach { list -> ExportListRow(list, selection.countOf(list), selection.isTicked(list)) { onToggleList(list) } }
        SectionLabel("Collections")
        CollectionsExportRows(state, onToggleCollection, onToggleAllCollections)
        if (failed) {
            NoteBox(NoteTone.ERROR, Icons.Filled.Warning) {
                Text("Could not create the file.", fontWeight = FontWeight.Bold)
                Text("Your lists are unchanged. Check that the phone has free storage, then try again.")
            }
        }
        if (nothingAtAll) {
            NoteBox(NoteTone.INFO, Icons.Filled.Info) {
                Text("Nothing to export yet. Like a title, add one to Watch later or create a collection first.")
            }
        }
        val enabled = selection.canExport
        val label = when {
            nothingAtAll -> "Export and share"
            !enabled -> "Select something to export"
            failed -> "Try again"
            else -> "Export and share"
        }
        if (enabled) {
            Text(
                ExchangeText.selectionSummary(selection.tickedListCount, selection.tickedCollectionIds.size),
                style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        ExchangeButton(
            label, onExport, Modifier.fillMaxWidth(),
            style = if (enabled) ButtonStyle.PRIMARY else ButtonStyle.DISABLED,
            icon = if (enabled) Icons.Filled.Share else null,
        )
        ExportFootnote(state, enabled)
    }
}

/** Small upper-case heading inside the Export card ("LISTS", "COLLECTIONS"). */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted,
        modifier = Modifier.padding(top = Spacing.Xs),
    )
}

/**
 * The single "Collections" parent row (empty, dash or tick) with one nested row per collection below it. Empty
 * collections are greyed and cannot be ticked.
 */
@Composable
private fun CollectionsExportRows(state: ExportImportUiState, onToggleCollection: (Long) -> Unit, onToggleAll: () -> Unit) {
    val selection = state.selection
    if (state.collections.isEmpty()) {
        ExportInfoRow(CollectionsIcon, "No collections yet", "Create them from the More menu")
        return
    }
    val tickable = state.collections.filter { selection.canTickCollection(it.id) }
    val shape = RoundedCornerShape(12.dp)
    val parentState = selection.collectionsState
    val canTickParent = tickable.isNotEmpty()
    Row(
        Modifier.fillMaxWidth().clip(shape).background(AppColors.SurfaceVariant).alpha(if (canTickParent) 1f else 0.6f)
            .then(
                if (canTickParent) {
                    Modifier.triStateToggleable(
                        state = when (parentState) {
                            TickState.ALL -> ToggleableState.On
                            TickState.SOME -> ToggleableState.Indeterminate
                            TickState.NONE -> ToggleableState.Off
                        },
                        role = Role.Checkbox,
                        onClick = onToggleAll,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Spacing.Md, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CollectionsIcon, contentDescription = null, tint = AppColors.OnBackground, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Collections", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
            val ticked = tickable.count { selection.isCollectionTicked(it.id) }
            Text(
                if (canTickParent) ExchangeText.collectionsParentSubtitle(ticked, tickable.size) else "Empty - nothing to export",
                style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
            )
        }
        if (canTickParent) TriStateTickBox(parentState)
    }
    // The children sit under the parent behind a thin guide line, 16dp in.
    Column(
        Modifier.padding(start = Spacing.Lg).drawBehind {
            drawLine(
                color = AppColors.Outline, start = androidx.compose.ui.geometry.Offset(0f, 0f),
                end = androidx.compose.ui.geometry.Offset(0f, size.height), strokeWidth = 2.dp.toPx(),
            )
        }.padding(start = Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        state.collections.forEach { collection ->
            val count = collection.entries.size
            val canTick = selection.canTickCollection(collection.id)
            ExportRow(
                icon = CollectionsIcon, name = collection.name,
                subtitle = if (canTick) titlesText(count) else "Empty - nothing to export",
                canTick = canTick, ticked = selection.isCollectionTicked(collection.id),
            ) { onToggleCollection(collection.id) }
        }
    }
}

/** A grey row without a tick box that only explains (no collections yet). */
@Composable
private fun ExportInfoRow(icon: ImageVector, name: String, subtitle: String) {
    ExportRow(icon, name, subtitle, canTick = false, ticked = false, showBox = false) {}
}

/** "Last export: ..." when there was one, otherwise a hint that nothing is sent before the user picks an app. */
@Composable
private fun ExportFootnote(state: ExportImportUiState, canExport: Boolean) {
    val last = state.lastExport
    val zoneClock = Clock.systemDefaultZone()
    when {
        last != null -> Footnote(Icons.Filled.Check, ExchangeText.lastExport(last, zoneClock.instant(), zoneClock.zone))
        canExport -> Footnote(Icons.Filled.Info, "Opens the Android share sheet. Nothing is sent until you pick an app.")
    }
}

@Composable
private fun Footnote(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
    }
}

/** One list on the Export card: icon, name, number of titles, tick box. An empty list is dimmed and cannot be ticked. */
@Composable
private fun ExportListRow(list: TransferList, count: Int, ticked: Boolean, onToggle: () -> Unit) {
    val icon: ImageVector = when (list) {
        TransferList.LIKED -> Icons.Filled.ThumbUp
        TransferList.WATCH_LATER -> BookmarkFilled
        TransferList.DISLIKED -> Icons.Filled.ThumbUp
    }
    ExportRow(
        icon = icon, name = list.displayName,
        subtitle = if (count > 0) titlesText(count) else "Empty - nothing to export",
        canTick = count > 0, ticked = ticked,
        iconModifier = if (list == TransferList.DISLIKED) Modifier.graphicsLayer { scaleY = -1f } else Modifier, // thumb down
        onToggle = onToggle,
    )
}

/** The grey row both lists and collections use: icon, name, subtitle and a tick box (when it can be ticked). */
@Composable
private fun ExportRow(
    icon: ImageVector,
    name: String,
    subtitle: String,
    canTick: Boolean,
    ticked: Boolean,
    iconModifier: Modifier = Modifier,
    showBox: Boolean = true,
    onToggle: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AppColors.SurfaceVariant)
            .alpha(if (canTick || !showBox) 1f else 0.6f)
            .then(if (canTick) Modifier.toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onToggle() }) else Modifier)
            .padding(horizontal = Spacing.Md, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AppColors.OnBackground, modifier = iconModifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        if (canTick) TickBox(ticked)
    }
}

/** The small "Creating file..." dialog shown while the file is written. */
@Composable
private fun CreatingFileDialog() {
    Dialog(onDismissRequest = {}) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AppColors.Surface)) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = AppColors.Accent, trackColor = AppColors.SurfaceHighest)
            Column(
                Modifier.fillMaxWidth().padding(Spacing.Xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            ) {
                Text("Creating file...", style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
                Text("Collecting your lists", style = MaterialTheme.typography.bodyLarge, color = AppColors.OnMuted)
            }
        }
    }
}
