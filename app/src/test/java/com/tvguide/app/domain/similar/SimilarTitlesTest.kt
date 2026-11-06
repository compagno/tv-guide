package com.tvguide.app.domain.similar

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "Similar shows / Similar movies" row: genre overlap decides, at most 10, hidden when there is no basis. */
class SimilarTitlesTest {
    private val source = title("tt0", "Source", genres = listOf("Drama", "Sci-Fi", "Mystery"))

    private fun ids(result: List<com.tvguide.app.domain.model.Title>) = result.map { it.id }

    @Test
    fun `more shared genres rank first`() {
        val one = title("tt1", "One", genres = listOf("Drama"))
        val three = title("tt3", "Three", genres = listOf("Mystery", "Drama", "Sci-Fi"))
        val two = title("tt2", "Two", genres = listOf("Sci-Fi", "Drama", "Comedy"))

        assertEquals(listOf("tt3", "tt2", "tt1"), ids(SimilarTitles.pick(source, listOf(one, two, three))))
    }

    @Test
    fun `equal overlap is ordered by rating then unrated then name`() {
        val high = title("tt1", "Zed", genres = listOf("Drama"), rating = 8.0)
        val low = title("tt2", "Alpha", genres = listOf("Drama"), rating = 6.0)
        val unratedB = title("tt3", "Bravo", genres = listOf("Drama"))
        val unratedA = title("tt4", "Able", genres = listOf("Drama"))

        assertEquals(listOf("tt1", "tt2", "tt4", "tt3"), ids(SimilarTitles.pick(source, listOf(unratedB, low, unratedA, high))))
    }

    @Test
    fun `titles without a shared genre are left out`() {
        val unrelated = title("tt1", "Unrelated", genres = listOf("Comedy"))
        val noGenres = title("tt2", "No genres")
        val related = title("tt3", "Related", genres = listOf("Mystery"))

        assertEquals(listOf("tt3"), ids(SimilarTitles.pick(source, listOf(unrelated, noGenres, related))))
    }

    @Test
    fun `the title itself is never listed`() {
        val itself = source.copy()
        val other = title("tt1", "Other", genres = listOf("Drama"))

        assertEquals(listOf("tt1"), ids(SimilarTitles.pick(source, listOf(itself, other))))
    }

    @Test
    fun `only titles of the same section are listed`() {
        val movie = title("tt1", "A movie", kind = TitleKind.MOVIE, genres = listOf("Drama"))
        val show = title("tt2", "A show", kind = TitleKind.TV, genres = listOf("Drama"))

        assertEquals(listOf("tt2"), ids(SimilarTitles.pick(source, listOf(movie, show))))
        val movieSource = title("tt5", "Movie source", kind = TitleKind.MOVIE, genres = listOf("Drama"))
        assertEquals(listOf("tt1"), ids(SimilarTitles.pick(movieSource, listOf(movie, show))))
    }

    @Test
    fun `a source without genres has no basis so the row is empty`() {
        val noGenres = title("tt0", "Bare")
        val candidate = title("tt1", "Candidate", genres = listOf("Drama"))

        assertTrue(SimilarTitles.pick(noGenres, listOf(candidate)).isEmpty())
    }

    @Test
    fun `no candidates gives an empty row`() {
        assertTrue(SimilarTitles.pick(source, emptyList()).isEmpty())
    }

    @Test
    fun `at most ten are listed and they are the best ten`() {
        // 12 candidates; "weak" ones share a single genre, "strong" ones share two.
        val weak = (1..4).map { title("w$it", "Weak $it", genres = listOf("Drama")) }
        val strong = (1..8).map { title("s$it", "Strong $it", genres = listOf("Drama", "Sci-Fi")) }

        val result = SimilarTitles.pick(source, weak + strong)

        assertEquals(10, result.size)
        assertTrue("all eight strong ones are in", strong.all { it in result })
        assertEquals(strong.map { it.id }.toSet(), ids(result).take(8).toSet())
    }

    @Test
    fun `genre matching ignores case and a repeated genre counts once`() {
        val shouting = title("tt1", "Shouting", genres = listOf("DRAMA", "drama", "Comedy"))
        val honest = title("tt2", "Honest", genres = listOf("Drama", "Sci-Fi"))

        // honest shares 2 genres, shouting shares only "drama" (once).
        assertEquals(listOf("tt2", "tt1"), ids(SimilarTitles.pick(source, listOf(shouting, honest))))
    }

    @Test
    fun `the same candidate listed twice appears once`() {
        val candidate = title("tt1", "Candidate", genres = listOf("Drama"))
        assertEquals(listOf("tt1"), ids(SimilarTitles.pick(source, listOf(candidate, candidate))))
    }
}
