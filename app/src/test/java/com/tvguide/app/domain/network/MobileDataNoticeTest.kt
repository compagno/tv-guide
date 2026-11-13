package com.tvguide.app.domain.network

import app.cash.turbine.test
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the "Using mobile data" notice shows: only while the setting is on AND there is no Wi-Fi, and not after the
 * X was tapped. The dismissal lasts until Wi-Fi availability changes (not just until a restart). "Turn off" switches
 * the setting off and can be undone. Collecting [MobileDataNotice.visible] also keeps the dismissal bookkeeping going.
 * Uses the fake store, which only mirrors the real restart / Wi-Fi-change rule; the real rule is proven in SettingsPreferencesTest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MobileDataNoticeTest {
    private val wifi = FakeNetwork(onWifi = false)
    private val store = FakeUserPreferencesStore(UserPreferences(useMobileData = true))
    private val notice = MobileDataNotice(store, wifi)

    private suspend fun assertVisible(expected: Boolean, change: suspend () -> Unit = {}, notice: MobileDataNotice = this.notice) {
        notice.visible.test {
            change()
            assertEquals(expected, expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setting on and no Wi-Fi shows the notice`() = runTest(UnconfinedTestDispatcher()) {
        assertVisible(true)
    }

    @Test
    fun `setting off hides the notice even without Wi-Fi`() = runTest(UnconfinedTestDispatcher()) {
        assertVisible(false, change = { store.setUseMobileData(false) })
    }

    @Test
    fun `on Wi-Fi the notice is hidden whatever the setting`() = runTest(UnconfinedTestDispatcher()) {
        assertVisible(false, change = { wifi.onWifi = true })
    }

    @Test
    fun `the notice comes back when Wi-Fi is lost again`() = runTest(UnconfinedTestDispatcher()) {
        notice.visible.test {
            wifi.onWifi = true
            assertEquals(false, expectMostRecentItem())
            wifi.onWifi = false
            assertEquals(true, expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `dismissing hides the notice`() = runTest(UnconfinedTestDispatcher()) {
        assertVisible(false, change = { notice.dismiss() })
    }

    @Test
    fun `a dismissed notice stays hidden while Wi-Fi availability does not change`() = runTest(UnconfinedTestDispatcher()) {
        notice.visible.test {
            notice.dismiss()
            store.setAutoHideBottomBar(true) // unrelated change must not bring it back
            assertEquals(false, expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a dismissed notice stays hidden after a restart with the same Wi-Fi state`() = runTest(UnconfinedTestDispatcher()) {
        notice.visible.test {
            notice.dismiss()
            cancelAndIgnoreRemainingEvents()
        }
        val afterRestart = MobileDataNotice(store, wifi)
        assertVisible(false, notice = afterRestart)
    }

    @Test
    fun `a dismissed notice returns after Wi-Fi came and went`() = runTest(UnconfinedTestDispatcher()) {
        notice.visible.test {
            notice.dismiss()
            assertEquals(false, expectMostRecentItem())
            wifi.onWifi = true
            wifi.onWifi = false
            assertEquals(true, expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Turn off switches the setting off and hides the notice`() = runTest(UnconfinedTestDispatcher()) {
        assertVisible(false, change = { notice.turnOff() })
        assertFalse(store.current.useMobileData)
    }

    @Test
    fun `Undo after Turn off switches the setting back on and shows the notice again`() = runTest(UnconfinedTestDispatcher()) {
        notice.visible.test {
            notice.turnOff()
            assertEquals(false, expectMostRecentItem())
            notice.undoTurnOff()
            assertEquals(true, expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(store.current.useMobileData)
    }

    @Test
    fun `Turn off does not count as dismissing, so switching the setting on later shows the notice`() = runTest(UnconfinedTestDispatcher()) {
        notice.turnOff()
        assertFalse(store.current.mobileDataNoticeDismissed)
    }
}
