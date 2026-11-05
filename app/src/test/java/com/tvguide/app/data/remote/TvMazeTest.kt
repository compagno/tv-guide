package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeCatalogSource
import com.tvguide.app.data.remote.tvmaze.TvMazeEpisodeSource
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.FakeTvMazeApi
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** JSON below mirrors the real TVmaze shape (including fields we do not use). */
private fun show(
    id: Int,
    name: String,
    network: String? = null,
    webChannel: String? = null,
    rating: String = "8.9",
    status: String = "Running",
    weight: Int = 98,
    premiered: String = "\"2011-04-17\"",
    image: String = """{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/498/1245274.jpg","original":"x"}""",
) = """
    {"id":$id,"url":"https://www.tvmaze.com/shows/$id","name":"$name","type":"Scripted","language":"English",
     "genres":["Drama","Fantasy"],"status":"$status","premiered":$premiered,
     "rating":{"average":$rating},"weight":$weight,
     "network":${network?.let { """{"id":8,"name":"$it","country":{"name":"United States"}}""" } ?: "null"},
     "webChannel":${webChannel?.let { """{"id":1,"name":"$it"}""" } ?: "null"},
     "image":$image,"summary":"<p>Text</p>","_links":{}}
""".trimIndent()

class TvMazeParserTest {
    @Test
    fun `maps all fields of a normal show`() {
        val titles = TvMazeParser.parseShows("[${show(82, "Game of Thrones", network = "HBO")}]")
        assertEquals(
            listOf(
                title(
                    id = "tv82",
                    name = "Game of Thrones",
                    kind = TitleKind.TV,
                    service = Service.HBO,
                    genres = listOf("Drama", "Fantasy"),
                    rating = 8.9,
                    year = 2011,
                    popularity = 98,
                    premiered = "2011-04-17",
                    imageUrl = "https://static.tvmaze.com/uploads/images/medium_portrait/498/1245274.jpg",
                ),
            ),
            titles,
        )
    }

    @Test
    fun `status Ended marks the show as ended and other statuses do not`() {
        val ended = TvMazeParser.parseShows("[${show(1, "A", status = "Ended")}]").single()
        val running = TvMazeParser.parseShows("[${show(2, "B", status = "Running")}]").single()
        val tbd = TvMazeParser.parseShows("[${show(3, "C", status = "To Be Determined")}]").single()
        assertTrue(ended.isEnded)
        assertEquals(listOf(false, false), listOf(running.isEnded, tbd.isEnded))
    }

    @Test
    fun `popularity is read from weight and missing weight gives null`() {
        val withWeight = TvMazeParser.parseShows("[${show(1, "A", weight = 42)}]").single()
        val noWeight = TvMazeParser.parseShows("""[{"id":2,"name":"B","status":"Running"}]""").single()
        assertEquals(42, withWeight.popularity)
        assertNull(noWeight.popularity)
    }

    @Test
    fun `web channel is used when there is no network`() {
        val t = TvMazeParser.parseShows("[${show(1, "Stranger Things", webChannel = "Netflix")}]").single()
        assertEquals(Service.NETFLIX, t.service)
    }

    @Test
    fun `network wins over web channel when both are present`() {
        val t = TvMazeParser.parseShows("[${show(1, "X", network = "HBO", webChannel = "Netflix")}]").single()
        assertEquals(Service.HBO, t.service)
    }

    @Test
    fun `unknown channel and missing channel give no service`() {
        val unknown = TvMazeParser.parseShows("[${show(1, "X", network = "BBC One")}]").single()
        val missing = TvMazeParser.parseShows("[${show(2, "Y")}]").single()
        assertNull(unknown.service)
        assertNull(missing.service)
    }

    @Test
    fun `http poster links are upgraded to https`() {
        val image = """{"medium":"http://static.tvmaze.com/uploads/a.jpg"}"""
        val t = TvMazeParser.parseShows("[${show(1, "X", image = image)}]").single()
        assertEquals("https://static.tvmaze.com/uploads/a.jpg", t.imageUrl)
    }

    @Test
    fun `missing image gives no poster`() {
        assertNull(TvMazeParser.parseShows("[${show(1, "X", image = "null")}]").single().imageUrl)
        assertNull(TvMazeParser.parseShows("[${show(1, "X", image = """{"medium":null}""")}]").single().imageUrl)
    }

    @Test
    fun `missing rating gives null`() {
        assertNull(TvMazeParser.parseShows("[${show(1, "X", rating = "null")}]").single().rating)
    }

    @Test
    fun `missing or unreadable premiere date gives no year`() {
        assertNull(TvMazeParser.parseShows("[${show(1, "X", premiered = "null")}]").single().year)
        assertNull(TvMazeParser.parseShows("[${show(2, "Y", premiered = "\"TBA\"")}]").single().year)
    }

    @Test
    fun `one broken entry does not lose the others`() {
        val broken = """{"id":2,"genres":[]}""" // no name
        val json = "[${show(1, "Good One", network = "HBO")},$broken,${show(3, "Good Two", network = "HBO")}]"
        assertEquals(listOf("Good One", "Good Two"), TvMazeParser.parseShows(json).map { it.name })
    }

    @Test
    fun `empty array gives empty list`() {
        assertTrue(TvMazeParser.parseShows("[]").isEmpty())
    }

    @Test
    fun `text that is not a json array is reported as a parse problem`() {
        listOf("<html>Bad gateway</html>", "{\"status\":404}", "").forEach { bad ->
            try {
                TvMazeParser.parseShows(bad)
                fail("expected CatalogParseException for: $bad")
            } catch (expected: CatalogParseException) {
                // expected
            }
        }
    }

    @Test
    fun `episodes are mapped with their dates`() {
        val json = """[
            {"id":1,"name":"Pilot","season":1,"number":1,"airdate":"2011-04-17","airtime":"21:00"},
            {"id":2,"name":"Next","season":1,"number":2,"airdate":"2011-04-24"}
        ]"""
        assertEquals(
            listOf(
                Episode(1, 1, LocalDate.of(2011, 4, 17)),
                Episode(1, 2, LocalDate.of(2011, 4, 24)),
            ),
            TvMazeParser.parseEpisodes(json),
        )
    }

    @Test
    fun `episodes with missing or bad dates keep a null date and specials without number are skipped`() {
        val json = """[
            {"season":2,"number":1,"airdate":""},
            {"season":2,"number":2,"airdate":null},
            {"season":2,"number":3,"airdate":"soon"},
            {"season":2,"number":null,"airdate":"2020-01-01"}
        ]"""
        assertEquals(
            listOf(Episode(2, 1, null), Episode(2, 2, null), Episode(2, 3, null)),
            TvMazeParser.parseEpisodes(json),
        )
    }
}

class ServiceFromChannelNameTest {
    @Test
    fun `known channel names map to our services`() {
        val expected = mapOf(
            "Netflix" to Service.NETFLIX,
            "HBO" to Service.HBO,
            "HBO Max" to Service.HBO,
            "Max" to Service.HBO,
            "Apple TV+" to Service.APPLE_TV_PLUS,
            "Apple TV" to Service.APPLE_TV_PLUS, // the name TVmaze really uses
            "Apple TV plus" to Service.APPLE_TV_PLUS,
            "Prime Video" to Service.PRIME_VIDEO,
            "Amazon Prime Video" to Service.PRIME_VIDEO,
            "Disney+" to Service.DISNEY_PLUS,
            "Hulu" to Service.HULU,
        )
        expected.forEach { (name, service) -> assertEquals(name, service, serviceFromChannelName(name)) }
    }

    @Test
    fun `matching ignores case and surrounding spaces`() {
        assertEquals(Service.NETFLIX, serviceFromChannelName("  netflix "))
    }

    @Test
    fun `unrelated or lookalike names give null`() {
        listOf("BBC One", "Cinemax", "Hulu Japan", "Disney Channel", "Newsmax", "Amazon Freevee", "Apple Music", "", "   ").forEach {
            assertNull("'$it'", serviceFromChannelName(it))
        }
        assertNull(serviceFromChannelName(null))
    }
}

class TvMazeCatalogSourceTest {
    private val netflixShow = { id: Int, name: String, rating: String -> show(id, name, webChannel = "Netflix", rating = rating) }

    @Test
    fun `returns only shows of the requested service`() = runTest {
        val page = "[${netflixShow(1, "On Netflix", "7.0")},${show(2, "On HBO", network = "HBO")},${show(3, "Nowhere", network = "BBC One")}]"
        val source = TvMazeCatalogSource(FakeTvMazeApi(pages = mapOf(0 to page)))

        val result = source.fetch(ScanRequest.TvService(Service.NETFLIX))

        assertEquals(listOf("On Netflix"), result.map { it.name })
    }

    @Test
    fun `best rated first and unrated last`() = runTest {
        val page = "[${netflixShow(1, "Mid", "7.0")},${netflixShow(2, "None", "null")},${netflixShow(3, "Top", "9.1")}]"
        val source = TvMazeCatalogSource(FakeTvMazeApi(pages = mapOf(0 to page)))

        val result = source.fetch(ScanRequest.TvService(Service.NETFLIX))

        assertEquals(listOf("Top", "Mid", "None"), result.map { it.name })
    }

    @Test
    fun `reads further pages until an empty one`() = runTest {
        val api = FakeTvMazeApi(
            pages = mapOf(0 to "[${netflixShow(1, "Page0", "7.0")}]", 1 to "[${netflixShow(2, "Page1", "8.0")}]"),
        )
        val result = TvMazeCatalogSource(api).fetch(ScanRequest.TvService(Service.NETFLIX))
        assertEquals(setOf("Page0", "Page1"), result.map { it.name }.toSet())
    }

    @Test
    fun `a show listed twice appears once`() = runTest {
        val page = "[${netflixShow(1, "Same", "7.0")},${netflixShow(1, "Same", "7.0")}]"
        val source = TvMazeCatalogSource(FakeTvMazeApi(pages = mapOf(0 to page)))
        assertEquals(1, source.fetch(ScanRequest.TvService(Service.NETFLIX)).size)
    }

    @Test
    fun `does not page forever when the server keeps returning data`() = runTest {
        val api = FakeTvMazeApi(everyPage = "[${netflixShow(1, "Endless", "7.0")}]")
        TvMazeCatalogSource(api).fetch(ScanRequest.TvService(Service.NETFLIX))
        assertTrue("requested ${api.requestedPages.size} pages", api.requestedPages.size <= 20)
    }

    @Test
    fun `requests that are not for tv are rejected`() = runTest {
        val source = TvMazeCatalogSource(FakeTvMazeApi())
        try {
            source.fetch(ScanRequest.MovieTop)
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `network errors reach the caller`() = runTest {
        val source = TvMazeCatalogSource(FakeTvMazeApi(error = IOException("offline")))
        try {
            source.fetch(ScanRequest.TvService(Service.HULU))
            fail("expected IOException")
        } catch (expected: IOException) {
            // expected
        }
    }
}

class TvMazeEpisodeSourceTest {
    @Test
    fun `loads episodes of the show behind a tv id`() = runTest {
        val api = FakeTvMazeApi(
            episodesByShow = mapOf(82L to """[{"season":1,"number":1,"airdate":"2011-04-17"}]"""),
        )
        val result = TvMazeEpisodeSource(api).episodes(title("tv82"))
        assertEquals(listOf(Episode(1, 1, LocalDate.of(2011, 4, 17))), result)
        assertEquals(listOf(82L), api.requestedEpisodeShows)
    }

    @Test
    fun `movies have no episodes and cause no request`() = runTest {
        val api = FakeTvMazeApi()
        val result = TvMazeEpisodeSource(api).episodes(title("tt0327597", kind = TitleKind.MOVIE))
        assertTrue(result.isEmpty())
        assertTrue(api.requestedEpisodeShows.isEmpty())
    }

    @Test
    fun `a show id that is not a number gives no episodes`() = runTest {
        val api = FakeTvMazeApi()
        assertTrue(TvMazeEpisodeSource(api).episodes(title("tvabc")).isEmpty())
        assertTrue(api.requestedEpisodeShows.isEmpty())
    }
}
