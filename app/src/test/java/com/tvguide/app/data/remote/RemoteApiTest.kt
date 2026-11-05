package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.wikidata.RetrofitWikidataApi
import com.tvguide.app.data.remote.wikidata.WikidataService
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

private const val AGENT = "Mozilla/5.0 (Linux; Android 14) TVGuide"

/**
 * The real HTTP layer against a local fake server: exact URLs, the User-Agent header, 404 and 429 handling.
 * URL shapes were checked against the live services on 2026-11-05.
 */
class RemoteApiTest {
    private lateinit var server: MockWebServer
    private lateinit var retrofit: Retrofit

    @Before
    fun startServer() {
        server = MockWebServer().also { it.start() }
        val client = OkHttpClient.Builder().addInterceptor(UserAgentInterceptor(AGENT)).build()
        retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(ScalarsConverterFactory.create())
            .build()
    }

    @After
    fun stopServer() = server.shutdown()

    private fun cinemeta() = CinemetaRemote(retrofit.create(CinemetaService::class.java))
    private fun tvMaze() = TvMazeRemote(retrofit.create(TvMazeService::class.java))

    private fun reply(body: String = "{}", code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    private fun lastPath() = server.takeRequest().path

    // ---- Cinemeta catalog ----

    @Test
    fun `top list without genre or skip`() = runTest {
        reply()
        cinemeta().top(TitleKind.TV, null, 0)
        assertEquals("/catalog/series/top.json", lastPath())
    }

    @Test
    fun `movies use the movie type`() = runTest {
        reply()
        cinemeta().top(TitleKind.MOVIE, null, 0)
        assertEquals("/catalog/movie/top.json", lastPath())
    }

    @Test
    fun `genre only, skip only and both`() = runTest {
        repeat(3) { reply() }
        cinemeta().top(TitleKind.TV, "Comedy", 0)
        cinemeta().top(TitleKind.TV, null, 50)
        cinemeta().top(TitleKind.TV, "Comedy", 100)
        assertEquals("/catalog/series/top/genre=Comedy.json", lastPath())
        assertEquals("/catalog/series/top/skip=50.json", lastPath())
        assertEquals("/catalog/series/top/genre=Comedy&skip=100.json", lastPath())
    }

    @Test
    fun `a genre with a space is escaped`() = runTest {
        reply()
        cinemeta().top(TitleKind.MOVIE, "Film Noir", 0)
        assertEquals("/catalog/movie/top/genre=Film%20Noir.json", lastPath())
    }

    // ---- Cinemeta search and meta ----

    @Test
    fun `search puts the escaped text into the path`() = runTest {
        repeat(2) { reply() }
        cinemeta().search(TitleKind.TV, "the bear")
        cinemeta().search(TitleKind.MOVIE, "a/b")
        assertEquals("/catalog/series/top/search=the%20bear.json", lastPath())
        assertEquals("/catalog/movie/top/search=a%2Fb.json", lastPath())
    }

    @Test
    fun `meta uses the type and the IMDb id`() = runTest {
        reply("""{"meta":{}}""")
        assertEquals("""{"meta":{}}""", cinemeta().meta(TitleKind.TV, "tt11280740"))
        assertEquals("/meta/series/tt11280740.json", lastPath())
    }

    @Test
    fun `meta answers null when Cinemeta does not know the title`() = runTest {
        reply("{}", code = 404)
        assertNull(cinemeta().meta(TitleKind.MOVIE, "tt0"))
    }

    @Test
    fun `other errors are passed on`() = runTest {
        reply("oops", code = 500)
        try {
            cinemeta().search(TitleKind.TV, "dark")
            fail("expected HttpException")
        } catch (expected: HttpException) {
            assertEquals(500, expected.code())
        }
    }

    // ---- TVmaze ----

    @Test
    fun `tvmaze search and lookup urls`() = runTest {
        reply("[]")
        reply("{}")
        tvMaze().searchShows("the bear")
        tvMaze().serviceByImdb("tt11280740")
        assertEquals("/search/shows?q=the%20bear", lastPath())
        assertEquals("/lookup/shows?imdb=tt11280740", lastPath())
    }

    @Test
    fun `lookup answers null when TVmaze does not know the show`() = runTest {
        repeat(2) { reply("", code = 404) }
        assertNull(tvMaze().serviceByImdb("tt0"))
        assertNull(tvMaze().showIdByImdb("tt0"))
    }

    @Test
    fun `lookup reads the service and the show id from the show answer`() = runTest {
        val show = """{"id":44933,"name":"Severance","network":null,"webChannel":{"id":2,"name":"Apple TV+"}}"""
        repeat(2) { reply(show) }
        assertEquals(com.tvguide.app.domain.model.Service.APPLE_TV_PLUS, tvMaze().serviceByImdb("tt11280740"))
        assertEquals(44933L, tvMaze().showIdByImdb("tt11280740"))
    }

    @Test
    fun `lookup of a show on an unknown channel answers no service`() = runTest {
        reply("""{"id":1,"name":"X","network":{"id":9,"name":"BBC One"},"webChannel":null}""")
        assertNull(tvMaze().serviceByImdb("tt1"))
    }

    @Test
    fun `lookup with an unreadable answer is reported as a parse problem`() = runTest {
        reply("<html>oops</html>")
        try {
            tvMaze().serviceByImdb("tt1")
            fail("expected CatalogParseException")
        } catch (expected: CatalogParseException) {
            // ok
        }
    }

    @Test
    fun `lookup passes on other errors`() = runTest {
        reply("", code = 503)
        try {
            tvMaze().serviceByImdb("tt1")
            fail("expected HttpException")
        } catch (expected: HttpException) {
            assertEquals(503, expected.code())
        }
    }

    // ---- Wikidata ----

    @Test
    fun `wikidata sparql is a GET with the query, json format and the sparql accept header`() = runTest {
        reply("""{"results":{"bindings":[]}}""")
        RetrofitWikidataApi(retrofit.create(WikidataService::class.java)).sparql("SELECT * WHERE { ?a ?b \"tt1\" }")
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/sparql", request.requestUrl!!.encodedPath)
        assertEquals("SELECT * WHERE { ?a ?b \"tt1\" }", request.requestUrl!!.queryParameter("query"))
        assertEquals("json", request.requestUrl!!.queryParameter("format"))
        assertEquals("application/sparql-results+json", request.getHeader("Accept"))
    }

    // ---- User-Agent ----

    @Test
    fun `every request carries the normal User-Agent, not the default one`() = runTest {
        repeat(3) { reply() }
        cinemeta().top(TitleKind.TV, null, 0)
        tvMaze().searchShows("x")
        RetrofitWikidataApi(retrofit.create(WikidataService::class.java)).sparql("q")
        repeat(3) {
            val agent = server.takeRequest().getHeader("User-Agent")
            assertEquals(AGENT, agent)
            assertTrue(agent!!.startsWith("Mozilla/"))
        }
    }

    @Test
    fun `a host with its own agent gets it and every other host gets the default`() = runTest {
        val special = "TVGuide/1.0 (personal app)"
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor(AGENT, mapOf(server.hostName to special)))
            .build()
        val otherHostClient = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor(AGENT, mapOf("query.wikidata.org" to special)))
            .build()
        repeat(2) { reply() }
        client.newCall(okhttp3.Request.Builder().url(server.url("/a")).build()).execute().close()
        otherHostClient.newCall(okhttp3.Request.Builder().url(server.url("/b")).build()).execute().close()
        assertEquals(special, server.takeRequest().getHeader("User-Agent"))
        assertEquals(AGENT, server.takeRequest().getHeader("User-Agent"))
    }

    // ---- 429 retry ----

    private fun clientWithRetry() = OkHttpClient.Builder()
        .addInterceptor(RetryOnRateLimitInterceptor(waitMillis = 1))
        .build()

    private fun get(client: OkHttpClient) =
        client.newCall(okhttp3.Request.Builder().url(server.url("/lookup/shows")).build()).execute()

    @Test
    fun `a 429 is retried once and the second answer is used`() {
        reply(code = 429)
        reply("ok")
        get(clientWithRetry()).use { response ->
            assertEquals(200, response.code)
            assertEquals("ok", response.body!!.string())
        }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a second 429 is returned and not retried again`() {
        reply(code = 429)
        reply(code = 429)
        reply("never used")
        get(clientWithRetry()).use { assertEquals(429, it.code) }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a normal answer is not retried`() {
        reply("ok")
        get(clientWithRetry()).use { assertEquals(200, it.code) }
        assertEquals(1, server.requestCount)
    }
}

/** The thin adapters between the raw APIs and the search sources. */
class SearchSourcesTest {
    private class FakeCinemetaSearch(
        private val search: String = """{"metas":[]}""",
        private val meta: String? = null,
        private val error: Throwable? = null,
    ) : CinemetaSearchApi {
        val searches = mutableListOf<Pair<TitleKind, String>>()
        override suspend fun search(kind: TitleKind, query: String): String {
            searches += kind to query
            error?.let { throw it }
            return search
        }

        override suspend fun meta(kind: TitleKind, imdbId: String): String? = meta
    }

    private class FakeTvMazeSearch(private val answer: String = "[]") : TvMazeSearchApi {
        var calls = 0
        override suspend fun searchShows(query: String): String {
            calls++
            return answer
        }
    }

    @Test
    fun `Cinemeta search source parses hits of the asked section`() = runTest {
        val api = FakeCinemetaSearch(search = """{"metas":[{"imdb_id":"tt1","name":"Dark","releaseInfo":"2017"}]}""")
        val hits = CinemetaSearchSource(api).search(TitleKind.TV, "dark")
        assertEquals(listOf("tt1"), hits.map { it.id })
        assertEquals(listOf(TitleKind.TV to "dark"), api.searches)
        assertEquals(TitleKind.TV, hits.single().kind)
    }

    @Test
    fun `Cinemeta search source passes errors on`() = runTest {
        try {
            CinemetaSearchSource(FakeCinemetaSearch(error = java.io.IOException("offline"))).search(TitleKind.TV, "dark")
            fail("expected IOException")
        } catch (expected: java.io.IOException) {
            // ok
        }
    }

    @Test
    fun `TVmaze search source parses TV hits`() = runTest {
        val api = FakeTvMazeSearch("""[{"score":1,"show":{"id":1,"name":"Dark","language":"German","externals":{"imdb":"tt5753856"}}}]""")
        val hits = TvMazeSearchSource(api).search(TitleKind.TV, "dark")
        assertEquals(listOf("tt5753856"), hits.map { it.id })
        assertEquals("German", hits.single().language)
    }

    @Test
    fun `TVmaze search source has nothing for movies and does not call the network`() = runTest {
        val api = FakeTvMazeSearch("""[{"show":{"id":1,"name":"Dark","externals":{"imdb":"tt1"}}}]""")
        assertEquals(emptyList<Any>(), TvMazeSearchSource(api).search(TitleKind.MOVIE, "dark"))
        assertEquals(0, api.calls)
    }

    @Test
    fun `details source parses meta and gives null when there is none`() = runTest {
        val meta = """{"meta":{"imdb_id":"tt1","name":"Dark","genres":["Drama"],"country":"Germany"}}"""
        val found = CinemetaDetailsSource(FakeCinemetaSearch(meta = meta)).details(TitleKind.TV, "tt1")!!
        assertEquals(listOf("Drama"), found.genres)
        assertEquals("Germany", found.country)
        assertNull(CinemetaDetailsSource(FakeCinemetaSearch(meta = null)).details(TitleKind.TV, "tt404"))
    }
}
