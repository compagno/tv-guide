package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Shape copied from a real `GET https://api.tvmaze.com/search/shows?q=severance` answer (checked 2026-11-05). */
class TvMazeSearchParserTest {
    private fun hit(
        name: String = "Severance",
        imdb: String? = "\"tt11280740\"",
        language: String? = "\"English\"",
        channel: String = """"network":null,"webChannel":{"id":2,"name":"Apple TV+"}""",
    ) = """
        {"score":0.89,"show":{"id":44933,"name":"$name","language":$language,"genres":["Drama","Science-Fiction"],
         "status":"Running","premiered":"2022-02-18","rating":{"average":8.2},
         $channel,"externals":{"tvrage":null,"thetvdb":371980,"imdb":$imdb},
         "image":{"medium":"http://static.tvmaze.com/uploads/images/medium_portrait/1.jpg"}}}
    """

    @Test
    fun `uses the IMDb id as the title id and fills language and service`() {
        val parsed = TvMazeParser.parseSearch("[${hit()}]").single()
        assertEquals("tt11280740", parsed.id)
        assertEquals(TitleKind.TV, parsed.kind)
        assertEquals("Severance", parsed.name)
        assertEquals("English", parsed.language)
        assertEquals(Service.APPLE_TV_PLUS, parsed.service)
        assertEquals(2022, parsed.year)
        assertEquals("https://static.tvmaze.com/uploads/images/medium_portrait/1.jpg", parsed.imageUrl)
    }

    @Test
    fun `a show on a classic network gets its service from the network`() {
        val onHbo = hit(channel = """"network":{"id":8,"name":"HBO"},"webChannel":null""")
        assertEquals(Service.HBO, TvMazeParser.parseSearch("[$onHbo]").single().service)
    }

    @Test
    fun `an unknown channel gives no service and a missing language stays null`() {
        val other = hit(language = null, channel = """"network":{"id":1,"name":"Some Local TV"},"webChannel":null""")
        val parsed = TvMazeParser.parseSearch("[$other]").single()
        assertNull(parsed.service)
        assertNull(parsed.language)
    }

    @Test
    fun `shows without an IMDb id are skipped because they cannot be merged with Cinemeta`() {
        val withoutImdb = hit(name = "No IMDb", imdb = null)
        assertEquals(listOf("Severance"), TvMazeParser.parseSearch("[$withoutImdb,${hit()}]").map { it.name })
    }

    @Test
    fun `no hits gives an empty list`() {
        assertEquals(emptyList<Any>(), TvMazeParser.parseSearch("[]"))
    }
}
