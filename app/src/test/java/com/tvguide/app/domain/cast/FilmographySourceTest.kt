package com.tvguide.app.domain.cast

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeMovieCreditsSource
import com.tvguide.app.testutil.FakeTvCreditsSource
import com.tvguide.app.testutil.movieCredit
import com.tvguide.app.testutil.tvCredit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Joins the TVmaze and Wikidata answers and passes the identity confirmation on. */
class FilmographySourceTest {
    private val tvOrigin = TitleRef("tt1", TitleKind.TV)
    private val movieOrigin = TitleRef("tt9", TitleKind.MOVIE)
    private val show = tvCredit("tt1", "Silo")
    private val film = movieCredit("tt7", "A Film")

    @Test
    fun `both sections are returned`() = runTest {
        val source = FilmographySource(FakeTvCreditsSource(TvCredits(listOf(show), true, 5L)), FakeMovieCreditsSource(listOf(film)))
        val credits = source.fetch(PersonRef("Ann", 5L), tvOrigin)
        assertEquals(PersonCredits(listOf(show), listOf(film), tvFound = true), credits)
    }

    @Test
    fun `a person TVmaze could not confirm gives tvFound false and still the movies`() = runTest {
        val source = FilmographySource(FakeTvCreditsSource(TvCredits(emptyList(), false, null)), FakeMovieCreditsSource(listOf(film)))
        val credits = source.fetch(PersonRef("Ann"), movieOrigin)
        assertFalse(credits.tvFound)
        assertEquals(listOf(film), credits.movies)
    }

    @Test
    fun `TVmaze confirmation of a TV origin is passed to the movie source`() = runTest {
        val movies = FakeMovieCreditsSource()
        FilmographySource(FakeTvCreditsSource(TvCredits(listOf(show), true, 5L)), movies).fetch(PersonRef("Ann"), tvOrigin)
        assertEquals(listOf(true), movies.confirmedFlags)
    }

    @Test
    fun `without a confirmed TVmaze person the movie source is told it is not confirmed`() = runTest {
        val movies = FakeMovieCreditsSource()
        FilmographySource(FakeTvCreditsSource(TvCredits(emptyList(), false, null)), movies).fetch(PersonRef("Ann"), tvOrigin)
        assertEquals(listOf(false), movies.confirmedFlags)
    }

    @Test
    fun `a movie origin never counts as TVmaze confirmed`() = runTest {
        val movies = FakeMovieCreditsSource()
        FilmographySource(FakeTvCreditsSource(TvCredits(listOf(show), true, 5L)), movies).fetch(PersonRef("Ann", 5L), movieOrigin)
        assertEquals(listOf(false), movies.confirmedFlags)
    }

    @Test
    fun `a failing source is not hidden`() = runTest {
        val source = FilmographySource(
            FakeTvCreditsSource(TvCredits(listOf(show), true, 5L)),
            FakeMovieCreditsSource(failWith = IOException("down")),
        )
        val result = runCatching { source.fetch(PersonRef("Ann", 5L), tvOrigin) }
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun `a failing TV source is not hidden and the movie source is not asked`() = runTest {
        val movies = FakeMovieCreditsSource(listOf(film))
        val source = FilmographySource(FakeTvCreditsSource(TvCredits(emptyList(), false, null), failWith = IOException("tvmaze")), movies)
        val result = runCatching { source.fetch(PersonRef("Ann"), tvOrigin) }
        assertTrue(result.exceptionOrNull() is IOException)
        assertTrue(movies.confirmedFlags.isEmpty())
    }
}
