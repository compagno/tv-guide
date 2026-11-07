package com.tvguide.app.domain.taste

import app.cash.turbine.test
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** observeCount is derived from the same store flow as observe (no extra SQL query), so no Room test is needed.
 * The More menu shows "<n> titles" for the disliked titles of BOTH sections, live. */
class TasteCountTest {
    private val repository = TasteRepository(InMemoryTasteStore(), MutableClock(Instant.parse("2026-11-07T10:00:00Z")))
    private val show = title("tt1", "Emily in Paris")
    private val otherShow = title("tt2", "The Idol")
    private val movie = title("tt3", "Cats", kind = TitleKind.MOVIE)

    @Test
    fun `nothing disliked counts zero`() = runTest {
        repository.observeCount(Taste.DISLIKED).test { assertEquals(0, awaitItem()); cancelAndIgnoreRemainingEvents() }
    }

    @Test
    fun `shows and movies are counted together`() = runTest {
        repository.toggleDislike(show)
        repository.toggleDislike(otherShow)
        repository.toggleDislike(movie)
        repository.observeCount(Taste.DISLIKED).test { assertEquals(3, awaitItem()); cancelAndIgnoreRemainingEvents() }
    }

    @Test
    fun `liked titles are not counted as disliked`() = runTest {
        repository.toggleLike(show)
        repository.toggleDislike(movie)
        repository.observeCount(Taste.DISLIKED).test { assertEquals(1, awaitItem()); cancelAndIgnoreRemainingEvents() }
        repository.observeCount(Taste.LIKED).test { assertEquals(1, awaitItem()); cancelAndIgnoreRemainingEvents() }
    }

    @Test
    fun `the count follows dislikes, removals and a like replacing a dislike`() = runTest {
        repository.observeCount(Taste.DISLIKED).test {
            assertEquals(0, awaitItem())
            repository.toggleDislike(show)
            assertEquals(1, awaitItem())
            repository.toggleDislike(movie)
            assertEquals(2, awaitItem())
            repository.toggleLike(show) // liking clears the dislike
            assertEquals(1, awaitItem())
            repository.toggleDislike(movie) // tapping Disliked again removes it
            assertEquals(0, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
