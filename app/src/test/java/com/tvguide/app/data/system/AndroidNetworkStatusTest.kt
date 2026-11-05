package com.tvguide.app.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Strict Wi-Fi rule: only the Wi-Fi transport counts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidNetworkStatusTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun connectWith(transport: Int?) {
        val shadow = shadowOf(connectivity)
        val network = connectivity.activeNetwork ?: error("Robolectric provides a default active network")
        val capabilities = NetworkCapabilities::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        if (transport != null) shadowOf(capabilities).addTransportType(transport)
        shadow.setNetworkCapabilities(network, capabilities)
    }

    @Test
    fun `wifi counts`() {
        connectWith(NetworkCapabilities.TRANSPORT_WIFI)
        assertTrue(AndroidNetworkStatus(context).isOnWifi())
    }

    @Test
    fun `mobile data does not count`() {
        connectWith(NetworkCapabilities.TRANSPORT_CELLULAR)
        assertFalse(AndroidNetworkStatus(context).isOnWifi())
    }

    @Test
    fun `ethernet does not count`() {
        connectWith(NetworkCapabilities.TRANSPORT_ETHERNET)
        assertFalse(AndroidNetworkStatus(context).isOnWifi())
    }

    @Test
    fun `no transport at all does not count`() {
        connectWith(null)
        assertFalse(AndroidNetworkStatus(context).isOnWifi())
    }

    @Test
    fun `no active network does not count`() {
        shadowOf(connectivity).setActiveNetworkInfo(null)
        assertFalse(AndroidNetworkStatus(context).isOnWifi())
    }
}
