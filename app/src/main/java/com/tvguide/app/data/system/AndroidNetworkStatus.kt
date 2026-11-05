package com.tvguide.app.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.tvguide.app.domain.scan.NetworkStatus

/** Strict Wi-Fi check for the "scan on Wi-Fi only" rule: mobile data, Ethernet and no network all count as "not Wi-Fi". */
class AndroidNetworkStatus(context: Context) : NetworkStatus {
    private val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    override fun isOnWifi(): Boolean {
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
