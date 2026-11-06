package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeCastApi
import com.tvguide.app.data.remote.tvmaze.TvMazeCastSource
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.data.remote.tvmaze.TvMazeShowIdLookup
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TVmaze /shows/{id}/cast: person photo, name and character. */
class TvMazeCastTest {
    private val json = """
        [
          {"person":{"name":"Rebecca Ferguson","image":{"medium":"http://img/m.jpg","original":"http://img/o.jpg"}},"character":{"name":"Juliette"}},
          {"person":{"name":"Common Actor","image":null},"character":{"name":""}},
          {"person":{"name":"Only Original","image":{"original":"http://img/only.jpg"}},"character":{}},
          {"person":{"image":null},"character":{"name":"No Person Name"}}
        ]
    """.trimIndent()

    @Test
    fun `reads name, character and the medium photo as https`() {
        val first = TvMazeParser.parseCast(json).first()
        assertEquals("Rebecca Ferguson", first.name)
        assertEquals("Juliette", first.character)
        assertEquals("https://img/m.jpg", first.photoUrl)
    }

    @Test
    fun `missing image or blank character become null and the original photo is the fallback`() {
        val cast = TvMazeParser.parseCast(json)
        assertEquals(CastMember("Common Actor", null, null), cast[1])
        assertEquals(CastMember("Only Original", null, "https://img/only.jpg"), cast[2])
    }

    @Test
    fun `entries without a person name are skipped`() {
        assertEquals(listOf("Rebecca Ferguson", "Common Actor", "Only Original"), TvMazeParser.parseCast(json).map { it.name })
    }

    @Test
    fun `an empty list gives no cast`() {
        assertTrue(TvMazeParser.parseCast("[]").isEmpty())
    }

    // ---- the source: IMDb id -> TVmaze id -> cast ----

    private class FakeLookup(private val ids: Map<String, Long>) : TvMazeShowIdLookup {
        override suspend fun showIdByImdb(imdbId: String): Long? = ids[imdbId]
    }

    private class FakeCastApi(private val answers: Map<Long, String>) : TvMazeCastApi {
        val asked = mutableListOf<Long>()
        override suspend fun cast(showId: Long): String {
            asked += showId
            return answers.getValue(showId)
        }
    }

    @Test
    fun `a show is looked up by IMDb id and its cast parsed`() = runTest {
        val api = FakeCastApi(mapOf(42L to json))
        val cast = TvMazeCastSource(api, FakeLookup(mapOf("tt1" to 42L))).cast(title("tt1"))
        assertEquals(3, cast.size)
        assertEquals(listOf(42L), api.asked)
    }

    @Test
    fun `an unknown show and a movie give no cast without asking for it`() = runTest {
        val api = FakeCastApi(emptyMap())
        val source = TvMazeCastSource(api, FakeLookup(emptyMap()))
        assertTrue(source.cast(title("tt404")).isEmpty())
        assertTrue(source.cast(title("tt2", kind = TitleKind.MOVIE)).isEmpty())
        assertTrue(api.asked.isEmpty())
    }
}
