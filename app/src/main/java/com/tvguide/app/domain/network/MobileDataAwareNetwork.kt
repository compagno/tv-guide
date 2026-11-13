package com.tvguide.app.domain.network

import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.scan.WifiMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The network the app's loading and scanning code asks "may I load?". Loading is allowed on Wi-Fi, or anywhere when the
 * owner switched on "Always use mobile data when Wi-Fi is unavailable". The method names keep their Wi-Fi wording
 * ([isOnWifi], [wifiChanges]) because every caller already uses them; read them here as "loading is allowed".
 * With the setting on, the "use mobile data once" prompts therefore never appear.
 *
 * The "Using mobile data" notice must NOT use this class: it needs the real Wi-Fi state ([MobileDataNotice]).
 */
class MobileDataAwareNetwork(
    private val realNetwork: NetworkStatus,
    private val realMonitor: WifiMonitor,
    private val store: UserPreferencesStore,
) : NetworkStatus, WifiMonitor {
    override fun isOnWifi(): Boolean = realNetwork.isOnWifi() || store.mobileDataAllowed

    override val wifiChanges: Flow<Boolean> =
        combine(realMonitor.wifiChanges, store.preferences.map { it.useMobileData }) { onWifi, allowed -> onWifi || allowed }
            .distinctUntilChanged()
}
