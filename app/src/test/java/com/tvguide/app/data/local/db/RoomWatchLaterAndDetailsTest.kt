package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.watchlater.WatchLaterEntry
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
import java.time.LocalDate

/** Round trips through a real in-memory Room database for the new Watch later and saved detail tables. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomWatchLaterAndDetailsTest {
    private lateinit var db: AppDatabase

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() = db.close()

    private val full = title(
        "tt1", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"),
        rating = 7.7, year = 2022, imageUrl = "https://x/y.jpg",
    )
    private val bare = title("tt2", "Bare", kind = TitleKind.MOVIE)

    // ---- watch later ----

    @Test
    fun `watch later keeps the full title snapshot and the added time`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        val entry = WatchLaterEntry(full, Instant.parse("2026-11-05T10:00:00Z"))
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `watch later entry with null fields round trips`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        val entry = WatchLaterEntry(bare, Instant.EPOCH)
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `upserting the same id twice keeps one row`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        store.upsert(WatchLaterEntry(full, Instant.EPOCH))
        store.upsert(WatchLaterEntry(full, Instant.parse("2026-11-06T10:00:00Z")))
        assertEquals(1, store.observeAll().first().size)
    }

    @Test
    fun `delete removes only that title and observers are told`() = runBlocking {
        val store = RoomWatchLaterStore(db.watchLaterDao())
        store.upsert(WatchLaterEntry(full, Instant.EPOCH))
        store.upsert(WatchLaterEntry(bare, Instant.EPOCH))
        store.observeAll().test {
            assertEquals(2, awaitItem().size)
            store.delete("tt1")
            assertEquals(listOf("tt2"), awaitItem().map { it.title.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `watch later and liked are separate tables`() = runBlocking {
        val later = RoomWatchLaterStore(db.watchLaterDao())
        val liked = RoomTasteStore(db.tasteDao())
        later.upsert(WatchLaterEntry(full, Instant.EPOCH))
        liked.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))

        later.delete("tt1")

        assertTrue(later.observeAll().first().isEmpty())
        assertEquals(1, liked.observeAll().first().size)
    }

    // ---- saved detail copies ----

    @Test
    fun `a saved detail copy keeps title, overview, runtime, episodes, cast, trailer and save time`() = runBlocking {
        val store = RoomTitleDetailsStore(db.titleDetailsDao())
        val episodes = listOf(
            Episode(1, 1, LocalDate.of(2026, 11, 2), "Pilot"),
            Episode(1, 2, null, null), // undated and unnamed
        )
        val cast = listOf(CastMember("Anna Smith", "Juliette", "https://img/a.jpg"), CastMember("Bob Jones", null, null))
        val details = TitleDetails(full, "Overview text", 50, episodes, cast, "https://www.youtube.com/watch?v=abc")
        val saved = SavedTitleDetails(details, Instant.parse("2026-11-05T10:00:00Z"))

        store.save(saved)

        assertEquals(saved, store.load("tt1"))
    }

    @Test
    fun `a saved copy with every optional field missing round trips`() = runBlocking {
        val store = RoomTitleDetailsStore(db.titleDetailsDao())
        val saved = SavedTitleDetails(TitleDetails(bare, overview = null, runtimeMinutes = null), Instant.EPOCH)
        store.save(saved)
        assertEquals(saved, store.load("tt2"))
    }

    @Test
    fun `saving again replaces the older copy`() = runBlocking {
        val store = RoomTitleDetailsStore(db.titleDetailsDao())
        store.save(SavedTitleDetails(TitleDetails(full, "old", 50), Instant.EPOCH))
        val newer = SavedTitleDetails(TitleDetails(full, "new", 55), Instant.parse("2026-11-05T10:00:00Z"))
        store.save(newer)
        assertEquals(newer, store.load("tt1"))
    }

    @Test
    fun `loading an unknown id gives null`() = runBlocking {
        assertNull(RoomTitleDetailsStore(db.titleDetailsDao()).load("nope"))
    }
}
