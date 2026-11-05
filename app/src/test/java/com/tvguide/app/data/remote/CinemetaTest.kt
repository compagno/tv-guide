package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaCatalogSource
import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.FakeCinemetaApi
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
            CinemetaParser.parseMovies(catalog(HOCUS_POCUS)),
        )
    }

    @Test
    fun `streaming service is never claimed because Cinemeta does not know it`() {
        assertNull(CinemetaParser.parseMovies(catalog(HOCUS_POCUS)).single().service)
    }

    @Test
    fun `a year range uses the first year`() {
        val t = CinemetaParser.parseMovies(catalog(meta(extra = ""","releaseInfo":"2019–2023""""))).single()
        assertEquals(2019, t.year)
    }

    @Test
    fun `missing or unreadable release info gives no year`() {
        assertNull(CinemetaParser.parseMovies(catalog(meta())).single().year)
        assertNull(CinemetaParser.parseMovies(catalog(meta(extra = ""","releaseInfo":"TBA""""))).single().year)
    }

    @Test
    fun `missing or unreadable rating gives null`() {
        assertNull(CinemetaParser.parseMovies(catalog(meta())).single().rating)
        assertNull(CinemetaParser.parseMovies(catalog(meta(extra = ""","imdbRating":"N/A""""))).single().rating)
    }

    @Test
    fun `missing genres and poster give empty list and no poster`() {
        val t = CinemetaParser.parseMovies(catalog(meta())).single()
        assertTrue(t.genres.isEmpty())
        assertNull(t.imageUrl)
    }

    @Test
    fun `entry order is kept`() {
        val result = CinemetaParser.parseMovies(catalog(meta("tt3", "C"), meta("tt1", "A"), meta("tt2", "B")))
        assertEquals(listOf("C", "A", "B"), result.map { it.name })
    }

    @Test
    fun `one broken entry does not lose the others`() {
        val noId = """{"type":"movie","name":"No id"}"""
        val result = CinemetaParser.parseMovies(catalog(meta("tt1", "Good"), noId, meta("tt2", "Also good")))
        assertEquals(listOf("Good", "Also good"), result.map { it.name })
    }

    @Test
    fun `empty or missing metas gives empty list`() {
        assertTrue(CinemetaParser.parseMovies("""{"metas":[]}""").isEmpty())
        assertTrue(CinemetaParser.parseMovies("{}").isEmpty())
    }

    @Test
    fun `text that is not a json object is reported as a parse problem`() {
        listOf("<html>oops</html>", "[]", "").forEach { bad ->
            try {
                CinemetaParser.parseMovies(bad)
                fail("expected CatalogParseException for: $bad")
            } catch (expected: CatalogParseException) {
                // expected
            }
        }
    }
}

class CinemetaCatalogSourceTest {
    @Test
    fun `top request asks for the general list`() = runTest {
        val api = FakeCinemetaApi(answers = mapOf(null to catalog(meta("tt1", "A"))))
        val result = CinemetaCatalogSource(api).fetch(ScanRequest.MovieTop)
        assertEquals(listOf<String?>(null), api.requestedGenres)
        assertEquals(listOf("A"), result.map { it.name })
    }

    @Test
    fun `genre request asks only for that genre`() = runTest {
        val api = FakeCinemetaApi(answers = mapOf("Horror" to catalog(meta("tt9", "Scream"))))
        val result = CinemetaCatalogSource(api).fetch(ScanRequest.MovieGenre("Horror"))
        assertEquals(listOf<String?>("Horror"), api.requestedGenres)
        assertEquals(listOf("Scream"), result.map { it.name })
    }

    @Test
    fun `popularity order from the server is kept`() = runTest {
        val api = FakeCinemetaApi(
            answers = mapOf(null to catalog(
                meta("tt1", "Popular", ""","imdbRating":"5.0""""),
                meta("tt2", "Less popular", ""","imdbRating":"9.0""""),
            )),
        )
        val result = CinemetaCatalogSource(api).fetch(ScanRequest.MovieTop)
        assertEquals(listOf("Popular", "Less popular"), result.map { it.name })
    }

    @Test
    fun `tv requests are rejected`() = runTest {
        try {
            CinemetaCatalogSource(FakeCinemetaApi()).fetch(ScanRequest.TvService(Service.HULU))
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `network errors reach the caller`() = runTest {
        try {
            CinemetaCatalogSource(FakeCinemetaApi(error = IOException("offline"))).fetch(ScanRequest.MovieTop)
            fail("expected IOException")
        } catch (expected: IOException) {
            // expected
        }
    }
}
