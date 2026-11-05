package com.tvguide.app.domain.ranking

import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TopRankingTest {
    private val today = LocalDate.of(2026, 11, 5)

    private fun ranked(vararg titles: com.tvguide.app.domain.model.Title) = TopRanking.rank(titles.toList(), today).map { it.name }

    @Test
    fun `higher popularity comes first even with a lower rating`() {
        val popular = title("a", "Popular", popularity = 90, rating = 5.0)
        val rated = title("b", "Rated", popularity = 50, rating = 9.5)
        assertEquals(listOf("Popular", "Rated"), ranked(rated, popular))
    }

    @Test
    fun `equal popularity is decided by rating`() {
        val good = title("a", "Good", popularity = 70, rating = 8.0)
        val ok = title("b", "Ok", popularity = 70, rating = 6.0)
        assertEquals(listOf("Good", "Ok"), ranked(ok, good))
    }

    @Test
    fun `equal popularity and rating is decided by the newer premiere`() {
        val newer = title("a", "Newer", popularity = 70, rating = 7.0, premiered = "2025-05-01")
        val older = title("b", "Older", popularity = 70, rating = 7.0, premiered = "2020-01-01")
        assertEquals(listOf("Newer", "Older"), ranked(older, newer))
    }

    @Test
    fun `missing values go last at every level`() {
        val noPopularity = title("a", "NoPop", rating = 9.9)
        val noRating = title("b", "NoRating", popularity = 10)
        val full = title("c", "Full", popularity = 10, rating = 1.0)
        assertEquals(listOf("Full", "NoRating", "NoPop"), ranked(noPopularity, noRating, full))
    }

    @Test
    fun `no popularity at all ranks by rating like before`() {
        val a = title("a", "A", rating = 6.0)
        val b = title("b", "B", rating = 8.0)
        val c = title("c", "C", rating = null)
        assertEquals(listOf("B", "A", "C"), ranked(a, c, b))
    }

    @Test
    fun `fully equal titles keep their order`() {
        assertEquals(listOf("X", "Y", "Z"), ranked(title("1", "X"), title("2", "Y"), title("3", "Z")))
    }

    @Test
    fun `ended shows are not relevant and running or unaired ones are`() {
        assertFalse(TopRanking.isRelevant(title("a", isEnded = true), today))
        assertTrue(TopRanking.isRelevant(title("b", isEnded = false), today))
    }

    @Test
    fun `a show that premiered today or earlier is relevant`() {
        assertTrue(TopRanking.isRelevant(title("a", premiered = "2026-11-05"), today))
        assertTrue(TopRanking.isRelevant(title("b", premiered = "2026-11-04"), today))
    }

    @Test
    fun `a show that has not premiered yet is not relevant`() {
        assertFalse(TopRanking.isRelevant(title("a", premiered = "2026-11-06"), today))
        assertFalse(TopRanking.isRelevant(title("b", premiered = "2027-01-22"), today))
    }

    @Test
    fun `a show without a premiere date is not relevant`() {
        assertFalse(TopRanking.isRelevant(title("a", premiered = null), today))
    }

    @Test
    fun `rank drops unaired and undated shows`() {
        val aired = title("a", "Aired", popularity = 1)
        val future = title("b", "Future", popularity = 99, premiered = "2027-01-22")
        val undated = title("c", "Undated", popularity = 98, premiered = null)
        assertEquals(listOf("Aired"), ranked(future, undated, aired))
    }

    @Test
    fun `rank drops ended shows`() {
        val running = title("a", "Running", popularity = 10)
        val ended = title("b", "Ended", popularity = 99, isEnded = true)
        assertEquals(listOf("Running"), ranked(ended, running))
    }

    @Test
    fun `comparator sorts the same way as rank`() {
        val low = title("a", "Low", popularity = 1)
        val high = title("b", "High", popularity = 2)
        assertEquals(listOf("High", "Low"), listOf(low, high).sortedWith(TopRanking.comparator).map { it.name })
    }
}
