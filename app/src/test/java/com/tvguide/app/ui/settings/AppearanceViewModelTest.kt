package com.tvguide.app.ui.settings

import app.cash.turbine.test
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.testutil.ColorReference
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.ui.theme.ThemePalette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `reset accent and background gives Violet and Dark and saves it`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.MAGENTA, BackgroundChoice.AMOLED)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.appearance.test {
            viewModel.resetAccentAndBackground()
            assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK), settled())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Appearance.DEFAULT, saved.current.appearance)
    }

    @Test
    fun `reset leaves the other preferences alone`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(useMobileData = true, appearance = Appearance(AccentChoice.BLUE, BackgroundChoice.DARK)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.resetAccentAndBackground()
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
    fun `reset accent and background also forgets the custom accent colour`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.CUSTOM, BackgroundChoice.LIGHT, 0xFF123456.toInt())))
        val viewModel = AppearanceViewModel(saved)
        viewModel.resetAccentAndBackground()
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

    // ---- appearance v3: colours and the three separate resets ----

    private val green = 0xFF00C853.toInt()

    private fun settle() = mainRule.dispatcher.scheduler.advanceUntilIdle()

    @Test
    fun `setting a colour saves it opaque and leaves accent, background and the other colours alone`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.BLUE, BackgroundChoice.PLUM)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.setColour(ColourKind.LIKE, 0x8000C853.toInt())
        settle()
        assertEquals(Appearance(AccentChoice.BLUE, BackgroundChoice.PLUM, colours = ColourChoices().with(ColourKind.LIKE, green)), saved.current.appearance)
    }

    @Test
    fun `valid hex text sets that colour and reports true`() = runTest {
        val viewModel = AppearanceViewModel(store)
        assertEquals(true, viewModel.applyColourHex(ColourKind.WARNING, "#00c853"))
        settle()
        assertEquals(green, store.current.appearance.colours.colour(ColourKind.WARNING))
    }

    @Test
    fun `invalid colour hex text changes nothing and reports false`() = runTest {
        val viewModel = AppearanceViewModel(store)
        listOf("", "#12", "#GGGGGG", "#00C853F").forEach { assertEquals(it, false, viewModel.applyColourHex(ColourKind.STAR, it)) }
        settle()
        assertEquals(ColourChoices(), store.current.appearance.colours)
    }

    @Test
    fun `resetting one colour puts back only that colour`() = runTest {
        val choices = ColourChoices().with(ColourKind.LIKE, green).with(ColourKind.STAR, green)
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = choices)))
        AppearanceViewModel(saved).resetColour(ColourKind.LIKE)
        settle()
        assertEquals(ColourChoices().with(ColourKind.STAR, green), saved.current.appearance.colours)
    }

    @Test
    fun `resetting NEW also puts the label back to Auto`() = runTest {
        val choices = ColourChoices().with(ColourKind.NEW, green).withNewLabel(NewLabelMode.LIGHT)
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = choices)))
        AppearanceViewModel(saved).resetColour(ColourKind.NEW)
        settle()
        assertEquals(ColourChoices(), saved.current.appearance.colours)
    }

    @Test
    fun `reset all colours puts every colour and the label back and leaves accent and background`() = runTest {
        val choices = ColourChoices().with(ColourKind.LIKE, green).with(ColourKind.ERROR, green).withNewLabel(NewLabelMode.DARK)
        val saved = FakeUserPreferencesStore(
            UserPreferences(appearance = Appearance(AccentChoice.TEAL, BackgroundChoice.LIGHT, 0xFF123456.toInt(), choices)),
        )
        AppearanceViewModel(saved).resetAllColours()
        settle()
        assertEquals(Appearance(AccentChoice.TEAL, BackgroundChoice.LIGHT, 0xFF123456.toInt(), ColourChoices()), saved.current.appearance)
    }

    @Test
    fun `reset accent and background leaves every chosen colour`() = runTest {
        val choices = ColourChoices().with(ColourKind.LIKE, green).withNewLabel(NewLabelMode.DARK)
        val saved = FakeUserPreferencesStore(
            UserPreferences(appearance = Appearance(AccentChoice.CUSTOM, BackgroundChoice.FOREST, 0xFF123456.toInt(), choices)),
        )
        AppearanceViewModel(saved).resetAccentAndBackground()
        settle()
        assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK, Appearance.DEFAULT_CUSTOM_COLOR, choices), saved.current.appearance)
    }

    @Test
    fun `picking an accent or a background leaves the chosen colours`() = runTest {
        val choices = ColourChoices().with(ColourKind.STAR, green)
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = choices)))
        val viewModel = AppearanceViewModel(saved)
        viewModel.selectAccent(AccentChoice.GREEN)
        viewModel.selectBackground(BackgroundChoice.LIGHT)
        settle()
        assertEquals(choices, saved.current.appearance.colours)
    }

    @Test
    fun `the NEW label is saved and counts as a change`() = runTest {
        val viewModel = AppearanceViewModel(store)
        viewModel.setNewLabel(NewLabelMode.LIGHT)
        settle()
        assertEquals(NewLabelMode.LIGHT, store.current.appearance.colours.newLabel)
        assertEquals(1, store.current.appearance.colours.changedCount)
    }

    @Test
    fun `make it readable moves a hard to see colour until it reaches its minimum and saves it`() = runTest {
        val dim = 0xFF2A3040.toInt()
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = ColourChoices().with(ColourKind.LIKE, dim))))
        AppearanceViewModel(saved).makeReadable(ColourKind.LIKE)
        settle()
        val fixed = saved.current.appearance.colours.colour(ColourKind.LIKE)
        assertTrue(fixed != dim)
        val page = ThemePalette.of(Appearance.DEFAULT).background
        assertTrue(ColorReference.contrast(androidx.compose.ui.graphics.Color(fixed), page) >= 3.0)
    }

    @Test
    fun `make it readable does nothing to a colour that is already easy to see`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = ColourChoices().with(ColourKind.LIKE, green))))
        AppearanceViewModel(saved).makeReadable(ColourKind.LIKE)
        settle()
        assertEquals(green, saved.current.appearance.colours.colour(ColourKind.LIKE))
    }

    @Test
    fun `make it readable for an alert colour is measured against the surface`() = runTest {
        val dim = 0xFF5A3A44.toInt()
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(colours = ColourChoices().with(ColourKind.ERROR, dim))))
        AppearanceViewModel(saved).makeReadable(ColourKind.ERROR)
        settle()
        val fixed = saved.current.appearance.colours.colour(ColourKind.ERROR)
        assertTrue(fixed != dim)
        assertTrue(ColorReference.contrast(androidx.compose.ui.graphics.Color(fixed), ThemePalette.of(Appearance.DEFAULT).surface) >= 4.5)
    }

    @Test
    fun `make it readable for NEW on Light darkens the original amber to 3 to 1 on the page`() = runTest {
        val saved = FakeUserPreferencesStore(UserPreferences(appearance = Appearance(AccentChoice.VIOLET, BackgroundChoice.LIGHT)))
        AppearanceViewModel(saved).makeReadable(ColourKind.NEW)
        settle()
        val fixed = saved.current.appearance.colours.colour(ColourKind.NEW)
        assertTrue(fixed != ColourKind.NEW.original)
        val page = ThemePalette.of(Appearance(AccentChoice.VIOLET, BackgroundChoice.LIGHT)).background
        assertTrue(ColorReference.contrast(androidx.compose.ui.graphics.Color(fixed), page) >= 3.0)
    }
}
