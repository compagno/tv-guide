package com.tvguide.app.domain.taste

import app.cash.turbine.test
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** Liked and Disliked are exclusive: a title is liked, disliked or neither, never both. Watch later is separate. */
class TasteRepositoryTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val repository = TasteRepository(InMemoryTasteStore(), clock)

    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val c = title("tt3", "C")
    private val movie = title("tt9", "Coraline", kind = TitleKind.MOVIE)

    private suspend fun liked(kind: TitleKind = TitleKind.TV) = repository.observe(kind, Taste.LIKED).first().map { it.name }
    private suspend fun disliked(kind: TitleKind = TitleKind.TV) = repository.observe(kind, Taste.DISLIKED).first().map { it.name }

    /** Adds titles one second apart so "newest first" is unambiguous. */
    private suspend fun likeInOrder(vararg titles: Title) {
        titles.forEach {
            repository.toggleLike(it)
            clock.advance(Duration.ofSeconds(1))
        }
    }

    @Test
    fun `starts with nothing liked and nothing disliked`() = runTest {
        assertTrue(liked().isEmpty())
        assertTrue(disliked().isEmpty())
        assertTrue(repository.observeIds(Taste.LIKED).first().isEmpty())
        assertTrue(repository.observeIds(Taste.DISLIKED).first().isEmpty())
    }

    @Test
    fun `liking a title adds it to Liked only`() = runTest {
        val change = repository.toggleLike(a)
        assertEquals(Taste.LIKED, change.now)
        assertEquals(listOf("A"), liked())
        assertTrue(disliked().isEmpty())
    }

    @Test
    fun `disliking a title adds it to Disliked only`() = runTest {
        val change = repository.toggleDislike(a)
        assertEquals(Taste.DISLIKED, change.now)
        assertEquals(listOf("A"), disliked())
        assertTrue(liked().isEmpty())
    }

    @Test
    fun `tapping like on a liked title removes the like`() = runTest {
        repository.toggleLike(a)
        val change = repository.toggleLike(a)
        assertNull(change.now)
        assertTrue(liked().isEmpty())
        assertTrue(disliked().isEmpty())
    }

    @Test
    fun `tapping dislike on a disliked title removes the dislike`() = runTest {
        repository.toggleDislike(a)
        val change = repository.toggleDislike(a)
        assertNull(change.now)
        assertTrue(disliked().isEmpty())
        assertTrue(liked().isEmpty())
    }

    @Test
    fun `liking a disliked title clears the dislike`() = runTest {
        repository.toggleDislike(a)
        val change = repository.toggleLike(a)
        assertEquals(Taste.LIKED, change.now)
        assertEquals(Taste.DISLIKED, change.previous?.taste)
        assertEquals(listOf("A"), liked())
        assertTrue(disliked().isEmpty())
    }

    @Test
    fun `disliking a liked title clears the like`() = runTest {
        repository.toggleLike(a)
        repository.toggleDislike(a)
        assertEquals(listOf("A"), disliked())
        assertTrue(liked().isEmpty())
    }

    @Test
    fun `a title is never in both lists after a mixed sequence of taps`() = runTest {
        repository.toggleLike(a)
        repository.toggleDislike(a)
        repository.toggleDislike(a)
        repository.toggleLike(a)
        repository.toggleLike(a)
        repository.toggleDislike(a)
        val both = repository.observeIds(Taste.LIKED).first() intersect repository.observeIds(Taste.DISLIKED).first()
        assertTrue(both.isEmpty())
        assertEquals(listOf("A"), disliked())
    }

    @Test
    fun `newest liked title comes first and each section has its own list`() = runTest {
        likeInOrder(a, b, movie)
        assertEquals(listOf("B", "A"), liked(TitleKind.TV))
        assertEquals(listOf("Coraline"), liked(TitleKind.MOVIE))
    }

    @Test
    fun `ids cover both sections`() = runTest {
        repository.toggleDislike(a)
        repository.toggleDislike(movie)
        assertEquals(setOf("tt1", "tt9"), repository.observeIds(Taste.DISLIKED).first())
    }

    @Test
    fun `undo of a like on a disliked title brings the dislike back`() = runTest {
        repository.toggleDislike(a)
        val change = repository.toggleLike(a)
        repository.undo(change)
        assertEquals(listOf("A"), disliked())
        assertTrue(liked().isEmpty())
    }

    @Test
    fun `undo of a first like leaves the title neutral`() = runTest {
        val change = repository.toggleLike(a)
        repository.undo(change)
        assertTrue(liked().isEmpty())
        assertTrue(disliked().isEmpty())
    }

    @Test
    fun `undo of a removed like returns the title at its old position`() = runTest {
        likeInOrder(a, b, c) // list is C, B, A
        val removal = repository.toggleLike(b)
        assertEquals(listOf("C", "A"), liked())
        repository.undo(removal)
        assertEquals(listOf("C", "B", "A"), liked())
    }

    @Test
    fun `undoing twice changes nothing more`() = runTest {
        repository.toggleDislike(a)
        val change = repository.toggleLike(a)
        repository.undo(change)
        repository.undo(change)
        assertEquals(listOf("A"), disliked())
        assertTrue(liked().isEmpty())
    }

    @Test
    fun `Watch later stays independent of liking and disliking`() = runTest {
        val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
        watchLater.toggle(a)

        repository.toggleLike(a)
        repository.toggleDislike(a)

        assertEquals(setOf("tt1"), watchLater.observeIds().first())
        assertEquals(setOf("tt1"), repository.observeIds(Taste.DISLIKED).first())
    }

    @Test
    fun `an observer sees the like and then its removal`() = runTest {
        repository.observe(TitleKind.TV, Taste.LIKED).test {
            assertEquals(emptyList<Title>(), awaitItem())
            repository.toggleLike(a)
            assertEquals(listOf(a), awaitItem())
            repository.toggleLike(a)
            assertEquals(emptyList<Title>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an observer of Liked sees a title leave when it is disliked`() = runTest {
        repository.toggleLike(a)
        repository.observe(TitleKind.TV, Taste.LIKED).test {
            assertEquals(listOf(a), awaitItem())
            repository.toggleDislike(a)
            assertEquals(emptyList<Title>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `undoing a like leaves another liked title alone`() = runTest {
        likeInOrder(a)
        val change = repository.toggleLike(b)
        repository.undo(change)
        assertEquals(listOf("A"), liked())
    }

    @Test
    fun `the saved title keeps its details`() = runTest {
        val detailed = title("tt7", "Silo", genres = listOf("Drama", "Sci-Fi"), rating = 8.0, year = 2023, imageUrl = "https://x/y.jpg")
        repository.toggleDislike(detailed)
        assertEquals(detailed, repository.observe(TitleKind.TV, Taste.DISLIKED).first().single())
    }
}
