package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.notify.NewEpisodeAlert
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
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

/** New episodes held until the notification time, kept in the real DataStore so they survive the app being closed. */
class DataStorePendingAlertsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var file: File

    private fun TestScope.openDataStore(): DataStore<Preferences> {
        if (!::file.isInitialized) file = File(folder.root, "pending.preferences_pb")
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

    private fun alert(id: String, name: String, season: Int, number: Int) =
        NewEpisodeAlert(title(id, name), EpisodeRef(season, number))

    /** What the notification needs from an alert; a restored alert has no other title details. */
    private fun NewEpisodeAlert.summary() = Triple(title.id, title.name, episode)

    @Test
    fun `nothing is pending at first`() = runTest {
        assertTrue(DataStorePendingAlerts(openDataStore()).all().isEmpty())
    }

    @Test
    fun `added alerts come back in the order they were added`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        store.add(listOf(alert("tv1", "Silo", 3, 4)))
        store.add(listOf(alert("tv2", "Andor", 2, 1)))

        assertEquals(
            listOf(Triple("tv1", "Silo", EpisodeRef(3, 4)), Triple("tv2", "Andor", EpisodeRef(2, 1))),
            store.all().map { it.summary() },
        )
    }

    @Test
    fun `alerts survive closing and reopening the app`() = runTest {
        DataStorePendingAlerts(openDataStore()).add(listOf(alert("tv1", "Silo", 3, 4)))

        val reopened = DataStorePendingAlerts(reopen())

        assertEquals(listOf(Triple("tv1", "Silo", EpisodeRef(3, 4))), reopened.all().map { it.summary() })
    }

    @Test
    fun `the same show and episode is not held twice`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        store.add(listOf(alert("tv1", "Silo", 3, 4)))
        store.add(listOf(alert("tv1", "Silo", 3, 4)))
        assertEquals(1, store.all().size)
    }

    @Test
    fun `two episodes of one show are both held`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        store.add(listOf(alert("tv1", "Silo", 3, 4), alert("tv1", "Silo", 3, 5)))
        assertEquals(listOf(EpisodeRef(3, 4), EpisodeRef(3, 5)), store.all().map { it.episode })
    }

    @Test
    fun `removing alerts leaves the others`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        val silo = alert("tv1", "Silo", 3, 4)
        val andor = alert("tv2", "Andor", 2, 1)
        store.add(listOf(silo, andor))

        store.remove(listOf(silo))

        assertEquals(listOf("tv2"), store.all().map { it.title.id })
    }

    @Test
    fun `removing an alert that is not held changes nothing`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        store.add(listOf(alert("tv1", "Silo", 3, 4)))
        store.remove(listOf(alert("tv9", "Other", 1, 1)))
        assertEquals(1, store.all().size)
    }

    @Test
    fun `a show name with separator characters is stored and read back unchanged`() = runTest {
        val store = DataStorePendingAlerts(openDataStore())
        store.add(listOf(alert("tv1", "Law | Order: SVU", 25, 3)))
        assertEquals(listOf(Triple("tv1", "Law | Order: SVU", EpisodeRef(25, 3))), store.all().map { it.summary() })
    }
}
