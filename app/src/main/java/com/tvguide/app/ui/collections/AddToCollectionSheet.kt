package com.tvguide.app.ui.collections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.collections.CollectionNameRules
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.exchange.ButtonStyle
import com.tvguide.app.ui.exchange.ExchangeButton
import com.tvguide.app.ui.exchange.SheetFooter
import com.tvguide.app.ui.exchange.SheetFrame
import com.tvguide.app.ui.exchange.SheetHeader
import com.tvguide.app.ui.exchange.TickBox
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * The "Add to collection" button of the detail screen: an outline pill with the collections icon. Once the title is in a
 * collection it is filled with the accent tile colour and says where ("In <name>" / "In N collections").
 */
@Composable
fun AddToCollectionButton(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(Sizes.ActionButtonHeight)
            .border(BorderStroke(1.dp, if (active) AppColors.Accent else AppColors.Outline), PillShape),
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) AppColors.AccentTile else AppColors.SurfaceVariant,
            contentColor = AppColors.OnBackground,
        ),
    ) {
        Icon(CollectionsIcon, contentDescription = null, tint = if (active) AppColors.Accent else AppColors.OnBackground, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Spacing.Sm))
    }
}

/**
 * The sheet that opens from the button: "New collection" and one tick row per collection. Every tap applies at once, so
 * there is no save step; Done only closes. The "New collection" name dialog (text kept over rotation) puts the title
 * into the new collection. Messages go to the app's [snackbarHost].
 */
@Composable
fun AddToCollectionSheet(
    title: Title,
    state: AddToCollectionUiState,
    viewModel: AddToCollectionViewModel,
    snackbarHost: SnackbarHostState,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // null = the name dialog is closed; kept over rotation like the other dialogs.
    var newName by rememberSaveable { mutableStateOf<String?>(null) }
    // True while the new collection is being saved (see the name check below).
    var creating by remember { mutableStateOf(false) }

    /** Shows [message] in the app's snackbar, replacing the one that is showing. */
    fun say(message: String) {
        scope.launch {
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
        }
    }

    SheetFrame(onDismiss = onClose, fillsHeight = false) {
        SheetHeader("Add to collection", onClose)
        Column(
            Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            NewCollectionRow { newName = "" }
            if (state.rows.isEmpty()) {
                Text(
                    "You have no collections yet. Create one and \"${title.name}\" goes straight into it.",
                    style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, modifier = Modifier.padding(vertical = Spacing.Sm),
                )
            }
            state.rows.forEach { row ->
                CollectionTickRow(row) { scope.launch { viewModel.toggle(row.collection.id, title)?.let(::say) } }
            }
        }
        SheetFooter { ExchangeButton("Done", onClose, Modifier.fillMaxWidth(), style = ButtonStyle.PRIMARY) }
    }

    newName?.let { typed ->
        val collections = state.rows.map { it.collection }
        // While creating, the new collection already appears in [collections]; checking against it would flash a
        // "name already used" error before the dialog closes.
        val problem = if (creating) null else CollectionNameRules.check(typed, collections)
        val existing = if (creating) null else collections.firstOrNull { it.name.equals(CollectionNameRules.clean(typed), ignoreCase = true) }?.name
        NameDialog(
            title = "New collection",
            subtitle = "\"${title.name}\" will be added to it.",
            confirmLabel = "Create",
            dialog = DialogUi(DialogMode.CREATE, null, typed, problem, existing),
            onNameChanged = { newName = it },
            onConfirm = {
                if (creating) return@NameDialog // a second tap while saving
                creating = true
                scope.launch {
                    val result = viewModel.createWithTitle(typed, title)
                    creating = false
                    if (result is CollectionResult.Saved) {
                        newName = null
                        say(CollectionText.addedTo(result.collection.name))
                    }
                }
            },
            onDismiss = { newName = null },
        )
    }
}

@Composable
private fun NewCollectionRow(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape)
            .drawBehind { drawDashedOutline(AppColors.Accent, 16.dp) }
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = AppColors.Accent)
        Text("New collection", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
    }
}

/** Draws a 1.5dp dashed outline in [color] around the whole area with rounded corners of [corner]. */
private fun DrawScope.drawDashedOutline(color: Color, corner: Dp) {
    val stroke = 1.5.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(corner.toPx()),
        style = Stroke(width = stroke, pathEffect = dash),
    )
}

@Composable
private fun CollectionTickRow(row: CollectionRowState, onToggle: () -> Unit) {
    val summary = CollectionSummary.of(row.collection)
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(AppColors.SurfaceVariant)
            .toggleable(value = row.containsTitle, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniThumb(summary.mosaicTitles.firstOrNull())
        Column(Modifier.weight(1f)) {
            Text(
                row.collection.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = AppColors.OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(summary.countsText, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        TickBox(row.containsTitle)
    }
}

/** 36dp square: the first poster of the collection, or the folder-like icon when it is empty. */
@Composable
private fun MiniThumb(title: Title?) {
    val shape = RoundedCornerShape(8.dp)
    if (title == null) {
        androidx.compose.foundation.layout.Box(Modifier.size(36.dp).clip(shape).background(AppColors.SurfaceHighest), contentAlignment = Alignment.Center) {
            Icon(CollectionsIcon, contentDescription = null, tint = AppColors.OnMuted, modifier = Modifier.size(18.dp))
        }
    } else {
        PosterThumb(title, Modifier.size(36.dp).clip(shape))
    }
}
