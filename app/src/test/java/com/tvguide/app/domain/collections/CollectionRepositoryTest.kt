package com.tvguide.app.domain.collections

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** The rules of collections: unique names, titles kept as copies, several collections per title, undo. */
class CollectionRepositoryTest {
    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val store = InMemoryCollectionStore()
    private val repository = CollectionRepository(store, clock)

    private val show = title("tt1", "Severance", genres = listOf("Drama"))
    private val movie = title("tt2", "Dune", kind = TitleKind.MOVIE, genres = listOf("Sci-Fi"))
    private val other = title("tt3", "Heat", kind = TitleKind.MOVIE)

    private suspend fun all() = repository.observeAll().first()
    private suspend fun named(name: String) = all().first { it.name == name }
    private suspend fun create(name: String): Long = (repository.create(name) as CollectionResult.Saved).collection.id
    private suspend fun idsIn(id: Long) = all().first { it.id == id }.titles.map { it.id }
    private fun tick() = clock.advance(Duration.ofSeconds(1))

    // --- create ---

    @Test
    fun `creating saves the trimmed name and the creation time, and starts empty`() = runTest {
        val result = repository.create("  Road trip ") as CollectionResult.Saved
        assertEquals("Road trip", result.collection.name)
        assertEquals(clock.instant(), result.collection.createdAt)
        assertTrue(result.collection.titles.isEmpty())
        assertEquals(listOf("Road trip"), all().map { it.name })
    }

    @Test
    fun `creating with a bad name is rejected and nothing is saved`() = runTest {
        create("Road trip")
        assertEquals(CollectionResult.Rejected(NameProblem.DUPLICATE), repository.create("road TRIP"))
        assertEquals(CollectionResult.Rejected(NameProblem.BLANK), repository.create(" "))
        assertEquals(CollectionResult.Rejected(NameProblem.TOO_LONG), repository.create("x".repeat(41)))
        assertEquals(1, all().size)
    }

    @Test
    fun `creating with titles puts them inside, first title newest`() = runTest {
        val result = repository.create("Mix", listOf(show, movie)) as CollectionResult.Saved
        assertEquals(listOf("tt1", "tt2"), idsIn(result.collection.id))
    }

    @Test
    fun `a rejected create with titles adds nothing anywhere`() = runTest {
        create("Mix")
        repository.create("MIX", listOf(show))
        assertTrue(named("Mix").titles.isEmpty())
    }

    // --- rename ---

    @Test
    fun `renaming changes only the name`() = runTest {
        val id = create("Old name")
        repository.addTitles(id, listOf(show))
        assertTrue(repository.rename(id, " New name ") is CollectionResult.Saved)
        val renamed = all().single()
        assertEquals("New name", renamed.name)
        assertEquals(listOf("tt1"), renamed.titles.map { it.id })
    }

    @Test
    fun `renaming to another collection's name is rejected and keeps the old name`() = runTest {
        val first = create("One")
        create("Two")
        assertEquals(CollectionResult.Rejected(NameProblem.DUPLICATE), repository.rename(first, "two"))
        assertEquals("One", named("One").name)
    }

    @Test
    fun `renaming to the same name with other letter case works`() = runTest {
        val id = create("Sunday night")
        assertTrue(repository.rename(id, "SUNDAY NIGHT") is CollectionResult.Saved)
        assertEquals("SUNDAY NIGHT", all().single().name)
    }

    // --- titles ---

    @Test
    fun `a title can be in several collections and each keeps its own copy`() = runTest {
        val a = create("A")
        val b = create("B")
        repository.addTitles(a, listOf(show))
        repository.addTitles(b, listOf(show))
        assertEquals(listOf("tt1"), idsIn(a))
        assertEquals(listOf("tt1"), idsIn(b))
        repository.removeTitle(a, "tt1")
        assertEquals(emptyList<String>(), idsIn(a))
        assertEquals(listOf("tt1"), idsIn(b))
    }

    @Test
    fun `changing the copy in one collection leaves the copy in another as it was`() = runTest {
        val a = create("A")
        val b = create("B")
        repository.addTitles(a, listOf(show))
        repository.addTitles(b, listOf(show))
        val newer = show.copy(name = "Severance (renamed)", rating = 9.9)
        store.putEntry(a, CollectionEntry(newer, clock.instant()))
        assertEquals("Severance (renamed)", named("A").titles.single().name)
        assertEquals(show, named("B").titles.single())
    }

    @Test
    fun `a stored copy keeps every field of the title`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        assertEquals(show, all().single().titles.single())
    }

    @Test
    fun `adding a title that is already inside does not duplicate it and is not counted`() = runTest {
        val id = create("A")
        assertEquals(2, repository.addTitles(id, listOf(show, movie)))
        assertEquals(1, repository.addTitles(id, listOf(show, other)))
        assertEquals(setOf("tt1", "tt2", "tt3"), idsIn(id).toSet())
        assertEquals(3, idsIn(id).size)
    }

    @Test
    fun `newly added titles are on top, in the given order`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        tick()
        repository.addTitles(id, listOf(movie, other))
        assertEquals(listOf("tt2", "tt3", "tt1"), idsIn(id))
    }

    @Test
    fun `an already inside title keeps its place when added again`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        tick()
        repository.addTitles(id, listOf(movie))
        tick()
        repository.addTitles(id, listOf(show))
        assertEquals(listOf("tt2", "tt1"), idsIn(id))
    }

    @Test
    fun `titlesOf gives one section only`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show, movie, other))
        val collection = all().single()
        assertEquals(listOf("tt1"), collection.titlesOf(TitleKind.TV).map { it.id })
        assertEquals(setOf("tt2", "tt3"), collection.titlesOf(TitleKind.MOVIE).map { it.id }.toSet())
    }

    @Test
    fun `toggle adds a missing title and removes a present one`() = runTest {
        val id = create("A")
        assertTrue(repository.toggleTitle(id, show))
        assertEquals(listOf("tt1"), idsIn(id))
        assertFalse(repository.toggleTitle(id, show))
        assertEquals(emptyList<String>(), idsIn(id))
    }

    @Test
    fun `toggling a title in an unknown collection changes nothing`() = runTest {
        create("A")
        repository.toggleTitle(999L, show)
        assertTrue(all().single().titles.isEmpty())
    }

    @Test
    fun `contains finds every collection that holds the title`() = runTest {
        val a = create("A")
        create("B")
        val c = create("C")
        repository.addTitles(a, listOf(show))
        repository.addTitles(c, listOf(show, movie))
        assertEquals(setOf("A", "C"), all().filter { it.contains("tt1") }.map { it.name }.toSet())
        assertEquals(listOf("C"), all().filter { it.contains("tt2") }.map { it.name })
    }

    // --- remove with undo ---

    @Test
    fun `removing returns what is needed to undo, and undo restores the old position`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show)); tick()
        repository.addTitles(id, listOf(movie)); tick()
        repository.addTitles(id, listOf(other)) // order: other, movie, show
        val removed = repository.removeTitle(id, "tt2")
        assertNotNull(removed)
        assertEquals(listOf("tt3", "tt1"), idsIn(id))
        repository.undoRemove(removed!!)
        assertEquals(listOf("tt3", "tt2", "tt1"), idsIn(id))
    }

    @Test
    fun `removing a title that is not inside gives null and changes nothing`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        assertNull(repository.removeTitle(id, "nope"))
        assertEquals(listOf("tt1"), idsIn(id))
    }

    @Test
    fun `undo of a removal twice gives the same result as once`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        val removed = repository.removeTitle(id, "tt1")!!
        repository.undoRemove(removed)
        repository.undoRemove(removed)
        assertEquals(listOf("tt1"), idsIn(id))
    }

    @Test
    fun `undo of a removal after the collection was deleted does not bring the collection back`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        val removed = repository.removeTitle(id, "tt1")!!
        repository.delete(id)
        repository.undoRemove(removed)
        assertTrue(all().isEmpty())
    }

    // --- delete with undo ---

    @Test
    fun `deleting removes the collection and its titles but not the titles from other collections`() = runTest {
        val a = create("A")
        val b = create("B")
        repository.addTitles(a, listOf(show))
        repository.addTitles(b, listOf(show))
        repository.delete(a)
        assertEquals(listOf("B"), all().map { it.name })
        assertEquals(listOf("tt1"), idsIn(b))
    }

    @Test
    fun `undo of a delete brings back the same collection with id, name, time and titles`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show, movie))
        val before = all().single()
        val deleted = repository.delete(id)!!
        tick()
        repository.undoDelete(deleted)
        assertEquals(before.id, all().single().id)
        assertEquals(before.name, all().single().name)
        assertEquals(before.createdAt, all().single().createdAt)
        assertEquals(before.entries.toSet(), all().single().entries.toSet())
    }

    @Test
    fun `undo of a delete restores under a free name when the name was taken meanwhile`() = runTest {
        val id = create("A")
        repository.addTitles(id, listOf(show))
        val deleted = repository.delete(id)!!
        create("a") // same name in other letter case counts as taken
        repository.undoDelete(deleted)
        assertEquals(setOf("a", "A (2)"), all().map { it.name }.toSet())
        assertEquals(listOf("tt1"), idsIn(id))
    }

    @Test
    fun `the free name tries (2), then (3), and so on`() = runTest {
        val id = create("A")
        val deleted = repository.delete(id)!!
        create("A")
        create("A (2)")
        repository.undoDelete(deleted)
        assertEquals(setOf("A", "A (2)", "A (3)"), all().map { it.name }.toSet())
    }

    @Test
    fun `a restored name keeps the 40 character limit`() = runTest {
        val long = "n".repeat(40)
        val id = create(long)
        val deleted = repository.delete(id)!!
        create(long)
        repository.undoDelete(deleted)
        val restored = all().map { it.name }.first { it != long }
        assertTrue(restored.length <= 40)
        assertTrue(restored.endsWith(" (2)"))
    }

    @Test
    fun `undo of a delete keeps the original name when it is still free`() = runTest {
        val id = create("A")
        val deleted = repository.delete(id)!!
        repository.undoDelete(deleted)
        assertEquals(listOf("A"), all().map { it.name })
    }

    @Test
    fun `deleting an unknown collection gives null`() = runTest {
        assertNull(repository.delete(42L))
    }

    // --- snapshot / restore (undo of an import) ---

    @Test
    fun `restore puts the collections back exactly as in the snapshot, removing new ones`() = runTest {
        val a = create("A")
        repository.addTitles(a, listOf(show))
        val snapshot = repository.snapshot()
        repository.addTitles(a, listOf(movie))
        create("B")
        repository.rename(a, "Renamed")
        repository.restore(snapshot)
        assertEquals(snapshot.toSet(), all().toSet())
    }

    @Test
    fun `restore brings back a deleted collection`() = runTest {
        val a = create("A")
        val snapshot = repository.snapshot()
        repository.delete(a)
        repository.restore(snapshot)
        assertEquals(listOf("A"), all().map { it.name })
    }

    @Test
    fun `restore twice gives the same result as once`() = runTest {
        val a = create("A")
        repository.addTitles(a, listOf(show))
        val snapshot = repository.snapshot()
        repository.delete(a)
        repository.restore(snapshot)
        repository.restore(snapshot)
        assertEquals(snapshot.toSet(), all().toSet())
    }
}
