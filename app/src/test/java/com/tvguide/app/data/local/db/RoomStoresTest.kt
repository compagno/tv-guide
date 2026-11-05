package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.tvguide.app.domain.favourites.FavouriteEntry
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Round trips through a real (in-memory) Room database: what goes in must come out unchanged. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomStoresTest {
    private lateinit var db: AppDatabase

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() = db.close()

    private val fullTitle = title(
        "tv1", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"),
        rating = 7.7, year = 2022, imageUrl = "https://x/y.jpg",
    )
    private val bareTitle = title("tt1", "Bare", kind = TitleKind.MOVIE) // no service, genres, image, year, rating

    // ---- title cache ----

    @Test
    fun `cache returns titles with every field and in the saved order`() = runBlocking {
        val cache = RoomTitleCache(db.cachedTitleDao())
        val second = title("tv2", "Silo", genres = listOf("Mystery"))
        cache.replaceAll(TitleKind.TV, listOf(second, fullTitle))
        assertEquals(listOf(second, fullTitle), cache.load(TitleKind.TV))
    }

    @Test
    fun `null fields and empty genres survive`() = runBlocking {
        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.MOVIE, listOf(bareTitle))
        assertEquals(listOf(bareTitle), cache.load(TitleKind.MOVIE))
    }

    @Test
    fun `replacing one section keeps the other and drops old rows`() = runBlocking {
        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.TV, listOf(fullTitle))
        cache.replaceAll(TitleKind.MOVIE, listOf(bareTitle))
        cache.replaceAll(TitleKind.TV, listOf(title("tv9", "New")))
        assertEquals(listOf("New"), cache.load(TitleKind.TV).map { it.name })
        assertEquals(listOf(bareTitle), cache.load(TitleKind.MOVIE))
    }

    @Test
    fun `popularity premiere date and ended flag survive in the cache and in favourites`() = runBlocking {
        val show = title("tv7", "Paradise", popularity = 100, premiered = "2025-01-26", isEnded = true, rating = 7.4)
        val cache = RoomTitleCache(db.cachedTitleDao())
        cache.replaceAll(TitleKind.TV, listOf(show))
        assertEquals(listOf(show), cache.load(TitleKind.TV))

        val favourites = RoomFavouritesStore(db.favouriteDao())
        favourites.upsert(FavouriteEntry(show, Instant.EPOCH))
        assertEquals(show, favourites.observeAll().first().single().title)
    }

    @Test
    fun `empty cache loads as empty list`() = runBlocking {
        assertTrue(RoomTitleCache(db.cachedTitleDao()).load(TitleKind.TV).isEmpty())
    }

    // ---- scan log ----

    @Test
    fun `scan log round trips every kind of request`() = runBlocking {
        val log = RoomScanLog(db.scanLogDao())
        val at = Instant.parse("2026-11-05T10:00:00.123Z")
        log.record(TitleKind.TV, setOf(ScanRequest.Top(TitleKind.TV, null)), at)
        log.record(TitleKind.MOVIE, setOf(ScanRequest.Top(TitleKind.MOVIE, null), ScanRequest.Top(TitleKind.MOVIE, "Sci-Fi")), at)

        assertEquals(mapOf<ScanRequest, Instant>(ScanRequest.Top(TitleKind.TV, null) to at), log.lastScans(TitleKind.TV))
        assertEquals(
            mapOf<ScanRequest, Instant>(ScanRequest.Top(TitleKind.MOVIE, null) to at, ScanRequest.Top(TitleKind.MOVIE, "Sci-Fi") to at),
            log.lastScans(TitleKind.MOVIE),
        )
    }

    @Test
    fun `recording again overwrites the time of that request only`() = runBlocking {
        val log = RoomScanLog(db.scanLogDao())
        val early = Instant.parse("2026-11-04T10:00:00Z")
        val late = Instant.parse("2026-11-05T10:00:00Z")
        val hulu = ScanRequest.Top(TitleKind.TV, "Drama")
        val hbo = ScanRequest.Top(TitleKind.TV, "Comedy")
        log.record(TitleKind.TV, setOf(hulu, hbo), early)
        log.record(TitleKind.TV, setOf(hulu), late)
        assertEquals(mapOf<ScanRequest, Instant>(hulu to late, hbo to early), log.lastScans(TitleKind.TV))
    }

    // ---- favourites ----

    @Test
    fun `favourites keep the full title snapshot and the added time`() = runBlocking {
        val store = RoomFavouritesStore(db.favouriteDao())
        val entry = FavouriteEntry(fullTitle, Instant.parse("2026-11-05T10:00:00Z"))
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `favourite with null fields round trips`() = runBlocking {
        val store = RoomFavouritesStore(db.favouriteDao())
        val entry = FavouriteEntry(bareTitle, Instant.EPOCH)
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `upserting the same id twice keeps one row`() = runBlocking {
        val store = RoomFavouritesStore(db.favouriteDao())
        store.upsert(FavouriteEntry(fullTitle, Instant.parse("2026-11-05T10:00:00Z")))
        store.upsert(FavouriteEntry(fullTitle, Instant.parse("2026-11-06T10:00:00Z")))
        assertEquals(1, store.observeAll().first().size)
    }

    @Test
    fun `delete removes only that favourite and observers are told`() = runBlocking {
        val store = RoomFavouritesStore(db.favouriteDao())
        store.upsert(FavouriteEntry(fullTitle, Instant.EPOCH))
        store.upsert(FavouriteEntry(bareTitle, Instant.EPOCH))
        store.observeAll().test {
            assertEquals(2, awaitItem().size)
            store.delete("tv1")
            assertEquals(listOf("tt1"), awaitItem().map { it.title.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleting an unknown favourite is harmless`() = runBlocking {
        val store = RoomFavouritesStore(db.favouriteDao())
        store.delete("nope")
        assertTrue(store.observeAll().first().isEmpty())
    }

    // ---- request keys ----

    @Test
    fun `unknown request keys are ignored instead of crashing`() {
        assertNull(requestFromKey("tv:QUIBI"))
        assertNull(requestFromKey("something else"))
    }
}
