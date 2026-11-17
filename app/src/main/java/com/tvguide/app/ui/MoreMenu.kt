package com.tvguide.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.tvguide.app.ui.calendar.CalendarPlusIcon
import com.tvguide.app.ui.collections.CollectionsIcon
import com.tvguide.app.ui.exchange.IconTile
import com.tvguide.app.ui.exchange.SwapIcon
import com.tvguide.app.ui.settings.SettingsIcon
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing

/** Width of the navigation rail plus a small gap: the More popup opens just to its right. */
private val RailClearance = 88.dp

/**
 * The "More" menu: a bottom sheet next to the bottom bar, or a small popup beside the rail ([asPopup]).
 * Entries: "Disliked" (first, only while [dislikedCount] is above 0, with the count as subtitle), "Collections"
 * (subtitle with [collectionCount]), "Export and import" and "Settings" (always last).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreMenu(
    asPopup: Boolean,
    dislikedCount: Int,
    collectionCount: Int,
    onDismiss: () -> Unit,
    onOpenDisliked: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenExportImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReleaseCalendar: () -> Unit = {},
) {
    if (asPopup) {
        val bottomGap = with(LocalDensity.current) { 12.dp.roundToPx() }
        val leftClearance = with(LocalDensity.current) { RailClearance.roundToPx() }
        Popup(
            alignment = Alignment.BottomStart,
            offset = IntOffset(leftClearance, -bottomGap),
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.width(300.dp).clip(shape).background(AppColors.Surface).border(BorderStroke(1.dp, AppColors.Outline), shape),
            ) {
                MoreHeading(small = true)
                Column(Modifier.padding(Spacing.Sm)) { MoreItems(dislikedCount, collectionCount, onOpenDisliked, onOpenCollections, onOpenReleaseCalendar, onOpenExportImport, onOpenSettings) }
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AppColors.Surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            MoreHeading(small = false)
            Column(Modifier.navigationBarsPadding().padding(start = Spacing.Sm, end = Spacing.Sm, bottom = Spacing.Lg)) { MoreItems(dislikedCount, collectionCount, onOpenDisliked, onOpenCollections, onOpenReleaseCalendar, onOpenExportImport, onOpenSettings) }
        }
    }
}

@Composable
private fun MoreHeading(small: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "More",
            style = if (small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = AppColors.OnBackground,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = if (small) Spacing.Sm else Spacing.Md),
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Outline))
    }
}

@Composable
private fun MoreItems(
    dislikedCount: Int,
    collectionCount: Int,
    onOpenDisliked: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenReleaseCalendar: () -> Unit,
    onOpenExportImport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (dislikedCount > 0) {
        // The core icon set has only thumb up, so the tile is flipped upside down (as on the Disliked button).
        MoreItem(
            label = "Disliked",
            onClick = onOpenDisliked,
            subtitle = titleCountText(dislikedCount),
            icon = Icons.Filled.ThumbUp,
            iconModifier = Modifier.graphicsLayer { scaleY = -1f },
        )
    }
    MoreItem(
        label = "Collections",
        onClick = onOpenCollections,
        subtitle = if (collectionCount == 0) "None yet" else if (collectionCount == 1) "1 collection" else "$collectionCount collections",
        icon = CollectionsIcon,
    )
    MoreItem("Release calendar", onOpenReleaseCalendar, subtitle = "Month view of what is coming", icon = CalendarPlusIcon)
    MoreItem("Export and import", onOpenExportImport, subtitle = "Lists and collections")
    MoreItem("Settings", onOpenSettings, subtitle = "Data, alerts, appearance", icon = SettingsIcon)
}

/** "1 title" / "6 titles". */
fun titleCountText(count: Int): String = if (count == 1) "1 title" else "$count titles"

/** One row of the More menu: icon tile, label, chevron. */
@Composable
private fun MoreItem(
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    icon: ImageVector = SwapIcon,
    iconModifier: Modifier = Modifier,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, iconModifier)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted) }
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.OnMuted)
    }
}
