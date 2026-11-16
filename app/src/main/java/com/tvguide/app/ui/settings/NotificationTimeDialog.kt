package com.tvguide.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.notify.AlertSchedule
import com.tvguide.app.domain.notify.AlertTimeText
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import java.time.LocalTime

/**
 * Material 3 time picker in a centred dialog on every screen size. Starts on the dial (typed input on a short screen,
 * or after the keyboard icon). "Default 18:00" sets the default and stays open; OK saves, Cancel or a tap outside closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationTimeDialog(initial: LocalTime, is24Hour: Boolean, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val short = LocalConfiguration.current.screenHeightDp < Sizes.ShortScreenHeightDp
    var typed by rememberSaveable { mutableStateOf(false) }
    // Pressing "Default" starts a new picker state; the counter is the key that makes remember forget the old one.
    var resets by rememberSaveable { mutableIntStateOf(0) }
    var startHour by rememberSaveable { mutableIntStateOf(initial.hour) }
    var startMinute by rememberSaveable { mutableIntStateOf(initial.minute) }
    val showInput = short || typed
    val default = AlertSchedule.DEFAULT_TIME

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(Sizes.TimeDialogCornerRadius),
            color = AppColors.SurfaceVariant,
            modifier = if (short) Modifier else Modifier.widthIn(max = Sizes.TimeDialogWidth),
        ) {
            // key(resets): "Default" builds a fresh picker state, because the state's own time cannot be set from outside.
            key(resets) {
            val keyedState = rememberTimePickerState(startHour, startMinute, is24Hour)
            Column(Modifier.padding(Spacing.Xl).verticalScroll(rememberScrollState())) {
                Text(
                    if (showInput) "Enter time" else "Select time",
                    style = MaterialTheme.typography.labelLarge, color = AppColors.OnMuted,
                    modifier = Modifier.padding(bottom = Spacing.Lg),
                )
                val colors = TimePickerDefaults.colors(
                    clockDialColor = AppColors.SurfaceHighest,
                    selectorColor = AppColors.Accent,
                    containerColor = AppColors.SurfaceVariant,
                    clockDialSelectedContentColor = AppColors.OnAccent,
                    clockDialUnselectedContentColor = AppColors.OnBackground,
                    timeSelectorSelectedContainerColor = AppColors.AccentTile,
                    timeSelectorUnselectedContainerColor = AppColors.SurfaceHighest,
                    timeSelectorSelectedContentColor = AppColors.OnAccentTile,
                    timeSelectorUnselectedContentColor = AppColors.OnBackground,
                    periodSelectorSelectedContainerColor = AppColors.AccentTile,
                    periodSelectorSelectedContentColor = AppColors.OnAccentTile,
                    periodSelectorUnselectedContentColor = AppColors.OnMuted,
                )
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (showInput) TimeInput(keyedState, colors = colors) else TimePicker(keyedState, colors = colors)
                }
                Spacer(Modifier.padding(top = Spacing.Sm))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    if (!short) {
                        IconButton(onClick = { typed = !typed }) {
                            Icon(
                                if (typed) SettingsIcons.Clock else SettingsIcons.Keyboard,
                                contentDescription = if (typed) "Switch to dial" else "Switch to keyboard input",
                                tint = AppColors.OnMuted,
                            )
                        }
                    }
                    TextButton(onClick = {
                        startHour = default.hour
                        startMinute = default.minute
                        resets++
                    }) { Text("Default ${AlertTimeText.clock(default, is24Hour)}", color = AppColors.Accent) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel", color = AppColors.Accent) }
                    TextButton(onClick = { onConfirm(LocalTime.of(keyedState.hour, keyedState.minute)) }) { Text("OK", color = AppColors.Accent) }
                }
            }
            }
        }
    }
}
