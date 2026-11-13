package com.tvguide.app.domain.network

import app.cash.turbine.test
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.scan.ScanDecision
import com.tvguide.app.domain.scan.ScanPolicy
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleDetailsRemote
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * The mobile-data rule: loading and scanning are Wi-Fi only unless "Always use mobile data when Wi-Fi is unavailable"
 * is on. `MobileDataAwareNetwork(realNetwork, realWifiMonitor, store)` wraps the real network: where the app asks
 * "may I load?" (isOnWifi), the answer is yes on Wi-Fi OR when the setting is on. With the setting on, the "use mobile
 * data once" prompt can never appear.
 */
class MobileDataAwareNetworkTest {
    private val real = FakeNetwork(onWifi = false)
    private val store = FakeUserPreferencesStore()
    private val network = MobileDataAwareNetwork(real, real, store)

    @Test
    fun `setting off and no Wi-Fi means no loading`() {
        assertFalse(network.isOnWifi())
    }

    @Test
    fun `setting on and no Wi-Fi allows loading`() = runTest {
        store.setUseMobileData(true)
        assertTrue(network.isOnWifi())
    }

    @Test
    fun `on Wi-Fi loading is allowed whatever the setting`() = runTest {
        real.onWifi = true
        assertTrue(network.isOnWifi())
        store.setUseMobileData(true)
        assertTrue(network.isOnWifi())
    }

    @Test
    fun `switching the setting off takes effect at once`() = runTest {
        store.setUseMobileData(true)
        store.setUseMobileData(false)
        assertFalse(network.isOnWifi())
    }

    @Test
    fun `the live value follows both Wi-Fi and the setting`() = runTest {
        network.wifiChanges.test {
            assertEquals(false, awaitItem())
            store.setUseMobileData(true)
            assertEquals(true, awaitItem())
            store.setUseMobileData(false)
            assertEquals(false, awaitItem())
            real.onWifi = true
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a scan fetches with the setting on and no Wi-Fi, and uses saved data with it off`() = runTest {
        val request = ScanRequest.Top(TitleKind.TV, genre = null)
        val now = Instant.parse("2026-11-13T10:00:00Z")

        assertEquals(
            ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI),
            ScanPolicy.decide(listOf(request), emptyMap(), now, onWifi = network.isOnWifi()),
        )
        store.setUseMobileData(true)
        assertEquals(
            ScanDecision.Fetch(listOf(request)),
            ScanPolicy.decide(listOf(request), emptyMap(), now, onWifi = network.isOnWifi()),
        )
    }

    @Test
    fun `detail offers the mobile data prompt only while the setting is off`() = runTest {
        val ref = TitleRef("tt1", TitleKind.TV)
        val remote = FakeTitleDetailsRemote().apply {
            answer("tt1", TitleDetails(title("tt1", "Silo"), overview = "x", runtimeMinutes = 50))
        }
        val repository = TitleDetailsRepository(remote, InMemoryTitleDetailsStore(), network, MutableClock(Instant.EPOCH))

        assertEquals(listOf(DetailsState.NeedsMobileData), repository.load(ref).toList())

        store.setUseMobileData(true)
        val states = repository.load(ref).toList()
        assertFalse("no prompt when the setting is on", DetailsState.NeedsMobileData in states)
        assertTrue(states.last() is DetailsState.Loaded)
    }
}
