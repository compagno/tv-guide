package com.tvguide.app.ui.settings

import app.cash.turbine.test
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The Settings page state: both switches default to off and every change is applied and saved at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val store = FakeUserPreferencesStore()

    /** The ViewModel works on the test Main dispatcher, so let it finish before reading the latest value. */
    private fun <T> app.cash.turbine.ReceiveTurbine<T>.settled(): T {
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        return expectMostRecentItem()
    }

    @Test
    fun `both switches start off`() = runTest {
        SettingsViewModel(store).state.test {
            assertEquals(SettingsUiState(useMobileData = false, autoHideBottomBar = false), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saved values are shown`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(useMobileData = true, autoHideBottomBar = true))
        SettingsViewModel(saved).state.test {
            assertEquals(SettingsUiState(useMobileData = true, autoHideBottomBar = true), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `switching mobile data on is saved and shown, the other switch is untouched`() = runTest {
        val viewModel = SettingsViewModel(store)
        viewModel.state.test {
            viewModel.setUseMobileData(true)
            assertEquals(SettingsUiState(useMobileData = true, autoHideBottomBar = false), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(true, store.current.useMobileData)
    }

    @Test
    fun `switching auto-hide on and off again is saved`() = runTest {
        val viewModel = SettingsViewModel(store)
        viewModel.state.test {
            viewModel.setAutoHideBottomBar(true)
            assertEquals(true, settled().autoHideBottomBar)
            viewModel.setAutoHideBottomBar(false)
            assertEquals(false, settled().autoHideBottomBar)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(false, store.current.autoHideBottomBar)
    }
}
