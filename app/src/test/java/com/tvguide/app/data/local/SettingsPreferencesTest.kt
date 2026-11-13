package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.tvguide.app.domain.model.TitleKind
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Settings page values and the mobile-data notice dismissal, stored in DataStore. Everything defaults to off, and
 * everything survives closing and reopening the app. Wi-Fi availability changes (not restarts) end a dismissal.
 */
class SettingsPreferencesTest {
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

    @Test
    fun `a new install has every setting off and the notice not dismissed`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        val prefs = store.preferences.first()
        assertFalse(prefs.useMobileData)
        assertFalse(prefs.autoHideBottomBar)
        assertFalse(prefs.mobileDataNoticeDismissed)
        assertFalse(store.mobileDataAllowed)
    }

    @Test
    fun `use mobile data is saved and survives reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setUseMobileData(true)
        val reopened = DataStoreUserPreferencesStore(reopen())
        assertTrue(reopened.preferences.first().useMobileData)
    }

    @Test
    fun `a freshly reopened store knows the setting before any flow is collected`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setUseMobileData(true)
        // WorkManager asks "may I use mobile data?" cold, right after the process starts: no flow has run yet.
        val coldStore = DataStoreUserPreferencesStore(reopen())
        assertTrue(coldStore.mobileDataAllowed)
    }

    @Test
    fun `a freshly opened store with nothing saved says no, without any flow`() = runTest {
        assertFalse(DataStoreUserPreferencesStore(openDataStore()).mobileDataAllowed)
    }

    @Test
    fun `use mobile data can be switched off again`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setUseMobileData(true)
        store.setUseMobileData(false)
        assertFalse(store.preferences.first().useMobileData)
        assertFalse(store.mobileDataAllowed)
    }

    @Test
    fun `auto-hide the bottom bar is saved and survives reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setAutoHideBottomBar(true)
        assertTrue(DataStoreUserPreferencesStore(reopen()).preferences.first().autoHideBottomBar)
    }

    @Test
    fun `the two settings are independent`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setUseMobileData(true)
        assertFalse(store.preferences.first().autoHideBottomBar)
        store.setAutoHideBottomBar(true)
        store.setUseMobileData(false)
        assertTrue(store.preferences.first().autoHideBottomBar)
    }

    @Test
    fun `settings do not disturb the section and use the documented keys`() = runTest {
        val dataStore = openDataStore()
        val store = DataStoreUserPreferencesStore(dataStore)
        store.setKind(TitleKind.MOVIE)
        store.setUseMobileData(true)
        store.setAutoHideBottomBar(true)
        assertEquals(TitleKind.MOVIE, store.preferences.first().kind)
        val raw = dataStore.data.first()
        assertEquals(true, raw[booleanPreferencesKey("use_mobile_data")])
        assertEquals(true, raw[booleanPreferencesKey("auto_hide_bottom_bar")])
    }

    @Test
    fun `dismissing the notice is saved and survives reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).dismissMobileDataNotice()
        assertTrue(DataStoreUserPreferencesStore(reopen()).preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `a restart with the same Wi-Fi state keeps the dismissal`() = runTest {
        val first = DataStoreUserPreferencesStore(openDataStore())
        first.noteWifiState(onWifi = false)
        first.dismissMobileDataNotice()

        val second = DataStoreUserPreferencesStore(reopen())
        second.noteWifiState(onWifi = false)

        assertTrue(second.preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `the very first Wi-Fi sighting does not clear a dismissal`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.dismissMobileDataNotice()
        store.noteWifiState(onWifi = false)
        assertTrue(store.preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `a Wi-Fi change clears the dismissal`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.noteWifiState(onWifi = false)
        store.dismissMobileDataNotice()

        store.noteWifiState(onWifi = true)

        assertFalse(store.preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `a Wi-Fi change while the app was closed clears the dismissal on the next start`() = runTest {
        val first = DataStoreUserPreferencesStore(openDataStore())
        first.noteWifiState(onWifi = false)
        first.dismissMobileDataNotice()

        val second = DataStoreUserPreferencesStore(reopen())
        second.noteWifiState(onWifi = true)

        assertFalse(second.preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `repeating the same Wi-Fi state is not a change`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.noteWifiState(onWifi = false)
        store.dismissMobileDataNotice()
        store.noteWifiState(onWifi = false)
        assertTrue(store.preferences.first().mobileDataNoticeDismissed)
    }

    @Test
    fun `a key written by hand is read back`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[booleanPreferencesKey("use_mobile_data")] = true }
        assertTrue(DataStoreUserPreferencesStore(dataStore).preferences.first().useMobileData)
    }
}
