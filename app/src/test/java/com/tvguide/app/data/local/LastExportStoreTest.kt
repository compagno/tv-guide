package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.tvguide.app.domain.exchange.LastExport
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
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

/** The "Last export" line: when the last file was made and how many titles it held. Okio storage for Windows. */
class LastExportStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var file: File

    private fun TestScope.openDataStore(): DataStore<Preferences> {
        if (!::file.isInitialized) file = File(folder.root, "last_export.preferences_pb")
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

    private val firstExport = LastExport(Instant.parse("2026-11-06T14:32:00Z"), titleCount = 17)

    @Test
    fun `nothing is shown before the first export`() = runTest {
        assertNull(DataStoreLastExportStore(openDataStore()).lastExport.first())
    }

    @Test
    fun `an export is remembered with its time and title count`() = runTest {
        val store = DataStoreLastExportStore(openDataStore())
        store.record(firstExport)
        assertEquals(firstExport, store.lastExport.first())
    }

    @Test
    fun `it survives closing and reopening the app`() = runTest {
        DataStoreLastExportStore(openDataStore()).record(firstExport)
        assertEquals(firstExport, DataStoreLastExportStore(reopen()).lastExport.first())
    }

    @Test
    fun `a newer export replaces the older one`() = runTest {
        val store = DataStoreLastExportStore(openDataStore())
        val second = LastExport(Instant.parse("2026-11-07T09:00:00Z"), titleCount = 3)
        store.record(firstExport)
        store.record(second)
        assertEquals(second, store.lastExport.first())
    }

    @Test
    fun `a half stored value is treated as no export`() = runTest {
        val dataStore = openDataStore()
        DataStoreLastExportStore(dataStore).record(firstExport)
        // Remove only the count: the time alone is not enough to show "Last export".
        dataStore.edit { it.remove(intPreferencesKey("last_export_count")) }
        assertNull(DataStoreLastExportStore(dataStore).lastExport.first())
    }
}
