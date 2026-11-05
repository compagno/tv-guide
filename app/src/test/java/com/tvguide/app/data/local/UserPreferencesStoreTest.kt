package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.cash.turbine.test
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CoroutineScope
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Uses a real DataStore on a temporary file. Storage key names are part of the contract
 * because the "unknown value" tests write raw values.
 */
class UserPreferencesStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var file: File

    /** DataStore runs on the test scheduler, so tests stay deterministic (no real IO dispatcher). */
    private fun TestScope.openDataStore(): DataStore<Preferences> {
        if (!::file.isInitialized) file = File(folder.root, "prefs.preferences_pb")
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
        scopes += scope
        // Okio storage replaces the file atomically on Windows too; the default File storage cannot overwrite
        // an existing file there, which would make these tests fail only on Windows PCs (not on Android).
        val storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) { file.absolutePath.toPath() }
        return DataStoreFactory.create(storage = storage, scope = scope)
    }

    /** Simulates closing and reopening the app: a fresh DataStore on the same file. */
    private suspend fun TestScope.reopen(): DataStore<Preferences> {
        // Wait until the old DataStore has really stopped, otherwise two would own the same file.
        scopes.forEach { it.coroutineContext[Job]!!.cancelAndJoin() }
        scopes.clear()
        return openDataStore()
    }

    @After
    fun tearDown() {
        scopes.forEach { it.coroutineContext[Job]?.cancel() }
    }

    private val kindKey = stringPreferencesKey("section_kind")
    private val servicesKey = stringSetPreferencesKey("filter_services")
    private val genresKey = stringSetPreferencesKey("filter_genres")

    @Test
    fun `defaults are tv shows with no filters`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(UserPreferences(TitleKind.TV, Filters.NONE), store.preferences.first())
    }

    @Test
    fun `selected section is stored`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setKind(TitleKind.MOVIE)
        assertEquals(TitleKind.MOVIE, store.preferences.first().kind)
    }

    @Test
    fun `filters are stored`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        val filters = Filters(setOf(Service.NETFLIX, Service.APPLE_TV_PLUS), setOf("Sci-Fi", "Drama"))
        store.setFilters(filters)
        assertEquals(filters, store.preferences.first().filters)
    }

    @Test
    fun `values survive closing and reopening the app`() = runTest {
        val first = openDataStore()
        val filters = Filters(setOf(Service.HULU), setOf("Comedy"))
        DataStoreUserPreferencesStore(first).apply {
            setKind(TitleKind.MOVIE)
            setFilters(filters)
        }

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(UserPreferences(TitleKind.MOVIE, filters), reopened.preferences.first())
    }

    @Test
    fun `changing filters keeps the section and the other way round`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setKind(TitleKind.MOVIE)
        store.setFilters(Filters(genres = setOf("Horror")))
        assertEquals(TitleKind.MOVIE, store.preferences.first().kind)

        store.setKind(TitleKind.TV)
        assertEquals(setOf("Horror"), store.preferences.first().filters.genres)
    }

    @Test
    fun `clearing filters really removes the stored selection`() = runTest {
        val first = openDataStore()
        val store = DataStoreUserPreferencesStore(first)
        store.setFilters(Filters(setOf(Service.HBO), setOf("Drama")))
        store.setFilters(Filters.NONE)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(Filters.NONE, reopened.preferences.first().filters)
    }

    @Test
    fun `observers are told about changes`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.preferences.test {
            assertEquals(UserPreferences(), awaitItem())
            store.setKind(TitleKind.MOVIE)
            assertEquals(TitleKind.MOVIE, awaitItem().kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `unknown stored services are ignored and known ones kept`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[servicesKey] = setOf("NETFLIX", "QUIBI") }

        val filters = DataStoreUserPreferencesStore(dataStore).preferences.first().filters

        assertEquals(setOf(Service.NETFLIX), filters.services)
    }

    @Test
    fun `an unknown stored section falls back to tv`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit {
            it[kindKey] = "SERIES"
            it[genresKey] = setOf("Drama")
        }

        val prefs = DataStoreUserPreferencesStore(dataStore).preferences.first()

        assertEquals(TitleKind.TV, prefs.kind)
        assertEquals(setOf("Drama"), prefs.filters.genres)
    }
}
