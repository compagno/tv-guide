package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

/**
 * The real taste store (one Room table for Liked and Disliked). The in-memory fake used by the other tests replaces
 * a row with the same id; this test proves the real DAO does exactly the same.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomTasteStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: RoomTasteStore

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        store = RoomTasteStore(db.tasteDao())
    }

    @After
    fun closeDatabase() = db.close()

    private val full = title(
        "tt1", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"),
        rating = 7.7, year = 2022, imageUrl = "https://x/y.jpg", popularity = 90, premiered = "2022-02-18", isEnded = true,
    )
    private val bare = title("tt2", "Bare", kind = TitleKind.MOVIE)

    @Test
    fun `a title keeps every field, its taste and the added time`() = runBlocking {
        val entry = TasteEntry(full, Taste.DISLIKED, Instant.parse("2026-11-05T10:00:00Z"))
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `null fields and empty genres survive`() = runBlocking {
        val entry = TasteEntry(bare, Taste.LIKED, Instant.EPOCH)
        store.upsert(entry)
        assertEquals(listOf(entry), store.observeAll().first())
    }

    @Test
    fun `the same id with the other taste replaces the row`() = runBlocking {
        store.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))
        store.upsert(TasteEntry(full, Taste.DISLIKED, Instant.parse("2026-11-06T10:00:00Z")))

        val rows = store.observeAll().first()

        assertEquals(1, rows.size)
        assertEquals(Taste.DISLIKED, rows.single().taste)
        assertEquals(Instant.parse("2026-11-06T10:00:00Z"), rows.single().addedAt)
    }

    @Test
    fun `entries of both tastes and both sections are returned together`() = runBlocking {
        store.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))
        store.upsert(TasteEntry(bare, Taste.DISLIKED, Instant.EPOCH))
        assertEquals(setOf("tt1" to Taste.LIKED, "tt2" to Taste.DISLIKED), store.observeAll().first().map { it.title.id to it.taste }.toSet())
    }

    @Test
    fun `through the repository the newest title of each section comes first`() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
        val repository = TasteRepository(store, clock)
        repository.toggleLike(title("tt5", "Older"))
        clock.advance(Duration.ofSeconds(1))
        repository.toggleLike(title("tt6", "Newer"))
        clock.advance(Duration.ofSeconds(1))
        repository.toggleLike(bare)

        assertEquals(listOf("Newer", "Older"), repository.observe(TitleKind.TV, Taste.LIKED).first().map { it.name })
        assertEquals(listOf("Bare"), repository.observe(TitleKind.MOVIE, Taste.LIKED).first().map { it.name })
    }

    @Test
    fun `delete removes only that title and observers are told`() = runBlocking {
        store.upsert(TasteEntry(full, Taste.LIKED, Instant.EPOCH))
        store.upsert(TasteEntry(bare, Taste.DISLIKED, Instant.EPOCH))
        store.observeAll().test {
            assertEquals(2, awaitItem().size)
            store.delete("tt1")
            assertEquals(listOf("tt2"), awaitItem().map { it.title.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleting an unknown title is harmless`() = runBlocking {
        store.delete("nope")
        assertTrue(store.observeAll().first().isEmpty())
    }
}
