package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeEpisodeSource
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.data.remote.tvmaze.TvMazeShowIdLookup
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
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
                Episode(1, 1, LocalDate.of(2011, 4, 17), "Pilot"),
                Episode(1, 2, LocalDate.of(2011, 4, 24), "Next"),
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

class TvMazeEpisodeSourceTest {
    /** Lookup double: answers the show id for known IMDb ids, null (unknown to TVmaze) otherwise; counts calls. */
    private class FakeLookup(private val showIds: Map<String, Long> = emptyMap()) : TvMazeShowIdLookup {
        var calls = 0
        override suspend fun showIdByImdb(imdbId: String): Long? {
            calls++
            return showIds[imdbId]
        }
    }

    @Test
    fun `finds the TVmaze show behind an IMDb id and loads its episodes`() = runTest {
        val api = FakeTvMazeApi(
            episodesByShow = mapOf(82L to """[{"season":1,"number":1,"airdate":"2011-04-17"}]"""),
        )
        val result = TvMazeEpisodeSource(api, FakeLookup(mapOf("tt0944947" to 82L))).episodes(title("tt0944947"))
        assertEquals(listOf(Episode(1, 1, LocalDate.of(2011, 4, 17))), result)
        assertEquals(listOf(82L), api.requestedEpisodeShows)
    }

    @Test
    fun `the source asks the lookup every time because remembering lives in TvMazeRemote`() = runTest {
        val lookup = FakeLookup(mapOf("tt1" to 5L))
        val source = TvMazeEpisodeSource(FakeTvMazeApi(), lookup)
        source.episodes(title("tt1"))
        source.episodes(title("tt1"))
        assertEquals(2, lookup.calls)
    }

    @Test
    fun `a show TVmaze does not know has no episodes`() = runTest {
        val api = FakeTvMazeApi()
        assertTrue(TvMazeEpisodeSource(api, FakeLookup()).episodes(title("tt404")).isEmpty())
        assertTrue(api.requestedEpisodeShows.isEmpty())
    }

    @Test
    fun `movies have no episodes and cause no request`() = runTest {
        val lookup = FakeLookup()
        val api = FakeTvMazeApi()
        val result = TvMazeEpisodeSource(api, lookup).episodes(title("tt0327597", kind = TitleKind.MOVIE))
        assertTrue(result.isEmpty())
        assertTrue(api.requestedEpisodeShows.isEmpty())
        assertEquals(0, lookup.calls)
    }

    @Test
    fun `an id that is not an IMDb id gives no episodes and no request`() = runTest {
        val lookup = FakeLookup()
        assertTrue(TvMazeEpisodeSource(FakeTvMazeApi(), lookup).episodes(title("tvabc")).isEmpty())
        assertEquals(0, lookup.calls)
    }
}
