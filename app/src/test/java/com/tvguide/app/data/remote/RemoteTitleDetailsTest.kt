package com.tvguide.app.data.remote

import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.detail.TvCastSource
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.service.TvMazeLookupApi
import com.tvguide.app.testutil.FakeEpisodeSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** Combines Cinemeta (every title) with TVmaze (service, episodes and cast, TV only). */
class RemoteTitleDetailsTest {
    private val tvMeta = """{"meta":{"imdb_id":"tt1","name":"Silo","genres":["Drama"],"description":"Life underground.","runtime":"50 min","cast":["Cin One","Cin Two"],"trailers":[{"source":"abc123","type":"Trailer"}]}}"""
    private val movieMeta = """{"meta":{"imdb_id":"tt2","name":"Coraline","description":"A door.","runtime":"1h 40min","cast":["Dakota Fanning","Teri Hatcher"]}}"""

    private class FakeMetaApi(private val answers: Map<String, String?>, private val error: Throwable? = null) : CinemetaSearchApi {
        override suspend fun search(kind: TitleKind, query: String): String = error("not used")
        override suspend fun meta(kind: TitleKind, imdbId: String): String? {
            error?.let { throw it }
            return answers[imdbId]
        }
    }

    private class FakeServiceLookup(private val service: Service?, private val error: Throwable? = null) : TvMazeLookupApi {
        val asked = mutableListOf<String>()
        override suspend fun serviceByImdb(imdbId: String): Service? {
            asked += imdbId
            error?.let { throw it }
            return service
        }
    }

    private class FakeCastSource(private val cast: List<CastMember>, private val error: Throwable? = null) : TvCastSource {
        val asked = mutableListOf<String>()
        override suspend fun cast(title: Title): List<CastMember> {
            asked += title.id
            error?.let { throw it }
            return cast
        }
    }

    private val tvmazeCast = listOf(CastMember("Rebecca Ferguson", "Juliette", "https://img/rf.jpg"))
    private val episodes = listOf(Episode(1, 1, LocalDate.of(2026, 11, 2), "Pilot"))

    private fun remote(
        meta: CinemetaSearchApi = FakeMetaApi(mapOf("tt1" to tvMeta, "tt2" to movieMeta)),
        lookup: FakeServiceLookup = FakeServiceLookup(Service.APPLE_TV_PLUS),
        episodeSource: FakeEpisodeSource = FakeEpisodeSource(mapOf("tt1" to episodes)),
        casts: FakeCastSource = FakeCastSource(tvmazeCast),
    ) = RemoteTitleDetails(meta, lookup, episodeSource, casts)

    private val tv = TitleRef("tt1", TitleKind.TV)

    @Test
    fun `a show gets its service and episodes from TVmaze`() = runTest {
        val details = remote().fetch(tv)!!

        assertEquals(Service.APPLE_TV_PLUS, details.title.service)
        assertEquals(episodes, details.episodes)
        assertEquals("Life underground.", details.overview)
        assertEquals(50, details.runtimeMinutes)
    }

    @Test
    fun `a movie never asks TVmaze and has no service or episodes`() = runTest {
        val lookup = FakeServiceLookup(Service.NETFLIX)
        val episodeSource = FakeEpisodeSource()

        val details = remote(lookup = lookup, episodeSource = episodeSource).fetch(TitleRef("tt2", TitleKind.MOVIE))!!

        assertNull(details.title.service)
        assertTrue(details.episodes.isEmpty())
        assertEquals(100, details.runtimeMinutes)
        assertTrue(lookup.asked.isEmpty())
        assertTrue(episodeSource.asked.isEmpty())
    }

    @Test
    fun `a show TVmaze has no service for still gets its other details`() = runTest {
        val details = remote(lookup = FakeServiceLookup(null)).fetch(tv)!!
        assertNull(details.title.service)
        assertEquals(episodes, details.episodes)
    }

    @Test
    fun `an unknown title gives null`() = runTest {
        assertNull(remote().fetch(TitleRef("tt404", TitleKind.TV)))
    }

    @Test
    fun `a failing episode request is thrown so a saved copy is not replaced by a poorer one`() = runTest {
        val failing = FakeEpisodeSource(failingIds = setOf("tt1"))
        assertTrue(runCatching { remote(episodeSource = failing).fetch(tv) }.exceptionOrNull() is IOException)
    }

    @Test
    fun `a failing service lookup is thrown`() = runTest {
        val lookup = FakeServiceLookup(null, error = IOException("tvmaze down"))
        assertTrue(runCatching { remote(lookup = lookup).fetch(tv) }.exceptionOrNull() is IOException)
    }

    @Test
    fun `a failing Cinemeta request is thrown`() = runTest {
        val broken = FakeMetaApi(emptyMap(), error = IOException("cinemeta down"))
        assertTrue(runCatching { remote(meta = broken).fetch(tv) }.exceptionOrNull() is IOException)
    }

    // ---- cast and trailer ----

    @Test
    fun `a show uses the TVmaze cast with photos and characters`() = runTest {
        assertEquals(tvmazeCast, remote().fetch(tv)!!.cast)
    }

    @Test
    fun `a show TVmaze has no cast for falls back to the Cinemeta names`() = runTest {
        val details = remote(casts = FakeCastSource(emptyList())).fetch(tv)!!
        assertEquals(listOf(CastMember("Cin One", null, null), CastMember("Cin Two", null, null)), details.cast)
    }

    @Test
    fun `a movie has names only from Cinemeta and never asks TVmaze for cast`() = runTest {
        val casts = FakeCastSource(tvmazeCast)
        val details = remote(casts = casts).fetch(TitleRef("tt2", TitleKind.MOVIE))!!
        assertEquals(listOf("Dakota Fanning", "Teri Hatcher"), details.cast.map { it.name })
        assertTrue(details.cast.all { it.photoUrl == null && it.character == null })
        assertTrue(casts.asked.isEmpty())
    }

    @Test
    fun `the cast is capped at 12 people keeping the first ones`() = runTest {
        val many = (1..15).map { CastMember("Person $it", null, null) }
        val details = remote(casts = FakeCastSource(many)).fetch(tv)!!
        assertEquals(many.take(12), details.cast)
    }

    @Test
    fun `a failing cast request is not fatal and falls back to the Cinemeta names`() = runTest {
        val casts = FakeCastSource(emptyList(), error = IOException("tvmaze down"))
        val details = remote(casts = casts).fetch(tv)!!
        assertEquals(listOf("Cin One", "Cin Two"), details.cast.map { it.name })
        assertEquals(episodes, details.episodes)
    }

    @Test
    fun `the trailer link comes from Cinemeta and is null when there is none`() = runTest {
        assertEquals("https://www.youtube.com/watch?v=abc123", remote().fetch(tv)!!.trailerUrl)
        assertNull(remote().fetch(TitleRef("tt2", TitleKind.MOVIE))!!.trailerUrl)
    }
}
