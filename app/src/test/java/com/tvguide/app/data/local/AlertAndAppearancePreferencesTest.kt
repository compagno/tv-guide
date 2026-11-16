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
}
