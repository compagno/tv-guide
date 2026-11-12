package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import com.tvguide.app.domain.model.EpisodeRef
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * "Watched" marks of new episodes, kept in DataStore: one episode (season + number) per title, so a newer episode
 * of the same show is NOT watched. Real file storage (Okio, works on Windows), like LastExportStoreTest.
 */
class DataStoreWatchedEpisodesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var file: File

    private fun TestScope.openDataStore(): DataStore<Preferences> {
        if (!::file.isInitialized) file = File(folder.root, "watched_episodes.preferences_pb")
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
    fun `nothing is marked at first`() = runTest {
        assertTrue(DataStoreWatchedEpisodes(openDataStore()).watched.first().isEmpty())
    }

    @Test
    fun `a marked episode is remembered with its season and number`() = runTest {
        val store = DataStoreWatchedEpisodes(openDataStore())
        store.mark("tt1", EpisodeRef(3, 14))
        assertEquals(mapOf("tt1" to EpisodeRef(3, 14)), store.watched.first())
    }

    @Test
    fun `marks survive closing and reopening the app`() = runTest {
        DataStoreWatchedEpisodes(openDataStore()).mark("tt1", EpisodeRef(2, 5))
        assertEquals(mapOf("tt1" to EpisodeRef(2, 5)), DataStoreWatchedEpisodes(reopen()).watched.first())
    }

    @Test
    fun `marking a newer episode of the same show replaces the older mark`() = runTest {
        val store = DataStoreWatchedEpisodes(openDataStore())
        store.mark("tt1", EpisodeRef(1, 4))
        store.mark("tt1", EpisodeRef(1, 5))
        assertEquals(mapOf("tt1" to EpisodeRef(1, 5)), store.watched.first())
    }

    @Test
    fun `different shows are marked independently`() = runTest {
        val store = DataStoreWatchedEpisodes(openDataStore())
        store.mark("tt1", EpisodeRef(1, 1))
        store.mark("tt2", EpisodeRef(1, 1))
        store.unmark("tt1")
        assertEquals(mapOf("tt2" to EpisodeRef(1, 1)), store.watched.first())
    }

    @Test
    fun `unmarking a show that was never marked changes nothing`() = runTest {
        val store = DataStoreWatchedEpisodes(openDataStore())
        store.mark("tt1", EpisodeRef(1, 1))
        store.unmark("tt-unknown")
        assertEquals(mapOf("tt1" to EpisodeRef(1, 1)), store.watched.first())
    }

    @Test
    fun `a show id with odd characters is stored and read back unchanged`() = runTest {
        val store = DataStoreWatchedEpisodes(openDataStore())
        store.mark("tvmaze:12|34", EpisodeRef(10, 120))
        assertEquals(mapOf("tvmaze:12|34" to EpisodeRef(10, 120)), store.watched.first())
    }
}
