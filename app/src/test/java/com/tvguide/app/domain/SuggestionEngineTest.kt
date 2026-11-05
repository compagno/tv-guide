package com.tvguide.app.domain

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.suggest.SuggestionEngine
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionEngineTest {
    private val severance = title("tv1", "Severance", genres = listOf("Drama", "Sci-Fi", "Mystery"))
    private val bear = title("tv2", "The Bear", genres = listOf("Drama", "Comedy"))

    private fun suggest(
        catalog: List<com.tvguide.app.domain.model.Title>,
        favourites: List<com.tvguide.app.domain.model.Title>,
        filters: Filters = Filters.NONE,
    ) = SuggestionEngine.suggest(catalog, favourites, filters)

    @Test
    fun `no favourites means no suggestions`() {
        assertTrue(suggest(listOf(severance, bear), emptyList()).isEmpty())
    }

    @Test
    fun `favourites are never suggested back`() {
        val result = suggest(listOf(severance, bear), listOf(severance))
        assertEquals(listOf("The Bear"), result.map { it.title.name })
    }

    @Test
    fun `a favourite is excluded by id even if the catalog copy differs`() {
        val staleCopy = severance.copy(rating = 9.9)
        assertTrue(suggest(listOf(staleCopy), listOf(severance)).isEmpty())
    }

    @Test
    fun `titles sharing no genre are not suggested`() {
        val western = title("tv3", "Deadwood", genres = listOf("Western"))
        assertTrue(suggest(listOf(western), listOf(severance)).isEmpty())
    }

    @Test
    fun `titles without genres are never suggested`() {
        assertTrue(suggest(listOf(title("tv3", "Mystery box")), listOf(severance)).isEmpty())
    }

    @Test
    fun `a favourite without genres explains nothing`() {
        assertTrue(suggest(listOf(bear), listOf(title("tv9", "No genres"))).isEmpty())
    }

    @Test
    fun `genre comparison ignores case`() {
        val candidate = title("tv3", "Dark", genres = listOf("sci-fi"))
        assertEquals(1, suggest(listOf(candidate), listOf(severance)).size)
    }

    @Test
    fun `the reason names the favourite that matched`() {
        val result = suggest(listOf(bear), listOf(severance)).single()
        assertEquals(severance, result.becauseOf)
    }

    @Test
    fun `the reason is the favourite sharing the most genres`() {
        val candidate = title("tv3", "Silo", genres = listOf("Sci-Fi", "Mystery"))
        val comedy = title("tv4", "Hacks", genres = listOf("Comedy", "Sci-Fi"))
        // severance shares Sci-Fi + Mystery (2), comedy shares only Sci-Fi (1)
        val result = suggest(listOf(candidate), listOf(comedy, severance)).single()
        assertEquals(severance, result.becauseOf)
    }

    @Test
    fun `on a tie the earliest favourite is the reason`() {
        val candidate = title("tv3", "X", genres = listOf("Drama"))
        val result = suggest(listOf(candidate), listOf(bear, severance)).single()
        assertEquals(bear, result.becauseOf)
    }

    @Test
    fun `more shared genres rank first`() {
        val strong = title("tv3", "Strong", genres = listOf("Drama", "Sci-Fi"), rating = 5.0)
        val weak = title("tv4", "Weak", genres = listOf("Drama"), rating = 9.0)
        assertEquals(listOf("Strong", "Weak"), suggest(listOf(weak, strong), listOf(severance)).map { it.title.name })
    }

    @Test
    fun `equal overlap ranks by rating then by name`() {
        val high = title("tv3", "Zed", genres = listOf("Drama"), rating = 8.0)
        val lowA = title("tv4", "Alpha", genres = listOf("Drama"), rating = 6.0)
        val lowB = title("tv5", "Beta", genres = listOf("Drama"), rating = 6.0)
        val unrated = title("tv6", "Aaa", genres = listOf("Drama"), rating = null)
        val names = suggest(listOf(unrated, lowB, high, lowA), listOf(severance)).map { it.title.name }
        assertEquals(listOf("Zed", "Alpha", "Beta", "Aaa"), names)
    }

    @Test
    fun `suggestions obey the filters`() {
        val onNetflix = title("tv3", "Dark", service = Service.NETFLIX, genres = listOf("Drama"))
        val onHulu = title("tv4", "Hacks", service = Service.HULU, genres = listOf("Drama"))
        val result = suggest(listOf(onNetflix, onHulu), listOf(severance), Filters(services = setOf(Service.HULU)))
        assertEquals(listOf("Hacks"), result.map { it.title.name })
    }

    @Test
    fun `favourites are not filtered when they explain a suggestion`() {
        // The favourite is on Apple TV+, the filter is Hulu: the favourite still explains the Hulu title.
        val favourite = severance.copy(service = Service.APPLE_TV_PLUS)
        val onHulu = title("tv4", "Hacks", service = Service.HULU, genres = listOf("Drama"))
        val result = suggest(listOf(onHulu), listOf(favourite), Filters(services = setOf(Service.HULU)))
        assertEquals(favourite, result.single().becauseOf)
    }
}
