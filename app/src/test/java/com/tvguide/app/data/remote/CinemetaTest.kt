package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

private const val HOCUS_POCUS = """
    {"id":"tt0107120","imdb_id":"tt0107120","type":"movie","name":"Hocus Pocus",
     "poster":"https://images.metahub.space/poster/medium/tt0107120/img",
     "genres":["Comedy","Family","Fantasy"],"releaseInfo":"1993","imdbRating":"6.9",
     "description":"Three witches...","links":[]}
"""

private fun meta(
    id: String = "tt1",
    name: String = "Movie",
    extra: String = "",
) = """{"id":"$id","type":"movie","name":"$name"$extra}"""

/** Movie catalogs: the same parser as for series, asked for movies. */
private fun parseMovies(json: String) = CinemetaParser.parseCatalog(json, TitleKind.MOVIE)

private fun catalog(vararg metas: String) = """{"metas":[${metas.joinToString(",")}]}"""

class CinemetaParserTest {
    @Test
    fun `maps all fields of a normal movie`() {
        assertEquals(
            listOf(
                title(
                    id = "tt0107120",
                    name = "Hocus Pocus",
                    kind = TitleKind.MOVIE,
                    service = null,
                    genres = listOf("Comedy", "Family", "Fantasy"),
                    rating = 6.9,
                    year = 1993,
                    imageUrl = "https://images.metahub.space/poster/medium/tt0107120/img",
                ),
            ),
            parseMovies(catalog(HOCUS_POCUS)),
        )
    }

    @Test
    fun `streaming service is never claimed because Cinemeta does not know it`() {
        assertNull(parseMovies(catalog(HOCUS_POCUS)).single().service)
    }

    @Test
    fun `a year range uses the first year`() {
        val t = parseMovies(catalog(meta(extra = ""","releaseInfo":"2019–2023""""))).single()
        assertEquals(2019, t.year)
    }

    @Test
    fun `missing or unreadable release info gives no year`() {
        assertNull(parseMovies(catalog(meta())).single().year)
        assertNull(parseMovies(catalog(meta(extra = ""","releaseInfo":"TBA""""))).single().year)
    }

    @Test
    fun `missing or unreadable rating gives null`() {
        assertNull(parseMovies(catalog(meta())).single().rating)
        assertNull(parseMovies(catalog(meta(extra = ""","imdbRating":"N/A""""))).single().rating)
    }

    @Test
    fun `missing genres and poster give empty list and no poster`() {
        val t = parseMovies(catalog(meta())).single()
        assertTrue(t.genres.isEmpty())
        assertNull(t.imageUrl)
    }

    @Test
    fun `entry order is kept`() {
        val result = parseMovies(catalog(meta("tt3", "C"), meta("tt1", "A"), meta("tt2", "B")))
        assertEquals(listOf("C", "A", "B"), result.map { it.name })
    }

    @Test
    fun `one broken entry does not lose the others`() {
        val noId = """{"type":"movie","name":"No id"}"""
        val result = parseMovies(catalog(meta("tt1", "Good"), noId, meta("tt2", "Also good")))
        assertEquals(listOf("Good", "Also good"), result.map { it.name })
    }

    @Test
    fun `empty or missing metas gives empty list`() {
        assertTrue(parseMovies("""{"metas":[]}""").isEmpty())
        assertTrue(parseMovies("{}").isEmpty())
    }

    @Test
    fun `text that is not a json object is reported as a parse problem`() {
        listOf("<html>oops</html>", "[]", "").forEach { bad ->
            try {
                parseMovies(bad)
                fail("expected CatalogParseException for: $bad")
            } catch (expected: CatalogParseException) {
                // expected
            }
        }
    }
}
