package com.tvguide.app.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.scan.WifiMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn

/** Strict Wi-Fi check for the "scan on Wi-Fi only" rule: mobile data, Ethernet and no network all count as "not Wi-Fi". */
class AndroidNetworkStatus(context: Context) : NetworkStatus, WifiMonitor {
    private val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** Lives as long as the app; only used to share the one network callback below. */
    private val sharingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun isOnWifi(): Boolean {
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * The same check as [isOnWifi], re-evaluated on every network change, so the detail screen can enable or disable
     * the trailer button live. Android allows only about 100 network callbacks per app, so ONE callback is shared by
     * every collector: it is registered when the first collector arrives and removed 5 seconds after the last one left.
     *
     * Quirk: `onAvailable` can run before Android has filled in the capabilities of the new network, so it may still
     * report the old state. `onCapabilitiesChanged` always follows with the final answer, and distinctUntilChanged
     * hides the repeated values.
     */
    override val wifiChanges: Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isOnWifi())
            }

            override fun onLost(network: Network) {
                trySend(isOnWifi())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(isOnWifi())
            }
        }
        trySend(isOnWifi())
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
        .distinctUntilChanged()
        .shareIn(sharingScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS), replay = 1)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
