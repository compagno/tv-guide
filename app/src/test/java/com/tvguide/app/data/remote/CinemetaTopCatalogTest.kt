package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaCatalogApi
import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/** Shapes copied from real answers of v3-cinemeta.strem.io (checked 2026-11-05). */
private const val NOCTURNE_SERIES = """
    {"imdb_id":"tt26598805","id":"tt26598805","type":"series","name":"Nocturne",
     "genre":["Crime","Drama","Thriller"],"genres":["Crime","Drama","Thriller"],
     "country":"United States","status":"Continuing","released":"2026-10-30T00:00:00.000Z",
     "year":"2026–","releaseInfo":"2026–","imdbRating":"",
     "poster":"https://images.metahub.space/poster/small/tt26598805/img"}
"""

private fun catalog(vararg metas: String) = """{"metas":[${metas.joinToString(",")}]}"""

private fun fakeMeta(n: Int) = """{"imdb_id":"tt$n","type":"series","name":"Show $n"}"""

/** A full catalog page of [count] distinct shows numbered from [first]. */
private fun page(first: Int, count: Int = 50) = catalog(*(first until first + count).map { fakeMeta(it) }.toTypedArray())

class CinemetaCatalogParserTest {
    @Test
    fun `maps all fields of a continuing series`() {
        assertEquals(
            listOf(
                title(
                    id = "tt26598805",
                    name = "Nocturne",
                    kind = TitleKind.TV,
                    service = null,
                    genres = listOf("Crime", "Drama", "Thriller"),
                    imageUrl = "https://images.metahub.space/poster/small/tt26598805/img",
                    year = 2026,
                    rating = null, // Cinemeta sends "" for unrated titles
                    premiered = "2026-10-30",
                    isEnded = false,
                ).copy(country = "United States"),
            ),
            CinemetaParser.parseCatalog(catalog(NOCTURNE_SERIES), TitleKind.TV),
        )
    }

    @Test
    fun `status Ended marks the series as ended`() {
        val ended = """{"imdb_id":"tt1","name":"Gone","status":"Ended","released":"2010-01-01T00:00:00.000Z"}"""
        assertEquals(true, CinemetaParser.parseCatalog(catalog(ended), TitleKind.TV).single().isEnded)
    }

    @Test
    fun `a series without a release date has no premiere so it stays hidden from the top rows`() {
        val undated = """{"imdb_id":"tt1","name":"Someday","status":"Continuing"}"""
        assertNull(CinemetaParser.parseCatalog(catalog(undated), TitleKind.TV).single().premiered)
    }

    @Test
    fun `a rating text is read as a number`() {
        val rated = """{"imdb_id":"tt1","name":"Rated","imdbRating":"8.6"}"""
        assertEquals(8.6, CinemetaParser.parseCatalog(catalog(rated), TitleKind.TV).single().rating!!, 0.0)
    }

    @Test
    fun `movies get kind movie and keep their release date`() {
        val movie = """{"imdb_id":"tt0107120","name":"Hocus Pocus","released":"1993-07-16T00:00:00.000Z","country":"United States"}"""
        val parsed = CinemetaParser.parseCatalog(catalog(movie), TitleKind.MOVIE).single()
        assertEquals(TitleKind.MOVIE, parsed.kind)
        assertEquals("1993-07-16", parsed.premiered)
        assertEquals("United States", parsed.country)
    }

    @Test
    fun `a movie without a release date has no premiere`() {
        val movie = """{"imdb_id":"tt1","name":"Undated","year":"2020"}"""
        assertNull(CinemetaParser.parseCatalog(catalog(movie), TitleKind.MOVIE).single().premiered)
    }

    @Test
    fun `a movie with a year-only release keeps it year-only`() {
        val movie = """{"imdb_id":"tt1","name":"Yearly","released":"2019"}"""
        assertEquals("2019", CinemetaParser.parseCatalog(catalog(movie), TitleKind.MOVIE).single().premiered)
    }

    @Test
    fun `falls back to id when imdb_id is missing and skips entries with neither or without a name`() {
        val onlyId = """{"id":"tt2","name":"Only id"}"""
        val noId = """{"name":"No id"}"""
        val noName = """{"imdb_id":"tt3"}"""
        assertEquals(
            listOf("tt2"),
            CinemetaParser.parseCatalog(catalog(onlyId, noId, noName), TitleKind.TV).map { it.id },
        )
    }

    @Test
    fun `a release range uses the first year`() {
        val range = """{"imdb_id":"tt1","name":"Range","releaseInfo":"2019–2022"}"""
        assertEquals(2019, CinemetaParser.parseCatalog(catalog(range), TitleKind.TV).single().year)
    }

    @Test
    fun `reads genres from the singular genre field when genres is missing`() {
        val onlyGenre = """{"imdb_id":"tt1","name":"Old style","genre":["Comedy","Family"]}"""
        assertEquals(listOf("Comedy", "Family"), CinemetaParser.parseCatalog(catalog(onlyGenre), TitleKind.TV).single().genres)
    }

    @Test
    fun `an empty catalog gives an empty list and invalid json is reported`() {
        assertEquals(emptyList<Title>(), CinemetaParser.parseCatalog("""{"metas":[]}""", TitleKind.TV))
        try {
            CinemetaParser.parseCatalog("<html>403</html>", TitleKind.TV)
            fail("expected CatalogParseException")
        } catch (expected: CatalogParseException) {
            // ok
        }
    }
}

class CinemetaSearchParserTest {
    private val searchAnswer = """
        {"metas":[
          {"id":"tt11280740","imdb_id":"tt11280740","type":"series","name":"Severance","releaseInfo":"2022",
           "poster":"https://images.metahub.space/poster/small/tt11280740/img"},
          {"id":"tt10963038","imdb_id":"tt10963038","type":"series","name":"Severance","releaseInfo":"2019"}
        ]}
    """

    @Test
    fun `search hits carry id name poster and year but no genres yet`() {
        val hits = CinemetaParser.parseSearchResults(searchAnswer, TitleKind.TV)
        assertEquals(listOf("tt11280740", "tt10963038"), hits.map { it.id })
        assertEquals(2022, hits[0].year)
        assertEquals("https://images.metahub.space/poster/small/tt11280740/img", hits[0].imageUrl)
        assertNull(hits[1].imageUrl)
        assertEquals(emptyList<String>(), hits[0].genres)
    }

    @Test
    fun `meta answer gives genres rating country status and release date`() {
        val metaAnswer = """
            {"meta":{"id":"tt11280740","imdb_id":"tt11280740","type":"series","name":"Severance",
             "genres":["Drama","Mystery","Sci-Fi"],"imdbRating":"8.6","country":"United States",
             "status":"Continuing","released":"2022-02-18T00:00:00.000Z","year":"2022–",
             "poster":"https://images.metahub.space/poster/small/tt11280740/img"}}
        """
        val parsed = CinemetaParser.parseMeta(metaAnswer, TitleKind.TV)!!
        assertEquals(listOf("Drama", "Mystery", "Sci-Fi"), parsed.genres)
        assertEquals(8.6, parsed.rating!!, 0.0)
        assertEquals("United States", parsed.country)
        assertEquals("2022-02-18", parsed.premiered)
        assertEquals(false, parsed.isEnded)
    }

    @Test
    fun `meta answer without a meta object gives null`() {
        assertNull(CinemetaParser.parseMeta("{}", TitleKind.TV))
    }
}

/** Fake API: answers by skip value; remembers every call. */
private class FakeCatalogApi(
    private val pages: Map<Int, String> = emptyMap(),
    private val error: Throwable? = null,
) : CinemetaCatalogApi {
    val calls = mutableListOf<Triple<TitleKind, String?, Int>>()
    override suspend fun top(kind: TitleKind, genre: String?, skip: Int): String {
        calls += Triple(kind, genre, skip)
        error?.let { throw it }
        return pages[skip] ?: """{"metas":[]}"""
    }
}

class CinemetaTopSourceTest {
    @Test
    fun `reads three pages of 50 in order`() = runTest {
        val api = FakeCatalogApi(mapOf(0 to page(0), 50 to page(50), 100 to page(100), 150 to page(150)))
        val result = CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null))
        assertEquals(listOf(0, 50, 100), api.calls.map { it.third })
        assertEquals((0 until 150).map { "tt$it" }, result.map { it.id })
    }

    @Test
    fun `asks for the requested section and genre`() = runTest {
        val api = FakeCatalogApi(mapOf(0 to page(0)))
        CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.MOVIE, "Horror"))
        assertEquals(TitleKind.MOVIE, api.calls.first().first)
        assertEquals("Horror", api.calls.first().second)
    }

    @Test
    fun `a short page does not stop the fetch, only an empty page does`() = runTest {
        // Cinemeta sends 45-49 entries on some pages mid-catalog and the list continues.
        val api = FakeCatalogApi(mapOf(0 to page(0), 50 to page(50, count = 20), 100 to page(100, count = 0)))
        val result = CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null))
        assertEquals(listOf(0, 50, 100), api.calls.map { it.third })
        assertEquals(70, result.size)
    }

    @Test
    fun `a full raw page with unparseable entries still asks for the next page`() = runTest {
        // 50 raw entries, 10 of them without a name: only 40 parse, but the server page was full.
        val broken = (0 until 50).map { if (it < 10) """{"imdb_id":"tt$it"}""" else fakeMeta(it) }
        val api = FakeCatalogApi(mapOf(0 to catalog(*broken.toTypedArray()), 50 to page(50, count = 5)))
        val result = CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null))
        assertEquals(listOf(0, 50, 100), api.calls.map { it.third })
        assertEquals(45, result.size)
    }

    @Test
    fun `an empty first page gives an empty list after one call`() = runTest {
        val api = FakeCatalogApi()
        assertEquals(emptyList<Title>(), CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null)))
        assertEquals(1, api.calls.size)
    }

    @Test
    fun `a title repeated on a later page appears once`() = runTest {
        val repeated = catalog(*(40 until 90).map { fakeMeta(it) }.toTypedArray()) // overlaps page 0 (ids 40..49)
        val api = FakeCatalogApi(mapOf(0 to page(0), 50 to repeated, 100 to page(100, count = 0)))
        val result = CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null))
        assertEquals((0 until 90).map { "tt$it" }, result.map { it.id })
    }

    @Test
    fun `a network error is passed on so the scan can fall back to saved data`() = runTest {
        val api = FakeCatalogApi(error = IOException("offline"))
        try {
            CinemetaTopSource(api).fetch(ScanRequest.Top(TitleKind.TV, null))
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("offline", expected.message)
        }
    }
}
