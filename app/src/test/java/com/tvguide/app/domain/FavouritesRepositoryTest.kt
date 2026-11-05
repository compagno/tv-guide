package com.tvguide.app.domain

import app.cash.turbine.test
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.InMemoryFavouritesStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class FavouritesRepositoryTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val repository = FavouritesRepository(InMemoryFavouritesStore(), clock)

    private val a = title("tv1", "A")
    private val b = title("tv2", "B")
    private val c = title("tv3", "C")
    private val movie = title("tt1", "Coraline", kind = TitleKind.MOVIE)

    /** Adds titles one second apart so "newest first" is unambiguous. */
    private suspend fun addInOrder(vararg titles: com.tvguide.app.domain.model.Title) {
        titles.forEach {
            repository.toggle(it)
            clock.advance(Duration.ofSeconds(1))
        }
    }

    private suspend fun names(kind: TitleKind = TitleKind.TV) = repository.observe(kind).first().map { it.name }

    @Test
    fun `starts empty`() = runTest {
        assertTrue(repository.observe(TitleKind.TV).first().isEmpty())
        assertTrue(repository.observeIds().first().isEmpty())
    }

    @Test
    fun `toggle on adds the title and reports an addition`() = runTest {
        val change = repository.toggle(a)
        assertTrue(change.added)
        assertEquals(a, change.title)
        assertEquals(listOf(a), repository.observe(TitleKind.TV).first())
    }

    @Test
    fun `toggle on again removes the title and reports a removal`() = runTest {
        repository.toggle(a)
        val change = repository.toggle(a)
        assertFalse(change.added)
        assertTrue(repository.observe(TitleKind.TV).first().isEmpty())
    }

    @Test
    fun `newest favourite comes first`() = runTest {
        addInOrder(a, b, c)
        assertEquals(listOf("C", "B", "A"), names())
    }

    @Test
    fun `each section only lists its own favourites`() = runTest {
        addInOrder(a, movie)
        assertEquals(listOf("A"), names(TitleKind.TV))
        assertEquals(listOf("Coraline"), names(TitleKind.MOVIE))
    }

    @Test
    fun `ids cover both sections`() = runTest {
        addInOrder(a, movie)
        assertEquals(setOf("tv1", "tt1"), repository.observeIds().first())
    }

    @Test
    fun `the saved title keeps its details`() = runTest {
        val detailed = title("tv9", "Silo", genres = listOf("Drama", "Sci-Fi"), rating = 8.0, year = 2023, imageUrl = "https://x/y.jpg")
        repository.toggle(detailed)
        assertEquals(detailed, repository.observe(TitleKind.TV).first().single())
    }

    @Test
    fun `observers see changes as they happen`() = runTest {
        repository.observe(TitleKind.TV).test {
            assertEquals(emptyList<Any>(), awaitItem())
            repository.toggle(a)
            assertEquals(listOf(a), awaitItem())
            repository.toggle(a)
            assertEquals(emptyList<Any>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `undo of an addition removes the title again`() = runTest {
        val change = repository.toggle(a)
        repository.undo(change)
        assertTrue(repository.observe(TitleKind.TV).first().isEmpty())
    }

    @Test
    fun `undo of a removal brings the title back at its old position`() = runTest {
        addInOrder(a, b, c) // list is C, B, A
        val removal = repository.toggle(b)
        assertEquals(listOf("C", "A"), names())

        repository.undo(removal)

        assertEquals(listOf("C", "B", "A"), names())
    }

    @Test
    fun `undoing twice does not duplicate or remove anything`() = runTest {
        addInOrder(a)
        val removal = repository.toggle(a)
        repository.undo(removal)
        repository.undo(removal)
        assertEquals(listOf("A"), names())

        val addition = repository.toggle(b)
        repository.undo(addition)
        repository.undo(addition)
        assertEquals(listOf("A"), names())
    }

    @Test
    fun `undo of an addition leaves other favourites alone`() = runTest {
        addInOrder(a)
        val change = repository.toggle(b)
        repository.undo(change)
        assertEquals(listOf("A"), names())
    }
}
