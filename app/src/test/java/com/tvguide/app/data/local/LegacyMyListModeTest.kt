package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tvguide.app.domain.model.Filters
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The old "Liked / Watch later" choice of My List is gone (each list has its own page). A value stored by an older
 * app version under "my_list_mode" must stay harmless. Same Okio storage trick for Windows.
 */
class LegacyMyListModeTest {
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

    private val oldKey = stringPreferencesKey("my_list_mode")

    @Test
    fun `a value stored by an older version does not disturb the other settings`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[oldKey] = "WATCH_LATER" }
        val store = DataStoreUserPreferencesStore(dataStore)
        store.setKind(TitleKind.MOVIE)
        store.setFilters(Filters(genres = setOf("Horror")))

        val prefs = store.preferences.first()

        assertEquals(TitleKind.MOVIE, prefs.kind)
        assertEquals(setOf("Horror"), prefs.filters.genres)
    }

    @Test
    fun `the settings survive closing and reopening with an old value still stored`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[oldKey] = "FAVOURITES" }
        DataStoreUserPreferencesStore(dataStore).setKind(TitleKind.MOVIE)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(TitleKind.MOVIE, reopened.preferences.first().kind)
    }

    @Test
    fun `a garbage old value does not stop the settings from loading`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[oldKey] = "SOMETHING_NEW" }
        assertEquals(TitleKind.TV, DataStoreUserPreferencesStore(dataStore).preferences.first().kind)
    }

    @Test
    fun `the saved section is known at once after reopening, before any flow is read`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setKind(TitleKind.MOVIE)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(TitleKind.MOVIE, reopened.lastKnownKind)
    }

    @Test
    fun `the last known section follows a change made in the same session`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())

        store.setKind(TitleKind.MOVIE)

        assertEquals(TitleKind.MOVIE, store.lastKnownKind)
    }

    @Test
    fun `an empty store knows TV as the last section`() = runTest {
        assertEquals(TitleKind.TV, DataStoreUserPreferencesStore(openDataStore()).lastKnownKind)
    }

    @Test
    fun `a store that cannot be read falls back to TV instead of crashing`() = runTest {
        val broken = object : DataStore<Preferences> {
            override val data: kotlinx.coroutines.flow.Flow<Preferences> = kotlinx.coroutines.flow.flow { throw java.io.IOException("disk error") }
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw java.io.IOException("disk error")
        }

        assertEquals(TitleKind.TV, DataStoreUserPreferencesStore(broken).lastKnownKind)
    }
}
