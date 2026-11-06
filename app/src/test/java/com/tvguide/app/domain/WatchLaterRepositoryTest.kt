package com.tvguide.app.domain

import app.cash.turbine.test
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryFavouritesStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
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

/** Watch later follows the same rules as Favourites, but is a completely separate list. */
class WatchLaterRepositoryTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val favourites = FavouritesRepository(InMemoryFavouritesStore(), clock)

    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val c = title("tt3", "C")
    private val movie = title("tt9", "Coraline", kind = TitleKind.MOVIE)

    /** Adds titles one second apart so "newest first" is unambiguous. */
    private suspend fun addInOrder(vararg titles: Title) {
        titles.forEach {
            watchLater.toggle(it)
            clock.advance(Duration.ofSeconds(1))
        }
    }

    private suspend fun names(kind: TitleKind = TitleKind.TV) = watchLater.observe(kind).first().map { it.name }

    @Test
    fun `starts empty`() = runTest {
        assertTrue(watchLater.observe(TitleKind.TV).first().isEmpty())
        assertTrue(watchLater.observeIds().first().isEmpty())
    }

    @Test
    fun `toggle on adds the title and reports an addition`() = runTest {
        val change = watchLater.toggle(a)
        assertTrue(change.added)
        assertEquals(a, change.title)
        assertEquals(listOf(a), watchLater.observe(TitleKind.TV).first())
    }

    @Test
    fun `toggle on again removes the title and reports a removal`() = runTest {
        watchLater.toggle(a)
        val change = watchLater.toggle(a)
        assertFalse(change.added)
        assertTrue(watchLater.observe(TitleKind.TV).first().isEmpty())
    }

    @Test
    fun `newest title comes first`() = runTest {
        addInOrder(a, b, c)
        assertEquals(listOf("C", "B", "A"), names())
    }

    @Test
    fun `each section only lists its own titles and ids cover both`() = runTest {
        addInOrder(a, movie)
        assertEquals(listOf("A"), names(TitleKind.TV))
        assertEquals(listOf("Coraline"), names(TitleKind.MOVIE))
        assertEquals(setOf("tt1", "tt9"), watchLater.observeIds().first())
    }

    @Test
    fun `observers see changes as they happen`() = runTest {
        watchLater.observe(TitleKind.TV).test {
            assertEquals(emptyList<Title>(), awaitItem())
            watchLater.toggle(a)
            assertEquals(listOf(a), awaitItem())
            watchLater.toggle(a)
            assertEquals(emptyList<Title>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `undo of an addition removes the title again`() = runTest {
        val change = watchLater.toggle(a)
        watchLater.undo(change)
        assertTrue(watchLater.observe(TitleKind.TV).first().isEmpty())
    }

    @Test
    fun `undo of a removal brings the title back at its old position`() = runTest {
        addInOrder(a, b, c) // list is C, B, A
        val removal = watchLater.toggle(b)
        assertEquals(listOf("C", "A"), names())

        watchLater.undo(removal)

        assertEquals(listOf("C", "B", "A"), names())
    }

    @Test
    fun `undoing twice does not duplicate or remove anything`() = runTest {
        addInOrder(a)
        val removal = watchLater.toggle(a)
        watchLater.undo(removal)
        watchLater.undo(removal)
        assertEquals(listOf("A"), names())
    }

    // ---- independence from Favourites ----

    @Test
    fun `adding to watch later does not add to favourites`() = runTest {
        watchLater.toggle(a)
        assertTrue(favourites.observe(TitleKind.TV).first().isEmpty())
        assertTrue(favourites.observeIds().first().isEmpty())
    }

    @Test
    fun `a title can be on both lists and leaving one keeps the other`() = runTest {
        watchLater.toggle(a)
        favourites.toggle(a)
        assertEquals(listOf("A"), names())
        assertEquals(setOf("tt1"), favourites.observeIds().first())

        favourites.toggle(a) // un-favourite
        assertEquals("watch later keeps it", listOf("A"), names())

        favourites.toggle(a)
        watchLater.toggle(a) // leave watch later
        assertEquals("favourites keeps it", setOf("tt1"), favourites.observeIds().first())
        assertTrue(watchLater.observeIds().first().isEmpty())
    }
}
