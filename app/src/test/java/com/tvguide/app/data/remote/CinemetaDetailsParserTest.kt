package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Detail data from Cinemeta /meta: overview and runtime on top of the usual title fields. */
class CinemetaDetailsParserTest {
    private fun meta(vararg extraFields: String): String {
        val fields = listOf("\"imdb_id\":\"tt0903747\"", "\"name\":\"Breaking Bad\"") + extraFields
        return "{\"meta\":{${fields.joinToString(",")}}}"
    }

    @Test
    fun `reads the overview, runtime and the normal title fields`() {
        val json = meta(
            "\"description\":\"A teacher turns to crime.\"", "\"runtime\":\"49 min\"",
            "\"genres\":[\"Crime\",\"Drama\"]", "\"poster\":\"https://p/bb.jpg\"", "\"imdbRating\":\"9.5\"",
            "\"releaseInfo\":\"2008-2013\"", "\"status\":\"Ended\"",
        )

        val details = CinemetaParser.parseDetails(json, TitleKind.TV)!!

        assertEquals("A teacher turns to crime.", details.overview)
        assertEquals(49, details.runtimeMinutes)
        assertEquals("tt0903747", details.title.id)
        assertEquals("Breaking Bad", details.title.name)
        assertEquals(listOf("Crime", "Drama"), details.title.genres)
        assertEquals(9.5, details.title.rating!!, 0.0)
        assertEquals(2008, details.title.year)
        assertEquals(true, details.title.isEnded)
        assertEquals(emptyList<Any>(), details.episodes)
    }

    @Test
    fun `runtime in hours and minutes becomes minutes`() {
        assertEquals(148, CinemetaParser.parseDetails(meta("\"runtime\":\"2h 28min\""), TitleKind.MOVIE)!!.runtimeMinutes)
        assertEquals(60, CinemetaParser.parseDetails(meta("\"runtime\":\"1h\""), TitleKind.MOVIE)!!.runtimeMinutes)
    }

    @Test
    fun `missing, blank or unreadable runtime is null`() {
        assertNull(CinemetaParser.parseDetails(meta(), TitleKind.TV)!!.runtimeMinutes)
        assertNull(CinemetaParser.parseDetails(meta("\"runtime\":\"\""), TitleKind.TV)!!.runtimeMinutes)
        assertNull(CinemetaParser.parseDetails(meta("\"runtime\":\"N/A\""), TitleKind.TV)!!.runtimeMinutes)
    }

    @Test
    fun `missing or blank description is null so the screen can omit it`() {
        assertNull(CinemetaParser.parseDetails(meta(), TitleKind.TV)!!.overview)
        assertNull(CinemetaParser.parseDetails(meta("\"description\":\"   \""), TitleKind.TV)!!.overview)
    }

    @Test
    fun `a title with only an id and a name still parses`() {
        val details = CinemetaParser.parseDetails(meta(), TitleKind.MOVIE)!!
        assertEquals("Breaking Bad", details.title.name)
        assertEquals(emptyList<String>(), details.title.genres)
        assertNull(details.title.imageUrl)
    }

    @Test
    fun `an answer without meta gives null`() {
        assertNull(CinemetaParser.parseDetails("{}", TitleKind.TV))
        assertNull(CinemetaParser.parseDetails("{\"meta\":{}}", TitleKind.TV))
    }

    // ---- cast and trailer ----

    @Test
    fun `cast names are read without photos or characters`() {
        val details = CinemetaParser.parseDetails(meta("\"cast\":[\"Anna Smith\",\"Bob Jones\"]"), TitleKind.MOVIE)!!
        assertEquals(listOf(CastMember("Anna Smith", null, null), CastMember("Bob Jones", null, null)), details.cast)
    }

    @Test
    fun `blank cast names are skipped and a missing cast is empty`() {
        val details = CinemetaParser.parseDetails(meta("\"cast\":[\"Anna Smith\",\"  \"]"), TitleKind.MOVIE)!!
        assertEquals(listOf("Anna Smith"), details.cast.map { it.name })
        assertEquals(emptyList<CastMember>(), CinemetaParser.parseDetails(meta(), TitleKind.MOVIE)!!.cast)
    }

    @Test
    fun `the first trailer becomes a YouTube watch link`() {
        val json = meta("\"trailers\":[{\"source\":\"dQw4w9WgXcQ\",\"type\":\"Trailer\"},{\"source\":\"other\",\"type\":\"Trailer\"}]")
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", CinemetaParser.parseDetails(json, TitleKind.MOVIE)!!.trailerUrl)
    }

    @Test
    fun `clips and blank sources are not trailers`() {
        val clip = meta("\"trailers\":[{\"source\":\"clip1\",\"type\":\"Clip\"}]")
        val blank = meta("\"trailers\":[{\"source\":\"\",\"type\":\"Trailer\"}]")
        assertNull(CinemetaParser.parseDetails(clip, TitleKind.MOVIE)!!.trailerUrl)
        assertNull(CinemetaParser.parseDetails(blank, TitleKind.MOVIE)!!.trailerUrl)
    }

    @Test
    fun `only real looking YouTube ids become links`() {
        fun urlFor(source: String) =
            CinemetaParser.parseDetails(meta("\"trailers\":[{\"source\":\"$source\",\"type\":\"Trailer\"}]"), TitleKind.MOVIE)!!.trailerUrl
        assertEquals("https://www.youtube.com/watch?v=a_B-9xYz012", urlFor("a_B-9xYz012"))
        assertNull("too short", urlFor("abc"))
        assertNull("too long", urlFor("abcdefghijklmnopqrstuvwxyz"))
        assertNull("space", urlFor("abc def ghi"))
        assertNull("link characters", urlFor("a&b=c?d/e#f"))
    }

    @Test
    fun `an invalid first trailer is skipped for the next valid one`() {
        val json = meta("\"trailers\":[{\"source\":\"bad id!\",\"type\":\"Trailer\"},{\"source\":\"goodId_12345\",\"type\":\"Trailer\"}]")
        assertEquals("https://www.youtube.com/watch?v=goodId_12345", CinemetaParser.parseDetails(json, TitleKind.MOVIE)!!.trailerUrl)
    }

    @Test
    fun `no trailers key gives no trailer`() {
        assertNull(CinemetaParser.parseDetails(meta(), TitleKind.MOVIE)!!.trailerUrl)
    }
}
