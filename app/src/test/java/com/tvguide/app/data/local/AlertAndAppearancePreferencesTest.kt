package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.NewLabelMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime

/**
 * The notification time (Settings > Alerts) and the theme choice (Settings > Appearance) in the real DataStore.
 * Real file storage (Okio, works on Windows), like UserPreferencesStoreTest. The raw key names are part of the contract
 * because the "unknown value" tests write raw values.
 */
class AlertAndAppearancePreferencesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var file: File

    private fun TestScope.openDataStore(): DataStore<Preferences> {
        if (!::file.isInitialized) file = File(folder.root, "prefs.preferences_pb")
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
        scopes += scope
        val storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) { file.absolutePath.toPath() }
        return DataStoreFactory.create(storage = storage, scope = scope)
    }

    private suspend fun TestScope.reopen(): DataStore<Preferences> {
        scopes.forEach { it.coroutineContext[Job]!!.cancelAndJoin() }
        scopes.clear()
        return openDataStore()
    }

    @After
    fun tearDown() {
        scopes.forEach { it.coroutineContext[Job]?.cancel() }
    }

    private val accentKey = stringPreferencesKey("appearance_accent")
    private val backgroundKey = stringPreferencesKey("appearance_background")
    private val minutesKey = intPreferencesKey("notification_minutes")

    @Test
    fun `the notification time is 18 00 until the owner picks one`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(LocalTime.of(18, 0), store.preferences.first().notificationTime)
    }

    @Test
    fun `a picked notification time is stored and survives reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setNotificationTime(LocalTime.of(7, 45))

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(LocalTime.of(7, 45), reopened.preferences.first().notificationTime)
    }

    @Test
    fun `midnight and the last minute of the day are stored correctly`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setNotificationTime(LocalTime.MIDNIGHT)
        assertEquals(LocalTime.MIDNIGHT, store.preferences.first().notificationTime)
        store.setNotificationTime(LocalTime.of(23, 59))
        assertEquals(LocalTime.of(23, 59), store.preferences.first().notificationTime)
    }

    @Test
    fun `an impossible stored notification time falls back to 18 00`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[minutesKey] = 99_999 }
        assertEquals(LocalTime.of(18, 0), DataStoreUserPreferencesStore(dataStore).preferences.first().notificationTime)
    }

    @Test
    fun `the appearance is Violet and Dark until the owner changes it`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK), store.preferences.first().appearance)
        assertEquals(Appearance.DEFAULT, store.lastKnownAppearance)
    }

    @Test
    fun `accent and background are stored and survive reopening the app`() = runTest {
        val chosen = Appearance(AccentChoice.TEAL, BackgroundChoice.AMOLED)
        DataStoreUserPreferencesStore(openDataStore()).setAppearance(chosen)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(chosen, reopened.preferences.first().appearance)
    }

    @Test
    fun `the saved appearance is known at once after the app starts, before any flow is collected`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setAppearance(Appearance(AccentChoice.SILVER, BackgroundChoice.AMOLED))

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(Appearance(AccentChoice.SILVER, BackgroundChoice.AMOLED), reopened.lastKnownAppearance)
    }

    @Test
    fun `lastKnownAppearance follows a change made while the app runs`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setAppearance(Appearance(AccentChoice.GREEN, BackgroundChoice.DARK))
        assertEquals(AccentChoice.GREEN, store.lastKnownAppearance.accent)
    }

    @Test
    fun `an unknown stored accent falls back to Violet and keeps the valid background`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "PINK"
            it[backgroundKey] = "AMOLED"
        }

        val appearance = DataStoreUserPreferencesStore(dataStore).preferences.first().appearance

        assertEquals(Appearance(AccentChoice.VIOLET, BackgroundChoice.AMOLED), appearance)
    }

    @Test
    fun `changing the appearance leaves the other preferences alone`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setUseMobileData(true)
        store.setNotificationTime(LocalTime.of(9, 15))

        store.setAppearance(Appearance(AccentChoice.BLUE, BackgroundChoice.DARK))

        val prefs = store.preferences.first()
        assertEquals(true, prefs.useMobileData)
        assertEquals(LocalTime.of(9, 15), prefs.notificationTime)
    }

    // ---- appearance v2: custom accent, six backgrounds ----

    private val customHexKey = stringPreferencesKey("appearance_custom_hex")

    @Test
    fun `a custom accent and its colour are stored and survive reopening the app`() = runTest {
        val chosen = Appearance(AccentChoice.CUSTOM, BackgroundChoice.MIDNIGHT, customColor = 0xFFFFE600.toInt())
        DataStoreUserPreferencesStore(openDataStore()).setAppearance(chosen)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(chosen, reopened.preferences.first().appearance)
        assertEquals(chosen, reopened.lastKnownAppearance)
    }

    @Test
    fun `every background is stored and read back`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        BackgroundChoice.entries.forEach {
            store.setAppearance(Appearance(AccentChoice.TEAL, it))
            assertEquals(it, store.preferences.first().appearance.background)
        }
    }

    @Test
    fun `the custom colour is kept while a preset is selected, so it is back when Custom is picked again`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setAppearance(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, customColor = 0xFF123456.toInt()))
        store.setAppearance(Appearance(AccentChoice.GREEN, BackgroundChoice.DARK, customColor = 0xFF123456.toInt()))
        assertEquals(0xFF123456.toInt(), store.preferences.first().appearance.customColor)
    }

    @Test
    fun `values saved by the first themes version are read unchanged`() = runTest {
        // Version 1 stored only these two keys with the names VIOLET..SILVER and DARK / AMOLED.
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "MAGENTA"
            it[backgroundKey] = "AMOLED"
        }

        val appearance = DataStoreUserPreferencesStore(dataStore).preferences.first().appearance

        assertEquals(Appearance(AccentChoice.MAGENTA, BackgroundChoice.AMOLED, Appearance.DEFAULT_CUSTOM_COLOR), appearance)
    }

    @Test
    fun `an unknown background falls back to Dark and keeps the accent`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "TEAL"
            it[backgroundKey] = "SEPIA"
        }
        assertEquals(
            Appearance(AccentChoice.TEAL, BackgroundChoice.DARK),
            DataStoreUserPreferencesStore(dataStore).preferences.first().appearance,
        )
    }

    @Test
    fun `an unreadable custom colour falls back to the default custom colour`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "CUSTOM"
            it[customHexKey] = "#12G456"
        }
        val appearance = DataStoreUserPreferencesStore(dataStore).preferences.first().appearance
        assertEquals(AccentChoice.CUSTOM, appearance.accent)
        assertEquals(Appearance.DEFAULT_CUSTOM_COLOR, appearance.customColor)
    }

    @Test
    fun `the custom colour is stored as readable hex text`() = runTest {
        val dataStore = openDataStore()
        DataStoreUserPreferencesStore(dataStore).setAppearance(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, 0xFFFFE600.toInt()))
        assertEquals("#FFE600", dataStore.data.first()[customHexKey])
    }

    @Test
    fun `a custom colour with transparency comes back opaque after a round trip`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setAppearance(Appearance(AccentChoice.CUSTOM, BackgroundChoice.DARK, 0x80FFE600.toInt()))
        val reopened = DataStoreUserPreferencesStore(reopen())
        assertEquals(0xFFFFE600.toInt(), reopened.preferences.first().appearance.customColor)
    }

    @Test
    fun `an unknown accent name falls back to Violet and keeps the background`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "PINK"
            it[backgroundKey] = "MIDNIGHT"
        }
        assertEquals(
            Appearance(AccentChoice.VIOLET, BackgroundChoice.MIDNIGHT),
            DataStoreUserPreferencesStore(dataStore).preferences.first().appearance,
        )
    }

    // ---- appearance v3: configurable Like, NEW, star and alert colours ----

    private fun colourKey(name: String) = stringPreferencesKey(name)
    private val newLabelKey = stringPreferencesKey("colour_new_label")

    @Test
    fun `the colours are the originals until the owner changes one`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(ColourChoices(), store.preferences.first().appearance.colours)
        assertEquals(ColourChoices(), store.lastKnownAppearance.colours)
    }

    @Test
    fun `chosen colours and the NEW label are stored and survive reopening the app`() = runTest {
        val choices = ColourChoices()
            .with(ColourKind.LIKE, 0xFF00C853.toInt())
            .with(ColourKind.ERROR, 0xFFFF0000.toInt())
            .with(ColourKind.SUCCESS, 0xFF2962FF.toInt())
            .withNewLabel(NewLabelMode.DARK)
        DataStoreUserPreferencesStore(openDataStore()).setAppearance(Appearance(AccentChoice.TEAL, BackgroundChoice.PLUM, colours = choices))

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(choices, reopened.preferences.first().appearance.colours)
        assertEquals(choices, reopened.lastKnownAppearance.colours)
    }

    @Test
    fun `an original colour is not stored at all, so absent means original`() = runTest {
        val dataStore = openDataStore()
        val store = DataStoreUserPreferencesStore(dataStore)
        store.setAppearance(Appearance(colours = ColourChoices().with(ColourKind.LIKE, 0xFF00C853.toInt())))
        store.setAppearance(Appearance(colours = ColourChoices()))
        val stored = dataStore.data.first()
        assertEquals(null, stored[colourKey("colour_like")])
        assertEquals(null, stored[newLabelKey])
    }

    @Test
    fun `colours are stored as readable hex text`() = runTest {
        val dataStore = openDataStore()
        DataStoreUserPreferencesStore(dataStore).setAppearance(Appearance(colours = ColourChoices().with(ColourKind.STAR, 0x80FFE600.toInt())))
        assertEquals("#FFE600", dataStore.data.first()[colourKey("colour_star")])
    }

    @Test
    fun `an unreadable stored colour falls back to its original and the others are kept`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[colourKey("colour_like")] = "pink"
            it[colourKey("colour_new")] = "#12G456"
            it[colourKey("colour_star")] = "#FFE600"
        }
        val colours = DataStoreUserPreferencesStore(dataStore).preferences.first().appearance.colours
        assertEquals(ColourKind.LIKE.original, colours.colour(ColourKind.LIKE))
        assertEquals(ColourKind.NEW.original, colours.colour(ColourKind.NEW))
        assertEquals(0xFFFFE600.toInt(), colours.colour(ColourKind.STAR))
    }

    @Test
    fun `an unknown stored NEW label falls back to Auto`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[newLabelKey] = "NEON" }
        assertEquals(NewLabelMode.AUTO, DataStoreUserPreferencesStore(dataStore).preferences.first().appearance.colours.newLabel)
    }

    @Test
    fun `a stored colour with eight digits is unreadable and falls back to the original`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[colourKey("colour_error")] = "#80FF0000" }
        // Eight digits are not six hex digits, so this is unreadable and the original is used.
        assertEquals(ColourKind.ERROR.original, DataStoreUserPreferencesStore(dataStore).preferences.first().appearance.colours.colour(ColourKind.ERROR))
    }

    @Test
    fun `values saved by the previous themes version have no colours and read as the originals`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[accentKey] = "CUSTOM"
            it[backgroundKey] = "LIGHT"
            it[customHexKey] = "#3A7BFF"
        }
        val appearance = DataStoreUserPreferencesStore(dataStore).preferences.first().appearance
        assertEquals(Appearance(AccentChoice.CUSTOM, BackgroundChoice.LIGHT, 0xFF3A7BFF.toInt(), ColourChoices()), appearance)
    }

    @Test
    fun `changing the accent keeps the chosen colours`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        val colours = ColourChoices().with(ColourKind.LIKE, 0xFF00C853.toInt())
        store.setAppearance(Appearance(AccentChoice.VIOLET, BackgroundChoice.DARK, colours = colours))
        store.setAppearance(Appearance(AccentChoice.BLUE, BackgroundChoice.AMOLED, colours = colours))
        assertEquals(colours, store.preferences.first().appearance.colours)
    }
}
