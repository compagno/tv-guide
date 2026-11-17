package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlist.WatchlistSort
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
 * Watch later / Liked tools are remembered in DataStore: the sort once per PAGE (shared by TV and Movies), the genre
 * selection per page AND per section. Everything survives closing and reopening the app.
 */
class WatchlistPreferencesTest {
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
    fun `a new install uses smart order and no genres on both pages`() = runTest {
        val prefs = DataStoreUserPreferencesStore(openDataStore()).preferences.first()
        for (page in listOf(TrackingList.WATCH_LATER, TrackingList.FAVOURITES)) {
            assertEquals(WatchlistSort.SMART, prefs.watchlistSort(page))
            for (kind in TitleKind.entries) assertEquals(emptySet<String>(), prefs.watchlistGenres(page, kind))
        }
    }

    @Test
    fun `the sort is stored per page and the other page is untouched`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setWatchlistSort(TrackingList.WATCH_LATER, WatchlistSort.RATING_HIGHEST)
        val prefs = store.preferences.first()
        assertEquals(WatchlistSort.RATING_HIGHEST, prefs.watchlistSort(TrackingList.WATCH_LATER))
        assertEquals(WatchlistSort.SMART, prefs.watchlistSort(TrackingList.FAVOURITES))
    }

    @Test
    fun `the sort does not depend on the section, so it survives switching TV and Movies`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setWatchlistSort(TrackingList.FAVOURITES, WatchlistSort.RUNTIME_LONGEST)
        store.setKind(TitleKind.MOVIE)
        assertEquals(WatchlistSort.RUNTIME_LONGEST, store.preferences.first().watchlistSort(TrackingList.FAVOURITES))
    }

    @Test
    fun `genres are stored per page and per section`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV, setOf("Drama", "Crime"))
        store.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.MOVIE, setOf("Horror"))
        val prefs = store.preferences.first()
        assertEquals(setOf("Drama", "Crime"), prefs.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV))
        assertEquals(setOf("Horror"), prefs.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.MOVIE))
        assertEquals(emptySet<String>(), prefs.watchlistGenres(TrackingList.FAVOURITES, TitleKind.TV))
    }

    @Test
    fun `clearing the genres of one section leaves the other section alone`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setWatchlistGenres(TrackingList.FAVOURITES, TitleKind.TV, setOf("Drama"))
        store.setWatchlistGenres(TrackingList.FAVOURITES, TitleKind.MOVIE, setOf("Action"))
        store.setWatchlistGenres(TrackingList.FAVOURITES, TitleKind.TV, emptySet())
        val prefs = store.preferences.first()
        assertEquals(emptySet<String>(), prefs.watchlistGenres(TrackingList.FAVOURITES, TitleKind.TV))
        assertEquals(setOf("Action"), prefs.watchlistGenres(TrackingList.FAVOURITES, TitleKind.MOVIE))
    }

    @Test
    fun `sort and genres survive reopening the app`() = runTest {
        val first = DataStoreUserPreferencesStore(openDataStore())
        first.setWatchlistSort(TrackingList.WATCH_LATER, WatchlistSort.YEAR_OLDEST)
        first.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV, setOf("Comedy"))
        val prefs = DataStoreUserPreferencesStore(reopen()).preferences.first()
        assertEquals(WatchlistSort.YEAR_OLDEST, prefs.watchlistSort(TrackingList.WATCH_LATER))
        assertEquals(setOf("Comedy"), prefs.watchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV))
    }

    @Test
    fun `an unknown stored sort falls back to smart order`() = runTest {
        val dataStore = openDataStore()
        dataStore.edit { it[stringPreferencesKey("watchlist_sort_watch_later")] = "NOT_A_SORT" }
        val prefs = DataStoreUserPreferencesStore(dataStore).preferences.first()
        assertEquals(WatchlistSort.SMART, prefs.watchlistSort(TrackingList.WATCH_LATER))
    }

    @Test
    fun `the main filters are not touched by the page tools`() = runTest {
        val store = DataStoreUserPreferencesStore(openDataStore())
        store.setWatchlistGenres(TrackingList.WATCH_LATER, TitleKind.TV, setOf("Drama"))
        assertEquals(emptySet<String>(), store.preferences.first().filters.genres)
    }
}
