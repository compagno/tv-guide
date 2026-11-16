package com.tvguide.app.ui.settings

import app.cash.turbine.test
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.testutil.FakeAlertRescheduler
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime

/** The Settings page state: both switches default to off and every change is applied and saved at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val store = FakeUserPreferencesStore()
    private val rescheduler = FakeAlertRescheduler()

    /** The ViewModel works on the test Main dispatcher, so let it finish before reading the latest value. */
    private fun <T> app.cash.turbine.ReceiveTurbine<T>.settled(): T {
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        return expectMostRecentItem()
    }

    @Test
    fun `both switches start off`() = runTest {
        SettingsViewModel(store, rescheduler).state.test {
            assertEquals(SettingsUiState(useMobileData = false, autoHideBottomBar = false), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saved values are shown`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(useMobileData = true, autoHideBottomBar = true))
        SettingsViewModel(saved, rescheduler).state.test {
            assertEquals(SettingsUiState(useMobileData = true, autoHideBottomBar = true), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `switching mobile data on is saved and shown, the other switch is untouched`() = runTest {
        val viewModel = SettingsViewModel(store, rescheduler)
        viewModel.state.test {
            viewModel.setUseMobileData(true)
            assertEquals(SettingsUiState(useMobileData = true, autoHideBottomBar = false), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(true, store.current.useMobileData)
    }

    @Test
    fun `switching auto-hide on and off again is saved`() = runTest {
        val viewModel = SettingsViewModel(store, rescheduler)
        viewModel.state.test {
            viewModel.setAutoHideBottomBar(true)
            assertEquals(true, settled().autoHideBottomBar)
            viewModel.setAutoHideBottomBar(false)
            assertEquals(false, settled().autoHideBottomBar)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(false, store.current.autoHideBottomBar)
    }

    @Test
    fun `the notification time starts at 18 00 and the appearance at Violet and Dark`() = runTest {
        SettingsViewModel(store, rescheduler).state.test {
            val state = settled()
            assertEquals(LocalTime.of(18, 0), state.notificationTime)
            assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK), state.appearance)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a saved notification time and appearance are shown`() = runTest {
        val saved = FakeUserPreferencesStore(
            UserPreferences(notificationTime = LocalTime.of(7, 30), appearance = Appearance(AccentChoice.MAGENTA, BackgroundChoice.AMOLED)),
        )
        SettingsViewModel(saved, rescheduler).state.test {
            val state = settled()
            assertEquals(LocalTime.of(7, 30), state.notificationTime)
            assertEquals("Magenta - AMOLED black", state.appearance.summary)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `picking a notification time saves it, shows it and plans the next alert for it`() = runTest {
        val viewModel = SettingsViewModel(store, rescheduler)
        viewModel.state.test {
            viewModel.setNotificationTime(LocalTime.of(20, 15))
            assertEquals(LocalTime.of(20, 15), settled().notificationTime)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(LocalTime.of(20, 15), store.current.notificationTime)
        assertEquals(listOf(LocalTime.of(20, 15)), rescheduler.times)
    }

    @Test
    fun `picking a time leaves the switches untouched`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(useMobileData = true, autoHideBottomBar = true))
        val viewModel = SettingsViewModel(saved, rescheduler)
        viewModel.state.test {
            viewModel.setNotificationTime(LocalTime.of(6, 0))
            val state = settled()
            assertEquals(true, state.useMobileData)
            assertEquals(true, state.autoHideBottomBar)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nothing is planned on construction or when only the switches change`() = runTest {
        val viewModel = SettingsViewModel(store, rescheduler)
        viewModel.state.test {
            viewModel.setUseMobileData(true)
            viewModel.setAutoHideBottomBar(true)
            settled()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList<LocalTime>(), rescheduler.times)
    }
}
