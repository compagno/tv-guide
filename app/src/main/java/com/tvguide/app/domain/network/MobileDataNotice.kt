package com.tvguide.app.domain.network

import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.scan.WifiMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach

/**
 * The "Using mobile data because Wi-Fi is unavailable" notice. It shows only while the setting is on AND there is no
 * Wi-Fi, and not after the owner tapped the X. The X lasts until Wi-Fi availability changes (see
 * [UserPreferencesStore.noteWifiState]); a restart alone does not bring the notice back.
 * [realWifi] must be the real Wi-Fi state, not [MobileDataAwareNetwork].
 */
class MobileDataNotice(private val store: UserPreferencesStore, realWifi: WifiMonitor) {
    /**
     * Whether the notice is shown. Collecting it also reports every Wi-Fi change to the store, which is what ends a
     * dismissal, so it must be collected for as long as the app is open.
     */
    val visible: Flow<Boolean> = combine(
        realWifi.wifiChanges.onEach { store.noteWifiState(it) },
        store.preferences,
    ) { onWifi, prefs -> prefs.useMobileData && !onWifi && !prefs.mobileDataNoticeDismissed }
        .distinctUntilChanged()

    /** The X: hide the notice until Wi-Fi availability changes. */
    suspend fun dismiss() = store.dismissMobileDataNotice()

    /** "Turn off": switch the setting off (not a dismissal). */
    suspend fun turnOff() = store.setUseMobileData(false)

    /** "Undo" after [turnOff]. */
    suspend fun undoTurnOff() = store.setUseMobileData(true)
}
