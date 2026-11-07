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

/** "The first-like hint is finished" is stored in DataStore under `like_hint_done` (Okio storage for Windows). */
class LikeHintPreferenceTest {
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
    fun `a new install has not finished the hint`() = runTest {
        assertFalse(DataStoreUserPreferencesStore(openDataStore()).preferences.first().likeHintDone)
    }

    @Test
    fun `finishing the hint survives closing and reopening the app`() = runTest {
        DataStoreUserPreferencesStore(openDataStore()).markLikeHintDone()
        assertTrue(DataStoreUserPreferencesStore(reopen()).preferences.first().likeHintDone)
    }

    @Test
    fun `marking it twice is harmless`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.markLikeHintDone()
        store.markLikeHintDone()
        assertTrue(store.preferences.first().likeHintDone)
    }

    @Test
    fun `changing the section or the filters never brings the hint back`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.markLikeHintDone()
        store.setKind(TitleKind.MOVIE)
        store.setFilters(Filters(setOf(Service.HULU), setOf("Drama")))
        store.setFilters(Filters.NONE)
        assertTrue(store.preferences.first().likeHintDone)
    }

    @Test
    fun `the hint flag does not disturb the other settings`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setKind(TitleKind.MOVIE)
        store.setFilters(Filters(genres = setOf("Drama")))
        store.markLikeHintDone()
        val prefs = store.preferences.first()
        assertEquals(TitleKind.MOVIE, prefs.kind)
        assertEquals(setOf("Drama"), prefs.filters.genres)
    }

    @Test
    fun `the stored key is like_hint_done`() = runTest {
        val dataStore = openDataStore()
        DataStoreUserPreferencesStore(dataStore).markLikeHintDone()
        assertEquals(true, dataStore.data.first()[booleanPreferencesKey("like_hint_done")])
    }

    @Test
    fun `a key written by hand is read back`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[booleanPreferencesKey("like_hint_done")] = true }
        assertTrue(DataStoreUserPreferencesStore(dataStore).preferences.first().likeHintDone)
    }
}
