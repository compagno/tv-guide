package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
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
import java.time.Instant

/** Round trips of [RoomCollectionStore] through a real in-memory Room database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomCollectionStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: RoomCollectionStore

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        store = RoomCollectionStore(db.collectionDao())
    }

    @After
    fun closeDatabase() = db.close()

    private val full = title(
        "tt1", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"),
        rating = 7.7, year = 2022, imageUrl = "https://x/y.jpg",
    )
    private val bare = title("tt2", "Bare", kind = TitleKind.MOVIE)
    private val created = Instant.parse("2026-11-07T10:00:00Z")
    private val added = Instant.parse("2026-11-07T11:00:00Z")

    private suspend fun all() = store.observeAll().first()

    @Test
    fun `an inserted collection is read back with its name, time and an id`() = runBlocking {
        val id = store.insert("Road trip", created)
        assertEquals(listOf(TitleCollection(id, "Road trip", created, emptyList())), all())
    }

    @Test
    fun `ids are different for different collections`() = runBlocking {
        val first = store.insert("A", created)
        val second = store.insert("B", created)
        assertTrue(first != second)
    }

    @Test
    fun `a stored title keeps its full snapshot and added time`() = runBlocking {
        val id = store.insert("A", created)
        store.putEntry(id, CollectionEntry(full, added))
        store.putEntry(id, CollectionEntry(bare, added.plusSeconds(1)))
        val entries = all().single().entries
        assertEquals(setOf(CollectionEntry(full, added), CollectionEntry(bare, added.plusSeconds(1))), entries.toSet())
    }

    @Test
    fun `putting the same title again replaces the copy`() = runBlocking {
        val id = store.insert("A", created)
        store.putEntry(id, CollectionEntry(full, added))
        store.putEntry(id, CollectionEntry(full.copy(name = "Severance 2"), added.plusSeconds(5)))
        val entry = all().single().entries.single()
        assertEquals("Severance 2", entry.title.name)
        assertEquals(added.plusSeconds(5), entry.addedAt)
    }

    @Test
    fun `the same title lives separately in two collections`() = runBlocking {
        val a = store.insert("A", created)
        val b = store.insert("B", created)
        store.putEntry(a, CollectionEntry(full, added))
        store.putEntry(b, CollectionEntry(full, added))
        store.removeEntry(a, "tt1")
        assertTrue(all().first { it.id == a }.entries.isEmpty())
        assertEquals(1, all().first { it.id == b }.entries.size)
    }

    @Test
    fun `rename changes only the name`() = runBlocking {
        val id = store.insert("Old", created)
        store.putEntry(id, CollectionEntry(full, added))
        store.rename(id, "New")
        val collection = all().single()
        assertEquals("New", collection.name)
        assertEquals(created, collection.createdAt)
        assertEquals(1, collection.entries.size)
    }

    @Test
    fun `delete removes the collection and its titles`() = runBlocking {
        val a = store.insert("A", created)
        val b = store.insert("B", created)
        store.putEntry(a, CollectionEntry(full, added))
        store.putEntry(b, CollectionEntry(full, added))
        store.delete(a)
        assertEquals(listOf("B"), all().map { it.name })
        assertEquals(1, all().single().entries.size)
    }

    @Test
    fun `upsert of a whole collection restores the id, time and titles`() = runBlocking {
        val id = store.insert("A", created)
        store.putEntry(id, CollectionEntry(full, added))
        val before = all().single()
        store.delete(id)
        store.upsert(before)
        assertEquals(before.id, all().single().id)
        assertEquals(before.entries.toSet(), all().single().entries.toSet())
    }

    @Test
    fun `upsert replaces the titles of an existing collection`() = runBlocking {
        val id = store.insert("A", created)
        store.putEntry(id, CollectionEntry(full, added))
        store.upsert(TitleCollection(id, "A", created, listOf(CollectionEntry(bare, added))))
        assertEquals(listOf("tt2"), all().single().entries.map { it.title.id })
    }

    @Test
    fun `changes are delivered to a running observer`() = runBlocking {
        val id = store.insert("A", created)
        val flow = store.observeAll()
        assertEquals(0, flow.first().single().entries.size)
        store.putEntry(id, CollectionEntry(full, added))
        assertEquals(1, flow.first().single().entries.size)
    }
}
