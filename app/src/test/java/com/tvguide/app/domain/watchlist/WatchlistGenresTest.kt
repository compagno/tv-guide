package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Test

/** Genre filter of the Watch later and Liked pages: any selected genre matches; options come from the shown section. */
class WatchlistGenresTest {
    private val drama = title("1", genres = listOf("Drama", "Crime"))
    private val comedy = title("2", genres = listOf("Comedy"))
    private val noGenres = title("3")

    private fun ids(selected: Set<String>) = WatchlistGenres.filter(listOf(drama, comedy, noGenres), selected).map { it.id }

    @Test
    fun `nothing selected keeps every title`() {
        assertEquals(listOf("1", "2", "3"), ids(emptySet()))
    }

    @Test
    fun `a title matches when it has ANY selected genre`() {
        assertEquals(listOf("1", "2"), ids(setOf("Crime", "Comedy")))
    }

    @Test
    fun `matching ignores letter case`() {
        assertEquals(listOf("1"), ids(setOf("drama")))
    }

    @Test
    fun `titles without genres never match a selection`() {
        assertEquals(emptyList<String>(), ids(setOf("Horror")))
    }

    @Test
    fun `options count titles per genre, most titles first then by name`() {
        val titles = listOf(drama, title("4", genres = listOf("Drama")), comedy)
        assertEquals(
            listOf(GenreOption("Drama", 2), GenreOption("Comedy", 1), GenreOption("Crime", 1)),
            WatchlistGenres.options(titles, selected = emptySet()),
        )
    }

    @Test
    fun `options only come from the titles given, so the other section genres never appear`() {
        val tvOnly = listOf(title("t", kind = TitleKind.TV, genres = listOf("Science-Fiction")))
        assertEquals(listOf("Science-Fiction"), WatchlistGenres.options(tvOnly, emptySet()).map { it.name })
    }

    @Test
    fun `a selected genre with no titles stays listed with count 0`() {
        val options = WatchlistGenres.options(listOf(comedy), selected = setOf("Horror"))
        assertEquals(GenreOption("Horror", 0), options.last())
    }

    @Test
    fun `a selected genre in another letter case merges with the real one`() {
        val options = WatchlistGenres.options(listOf(drama), selected = setOf("drama"))
        assertEquals(listOf(GenreOption("Crime", 1), GenreOption("Drama", 1)), options)
    }

    @Test
    fun `the same genre in different letter case is counted once`() {
        val titles = listOf(title("a", genres = listOf("sci-fi")), title("b", genres = listOf("Sci-Fi")))
        assertEquals(listOf(2), WatchlistGenres.options(titles, emptySet()).map { it.count })
    }

    @Test
    fun `count line says Showing N of M when a genre is chosen`() {
        assertEquals("Showing 4 of 7 TV shows", WatchlistGenres.countLine(shown = 4, total = 7, genreActive = true, sectionNoun = "TV shows"))
    }

    @Test
    fun `count line is just the total when nothing is chosen`() {
        assertEquals("7 movies", WatchlistGenres.countLine(shown = 7, total = 7, genreActive = false, sectionNoun = "movies"))
    }

    @Test
    fun `count line for an empty result`() {
        assertEquals("Showing 0 of 7 movies", WatchlistGenres.countLine(0, 7, true, "movies"))
    }
}
