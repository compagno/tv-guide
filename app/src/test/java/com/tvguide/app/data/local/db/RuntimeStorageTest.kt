package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.watchlater.WatchLaterEntry
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Runtime is saved with cached and tracked titles, and rating and genres stay on the tracked rows (the sort and the
 * genre filter read them from there). `setRuntime` on a DAO only fills a MISSING runtime.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuntimeStorageTest {
    private lateinit var db: AppDatabase

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun close() = db.close()

    private val full = title("tt1", "Silo", genres = listOf("Drama", "Sci-Fi"), rating = 8.1, year = 2023, runtimeMinutes = 50)
    private val noRuntime = title("tt2", "Old", kind = TitleKind.MOVIE, genres = listOf("Action"), rating = 6.5, year = 1999)

    @Test
    fun `the cache keeps runtime, and a missing runtime stays missing`() = runBlocking {
        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.TV, listOf(full))
        cache.replaceAll(TitleKind.MOVIE, listOf(noRuntime))
        assertEquals(50, cache.load(TitleKind.TV).single().runtimeMinutes)
        assertNull(cache.load(TitleKind.MOVIE).single().runtimeMinutes)
    }

    @Test
    fun `Watch later keeps runtime, rating, genres and year`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        store.upsert(WatchLaterEntry(full, Instant.EPOCH))
        assertEquals(full, store.observeAll().first().single().title)
    }

    @Test
    fun `Liked keeps runtime, rating, genres and year`() = runBlocking {
        val store = RoomTasteStore(db.tasteDao())
        store.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))
        assertEquals(full, store.observeAll().first().single().title)
    }

    @Test
    fun `setRuntime fills a missing runtime on a Watch later row`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        store.upsert(WatchLaterEntry(noRuntime, Instant.EPOCH))
        db.watchLaterDao().setRuntime("tt2", 112)
        assertEquals(112, store.observeAll().first().single().title.runtimeMinutes)
    }

    @Test
    fun `setRuntime fills a missing runtime on a Liked row and on a cached row`() = runBlocking {
        val taste = RoomTasteStore(db.tasteDao())
        taste.upsert(TasteEntry(noRuntime, Taste.LIKED, Instant.EPOCH))
        db.tasteDao().setRuntime("tt2", 112)
        assertEquals(112, taste.observeAll().first().single().title.runtimeMinutes)

        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.MOVIE, listOf(noRuntime))
        db.cachedTitleDao().setRuntime("tt2", 99)
        assertEquals(99, cache.load(TitleKind.MOVIE).single().runtimeMinutes)
    }

    @Test
    fun `setRuntime never overwrites a runtime that is already saved`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        store.upsert(WatchLaterEntry(full, Instant.EPOCH))
        db.watchLaterDao().setRuntime("tt1", 10)
        assertEquals(50, store.observeAll().first().single().title.runtimeMinutes)
    }

    @Test
    fun `setRuntime for an unknown id changes nothing and does not crash`() = runBlocking {
        db.watchLaterDao().setRuntime("nope", 10)
        assertEquals(emptyList<WatchLaterEntry>(), RoomWatchLaterStore(db.watchLaterDao()).observeAll().first())
    }

    @Test
    fun `a refresh without a runtime never wipes a saved one`() = runBlocking {
        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.TV, listOf(full))
        cache.replaceAll(TitleKind.TV, listOf(full.copy(runtimeMinutes = null)))
        assertEquals(50, cache.load(TitleKind.TV).single().runtimeMinutes)

        val later = RoomWatchLaterStore(db.watchLaterDao())
        later.upsert(WatchLaterEntry(full, Instant.EPOCH))
        later.upsert(WatchLaterEntry(full.copy(runtimeMinutes = null), Instant.EPOCH))
        assertEquals(50, later.observeAll().first().single().title.runtimeMinutes)

        val taste = RoomTasteStore(db.tasteDao())
        taste.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))
        taste.upsert(TasteEntry(full.copy(runtimeMinutes = null), Taste.LIKED, Instant.EPOCH))
        assertEquals(50, taste.observeAll().first().single().title.runtimeMinutes)
    }

    @Test
    fun `a refresh with a new runtime replaces the old one`() = runBlocking {
        val later = RoomWatchLaterStore(db.watchLaterDao())
        later.upsert(WatchLaterEntry(full, Instant.EPOCH))
        later.upsert(WatchLaterEntry(full.copy(runtimeMinutes = 55), Instant.EPOCH))
        assertEquals(55, later.observeAll().first().single().title.runtimeMinutes)
    }
}
