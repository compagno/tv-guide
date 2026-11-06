package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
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

/** "Show disliked" is stored with the filters in DataStore under `filter_show_disliked` (Okio storage for Windows). */
class ShowDislikedPreferenceTest {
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
    fun `it is off when nothing was stored yet`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertFalse(store.preferences.first().filters.showDisliked)
    }

    @Test
    fun `switching it on is stored and survives closing and reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setFilters(Filters(showDisliked = true))

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertTrue(reopened.preferences.first().filters.showDisliked)
    }

    @Test
    fun `switching it off again is stored`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setFilters(Filters(showDisliked = true))
        store.setFilters(Filters(showDisliked = false))
        assertFalse(store.preferences.first().filters.showDisliked)
    }

    @Test
    fun `it is saved together with services and genres`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        val filters = Filters(setOf(Service.HULU), setOf("Comedy"), showDisliked = true)
        store.setFilters(filters)
        assertEquals(filters, store.preferences.first().filters)
    }

    @Test
    fun `the stored key is filter_show_disliked`() = runTest {
        val dataStore = openDataStore()
        DataStoreUserPreferencesStore(dataStore).setFilters(Filters(showDisliked = true))
        assertEquals(true, dataStore.data.first()[booleanPreferencesKey("filter_show_disliked")])
    }

    @Test
    fun `a key written by hand is read back`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[booleanPreferencesKey("filter_show_disliked")] = true }
        assertTrue(DataStoreUserPreferencesStore(dataStore).preferences.first().filters.showDisliked)
    }
}
