package com.tvguide.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.notify.AlertSchedule
import com.tvguide.app.domain.notify.AlertTimeText
import com.tvguide.app.ui.components.showBrief
import com.tvguide.app.ui.exchange.IconTile
import com.tvguide.app.ui.exchange.SwitchTrack
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Corner radius of a settings group card. */
private val GroupCornerRadius = 16.dp

/** The theme summary may use this many lines before it is cut with an ellipsis. */
private const val SUMMARY_MAX_LINES = 2

/** The widest the settings list gets, so rows stay readable on tablets. */
private val MaxContentWidth = 640.dp

/** The gear icon of the Settings row in the More menu. */
val SettingsIcon: ImageVector get() = Icons.Filled.Settings

/** The Settings page with its ViewModel; [onBack] is the arrow in the top bar. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    snackbarHost: SnackbarHostState,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val is24Hour = DateFormat.is24HourFormat(context) // the phone's clock setting decides 24 h or AM/PM
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val nextAlertDay = AlertSchedule.nextAlertDay(Instant.now(), ZoneId.systemDefault(), state.notificationTime)
    SettingsContent(
        state = state,
        versionName = appVersionName(context),
        notificationTimeText = AlertTimeText.clock(state.notificationTime, is24Hour),
        nextAlertText = AlertTimeText.nextAlert(nextAlertDay, state.notificationTime, is24Hour),
        onUseMobileDataChange = viewModel::setUseMobileData,
        onAutoHideBottomBarChange = viewModel::setAutoHideBottomBar,
        onOpenNotificationSettings = { openNotificationSettings(context) },
        onPickNotificationTime = { pickerOpen = true },
        onOpenAppearance = onOpenAppearance,
        onBack = onBack,
    )
    if (pickerOpen) {
        NotificationTimeDialog(
            initial = state.notificationTime,
            is24Hour = is24Hour,
            onConfirm = { time ->
                pickerOpen = false
                viewModel.setNotificationTime(time)
                scope.launch { snackbarHost.showBrief(AlertTimeText.confirmation(time, is24Hour)) }
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

/**
 * The Settings page body (design docs/designs/settings-and-nav): top bar with back arrow, then grouped rows. Each switch
 * row is one toggleable element (role Switch); changes apply at once.
 */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    versionName: String,
    notificationTimeText: String,
    nextAlertText: String,
    onUseMobileDataChange: (Boolean) -> Unit,
    onAutoHideBottomBarChange: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onPickNotificationTime: () -> Unit,
    onOpenAppearance: () -> Unit,
    onBack: () -> Unit,
) {
    val gutter = LocalLayoutSpec.current.gutter
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = "Settings", subtitle = "Changes apply at once", onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter, vertical = Spacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                SettingsGroup("Data") {
                    SwitchRow(
                        label = "Always use mobile data when Wi-Fi is unavailable",
                        subtitle = "Scans, search and details load over mobile data instead of waiting for Wi-Fi. This can use your data plan. A notice reminds you while it is active.",
                        checked = state.useMobileData,
                        onCheckedChange = onUseMobileDataChange,
                    )
                }
                SettingsGroup("Navigation") {
                    SwitchRow(
                        label = "Auto-hide bottom bar when not on Home",
                        subtitle = "The bar stays on Home. On other pages, drag up from the bottom edge to show it.",
                        checked = state.autoHideBottomBar,
                        onCheckedChange = onAutoHideBottomBarChange,
                    )
                }
                SettingsGroup(
                    "Alerts",
                    footer = "Uses your phone's local time and clock format. Several new episodes arrive as one notification.",
                ) {
                    LinkRow(Icons.Filled.Notifications, "New-episode notifications", "Open Android settings to change or turn off", onOpenNotificationSettings)
                    LinkRow(
                        SettingsIcons.Clock, "Notification time", nextAlertText, onPickNotificationTime,
                        valueBox = notificationTimeText,
                    )
                }
                SettingsGroup("Appearance") {
                    LinkRow(
                        SettingsIcons.Palette, "Theme and accent colour", state.appearance.summary, onOpenAppearance,
                        accentDot = AppColors.Accent, subtitleMaxLines = SUMMARY_MAX_LINES,
                    )
                }
                SettingsGroup("About") {
                    InfoRow(Icons.Filled.Info, "About", "Version $versionName")
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, footer: String? = null, rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = AppColors.OnMuted, modifier = Modifier.padding(horizontal = Spacing.Xs))
        val shape = RoundedCornerShape(GroupCornerRadius)
        Column(Modifier.fillMaxWidth().background(AppColors.Surface, shape).border(BorderStroke(1.dp, AppColors.Outline), shape)) { rows() }
        footer?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.padding(horizontal = Spacing.Xs))
        }
    }
}

@Composable
private fun SwitchRow(label: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(label, subtitle, Modifier.weight(1f))
        SwitchTrack(checked)
    }
}

/**
 * A tappable row: tile, then the text column (it takes all the remaining width, so the title is never squeezed), then a
 * fixed trailing part. [valueBox] (Notification time) stays at the end while the row is wide enough for the current text
 * size ([RowLayoutRule]) and otherwise drops under the subtitle. [accentDot] (Theme row) is only a dot before the chevron.
 */
@Composable
private fun LinkRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    valueBox: String? = null,
    accentDot: Color? = null,
    subtitleMaxLines: Int = Int.MAX_VALUE,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textSizeDp = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.fontSize.toDp().value }
        val boxAtEnd = valueBox != null && RowLayoutRule.valueBoxAtEnd(maxWidth.value, textSizeDp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon)
            Column(Modifier.weight(1f)) {
                RowText(label, subtitle, subtitleMaxLines = subtitleMaxLines)
                // Too narrow for the box at the end: it sits under the subtitle, left-aligned with the title.
                if (valueBox != null && !boxAtEnd) ValueBox(valueBox, Modifier.padding(top = Spacing.Sm))
            }
            if (valueBox != null && boxAtEnd) ValueBox(valueBox)
            if (accentDot != null) AccentDot(accentDot)
            if (valueBox == null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.OnMuted)
        }
    }
}

/** The "value box" of the mockup: a small raised box with the value in bold. */
@Composable
private fun ValueBox(value: String, modifier: Modifier = Modifier) {
    Text(
        value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground,
        maxLines = 1, softWrap = false,
        modifier = modifier.background(AppColors.SurfaceHighest, MaterialTheme.shapes.small).padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    )
}

/** The accent the app really uses (after the contrast adjustment), with a thin ring so it shows on any background. */
@Composable
private fun AccentDot(color: Color) {
    Box(Modifier.size(Sizes.AccentDot + Sizes.AccentDotGap * 2 + Sizes.AccentDotRing * 2).border(Sizes.AccentDotRing, AppColors.OnMuted, CircleShape).padding(Sizes.AccentDotGap)) {
        Box(Modifier.size(Sizes.AccentDot).background(color, CircleShape))
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight).padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon)
        RowText(label, subtitle, Modifier.weight(1f))
    }
}

@Composable
private fun RowText(label: String, subtitle: String, modifier: Modifier = Modifier, subtitleMaxLines: Int = Int.MAX_VALUE) {
    Column(modifier) {
        // The title wraps freely and is never cut; only a long summary line stops after [subtitleMaxLines] lines.
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
        Text(
            subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
            maxLines = subtitleMaxLines, overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun appVersionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

/** Opens the Android page where the owner can turn this app's notifications off. */
private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
