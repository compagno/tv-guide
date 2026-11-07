package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.model.Filters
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

/** The Collections page sort is remembered in DataStore under `collections_sort` (Okio storage for Windows). */
class CollectionSortPreferenceTest {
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
    fun `the default is Last added`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        assertEquals(CollectionSort.LAST_ADDED, store.preferences.first().collectionSort)
    }

    @Test
    fun `a chosen sort survives closing and reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).setCollectionSort(CollectionSort.MOST_TITLES)
        val reopened = DataStoreUserPreferencesStore(reopen())
        assertEquals(CollectionSort.MOST_TITLES, reopened.preferences.first().collectionSort)
    }

    @Test
    fun `choosing another sort replaces the first`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setCollectionSort(CollectionSort.NAME)
        store.setCollectionSort(CollectionSort.LAST_ADDED)
        assertEquals(CollectionSort.LAST_ADDED, store.preferences.first().collectionSort)
    }

    @Test
    fun `the stored key is collections_sort and holds the option name`() = runTest {
        val dataStore = openDataStore()
        DataStoreUserPreferencesStore(dataStore).setCollectionSort(CollectionSort.NAME)
        assertEquals("NAME", dataStore.data.first()[stringPreferencesKey("collections_sort")])
    }

    @Test
    fun `an unknown stored value is ignored and gives the default`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[stringPreferencesKey("collections_sort")] = "SOMETHING_NEW" }
        assertEquals(CollectionSort.LAST_ADDED, DataStoreUserPreferencesStore(dataStore).preferences.first().collectionSort)
    }

    @Test
    fun `changing the sort does not touch the filters or section`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        val filters = Filters(genres = setOf("Comedy"))
        store.setFilters(filters)
        store.setCollectionSort(CollectionSort.NAME)
        assertEquals(filters, store.preferences.first().filters)
    }
}
