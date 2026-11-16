package com.tvguide.app.ui.settings

import app.cash.turbine.test
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The Appearance page: every choice is saved at once; "Reset to defaults" goes back to Violet and Dark. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val store = FakeUserPreferencesStore()

    private fun <T> app.cash.turbine.ReceiveTurbine<T>.settled(): T {
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        return expectMostRecentItem()
    }

    @Test
    fun `starts with the saved choice`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.GREEN, BackgroundChoice.AMOLED)))
        AppearanceViewModel(saved).appearance.test {
            assertEquals(Appearance(AccentChoice.GREEN, BackgroundChoice.AMOLED), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `picking an accent is saved and keeps the background`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.VIOLET, BackgroundChoice.AMOLED)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.appearance.test {
            viewModel.selectAccent(AccentChoice.TEAL)
            assertEquals(Appearance(AccentChoice.TEAL, BackgroundChoice.AMOLED), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Appearance(AccentChoice.TEAL, BackgroundChoice.AMOLED), saved.current.appearance)
    }

    @Test
    fun `picking a background is saved and keeps the accent`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.SILVER, BackgroundChoice.DARK)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.appearance.test {
            viewModel.selectBackground(BackgroundChoice.AMOLED)
            assertEquals(Appearance(AccentChoice.SILVER, BackgroundChoice.AMOLED), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Appearance(AccentChoice.SILVER, BackgroundChoice.AMOLED), saved.current.appearance)
    }

    @Test
    fun `reset to defaults gives Violet and Dark and saves it`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.MAGENTA, BackgroundChoice.AMOLED)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.appearance.test {
            viewModel.resetToDefaults()
            assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Appearance.DEFAULT, saved.current.appearance)
    }

    @Test
    fun `reset leaves the other preferences alone`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(useMobileData = true, appearance = Appearance(AccentChoice.BLUE, BackgroundChoice.DARK)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.resetToDefaults()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(true, saved.current.useMobileData)
    }

    @Test
    fun `the Settings row summary names accent and background`() {
        assertEquals("Violet - Dark", Appearance.DEFAULT.summary)
        assertEquals("Silver - AMOLED black", Appearance(AccentChoice.SILVER, BackgroundChoice.AMOLED).summary)
    }
}
