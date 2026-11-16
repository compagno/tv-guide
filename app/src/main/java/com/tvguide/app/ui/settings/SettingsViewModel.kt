package com.tvguide.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.notify.AlertSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

/** What the Settings page shows. Both switches are off until the owner turns them on. */
data class SettingsUiState(
    /** "Always use mobile data when Wi-Fi is unavailable". */
    val useMobileData: Boolean = false,
    /** "Auto-hide bottom bar when not on Home". */
    val autoHideBottomBar: Boolean = false,
    /** "Notification time" (phone local time). */
    val notificationTime: LocalTime = AlertSchedule.DEFAULT_TIME,
    /** Summary of "Theme and accent colour". */
    val appearance: Appearance = Appearance.DEFAULT,
)

/** Settings page logic: shows the saved values and saves every change at once. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesStore,
    private val alertRescheduler: AlertRescheduler,
) : ViewModel() {
    /** The saved values. */
    val state: StateFlow<SettingsUiState> = preferences.preferences
        .map { SettingsUiState(it.useMobileData, it.autoHideBottomBar, it.notificationTime, it.appearance) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    /** Saves "Always use mobile data when Wi-Fi is unavailable". */
    fun setUseMobileData(enabled: Boolean) {
        viewModelScope.launch { preferences.setUseMobileData(enabled) }
    }

    /** Saves "Auto-hide bottom bar when not on Home". */
    fun setAutoHideBottomBar(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoHideBottomBar(enabled) }
    }

    /** Saves the notification time and plans the next alert for it. */
    fun setNotificationTime(time: LocalTime) {
        viewModelScope.launch {
            preferences.setNotificationTime(time)
            alertRescheduler.reschedule(time)
        }
    }

    private companion object {
        /** Keeps the state alive over a rotation. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
