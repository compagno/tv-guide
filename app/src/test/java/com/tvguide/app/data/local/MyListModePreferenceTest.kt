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
import com.tvguide.app.domain.tracking.TrackingList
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
 * The Favourites / Watch later choice of My List is remembered in DataStore (owner decision).
 * Kept apart from UserPreferencesStoreTest on purpose. Same Okio storage trick for Windows.
 */
class MyListModePreferenceTest {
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
    fun `the default list is Favourites`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(TrackingList.FAVOURITES, store.preferences.first().myListMode)
    }

    @Test
    fun `the chosen list is stored`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setMyListMode(TrackingList.WATCH_LATER)
        assertEquals(TrackingList.WATCH_LATER, store.preferences.first().myListMode)
    }

    @Test
    fun `the chosen list survives closing and reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setMyListMode(TrackingList.WATCH_LATER)

        val reopened = DataStoreUserPreferencesStore(reopen())

        assertEquals(TrackingList.WATCH_LATER, reopened.preferences.first().myListMode)
    }

    @Test
    fun `choosing a list keeps the section and filters, and the other way round`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setKind(TitleKind.MOVIE)
        store.setFilters(Filters(genres = setOf("Horror")))

        store.setMyListMode(TrackingList.WATCH_LATER)
        assertEquals(TitleKind.MOVIE, store.preferences.first().kind)
        assertEquals(setOf("Horror"), store.preferences.first().filters.genres)

        store.setKind(TitleKind.TV)
        store.setFilters(Filters.NONE)
        assertEquals(TrackingList.WATCH_LATER, store.preferences.first().myListMode)
    }

    @Test
    fun `an unknown stored value falls back to Favourites`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[stringPreferencesKey("my_list_mode")] = "SOMETHING_NEW" }
        assertEquals(TrackingList.FAVOURITES, DataStoreUserPreferencesStore(dataStore).preferences.first().myListMode)
    }
}
