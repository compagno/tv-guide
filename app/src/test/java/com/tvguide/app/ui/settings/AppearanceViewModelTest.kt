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

    // ---- appearance v2 ----

    @Test
    fun `picking Custom keeps the background and uses the saved or default custom colour`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.BLUE, BackgroundChoice.FOREST)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.appearance.test {
            viewModel.selectCustomAccent()
            assertEquals(Appearance(AccentChoice.CUSTOM, BackgroundChoice.FOREST, Appearance.DEFAULT_CUSTOM_COLOR), settled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setting a custom colour saves it, selects Custom and keeps the background`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.TEAL, BackgroundChoice.PLUM)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.setCustomColor(0xFFFFE600.toInt())
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(Appearance(AccentChoice.CUSTOM, BackgroundChoice.PLUM, 0xFFFFE600.toInt()), saved.current.appearance)
    }

    @Test
    fun `valid hex text is applied and reports true`() = runTest {
        val viewModel = AppearanceViewModel(store)
        assertEquals(true, viewModel.applyHex("#3a7bff"))
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(AccentChoice.CUSTOM, store.current.appearance.accent)
        assertEquals(0xFF3A7BFF.toInt(), store.current.appearance.customColor)
    }

    @Test
    fun `invalid hex text changes nothing and reports false`() = runTest {
        val before = Appearance(AccentChoice.GREEN, BackgroundChoice.DARK)
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = before))
        val viewModel = AppearanceViewModel(saved)
        listOf("", "#12", "#GGGGGG", "#3A7BFFF").forEach { assertEquals(it, false, viewModel.applyHex(it)) }
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(before, saved.current.appearance)
    }

    @Test
    fun `picking a preset keeps the custom colour for later`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, 0xFF123456.toInt())))
        val viewModel = AppearanceViewModel(saved)
        viewModel.selectAccent(AccentChoice.BLUE)
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(Appearance(AccentChoice.BLUE, BackgroundChoice.DARK, 0xFF123456.toInt()), saved.current.appearance)
    }

    @Test
    fun `reset to defaults also forgets the custom colour`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.CUSTOM, BackgroundChoice.LIGHT, 0xFF123456.toInt())))
        val viewModel = AppearanceViewModel(saved)
        viewModel.resetToDefaults()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(Appearance.DEFAULT, saved.current.appearance)
    }

    @Test
    fun `the Settings summary is short and never shows the hex code`() {
        assertEquals("Custom - Midnight", Appearance(AccentChoice.CUSTOM, BackgroundChoice.MIDNIGHT, 0xFF3A7BFF.toInt()).summary)
        assertEquals("Silver - Light", Appearance(AccentChoice.SILVER, BackgroundChoice.LIGHT).summary)
        assertEquals("Blue - AMOLED black", Appearance(AccentChoice.BLUE, BackgroundChoice.AMOLED).summary)
    }

    @Test
    fun `picking Custom after a preset brings back the stored custom colour`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.GREEN, BackgroundChoice.DARK, 0xFF123456.toInt())))
        val viewModel = AppearanceViewModel(saved)
        viewModel.selectCustomAccent()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, 0xFF123456.toInt()), saved.current.appearance)
    }

    @Test
    fun `a custom colour with transparency is saved opaque`() = runTest {
        val viewModel = AppearanceViewModel(store)
        viewModel.setCustomColor(0x80FFE600.toInt())
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0xFFFFE600.toInt(), store.current.appearance.customColor)
    }
}
