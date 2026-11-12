package com.tvguide.app.data.remote

import com.tvguide.app.domain.model.Service
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** TVmaze allows few calls per second, so one `/lookup/shows` answer must serve the service, the show id and the cast. */
class TvMazeRemoteLookupTest {
    private class FakeService(private val answers: MutableMap<String, () -> String> = mutableMapOf()) : TvMazeService {
        val lookupCalls = mutableListOf<String>()

        fun answer(imdbId: String, json: String) {
            answers[imdbId] = { json }
        }

        fun fail(imdbId: String, code: Int) {
            answers[imdbId] = { throw httpError(code) }
        }

        override suspend fun lookup(imdbId: String): String {
            lookupCalls += imdbId
            return (answers[imdbId] ?: { throw httpError(404) })()
        }

        override suspend fun episodes(showId: Long): String = "[]"
        override suspend fun cast(showId: Long): String = "[]"
        override suspend fun search(query: String): String = "[]"
        override suspend fun castCredits(personId: Long): String = "[]"
        override suspend fun searchPeople(query: String): String = "[]"
    }

    private companion object {
        fun httpError(code: Int) = HttpException(Response.error<String>(code, "".toResponseBody("text/plain".toMediaType())))
        const val SHOW = """{"id":42,"network":{"name":"HBO"}}"""
    }

    @Test
    fun `service and show id share one lookup call`() = runTest {
        val service = FakeService().apply { answer("tt1", SHOW) }
        val remote = TvMazeRemote(service)

        assertEquals(Service.HBO, remote.serviceByImdb("tt1"))
        assertEquals(42L, remote.showIdByImdb("tt1"))
        assertEquals(42L, remote.showIdByImdb("tt1"))

        assertEquals(listOf("tt1"), service.lookupCalls)
    }

    @Test
    fun `a show TVmaze does not know is looked up once and the not found answer is remembered`() = runTest {
        val service = FakeService() // every id answers 404
        val remote = TvMazeRemote(service)

        assertNull(remote.serviceByImdb("tt404"))
        assertNull(remote.showIdByImdb("tt404"))

        assertEquals(listOf("tt404"), service.lookupCalls)
    }

    @Test
    fun `each IMDb id has its own lookup`() = runTest {
        val service = FakeService().apply {
            answer("tt1", SHOW)
            answer("tt2", """{"id":7}""")
        }
        val remote = TvMazeRemote(service)

        assertEquals(42L, remote.showIdByImdb("tt1"))
        assertEquals(7L, remote.showIdByImdb("tt2"))
        assertEquals(listOf("tt1", "tt2"), service.lookupCalls)
    }

    @Test
    fun `a failed lookup is not remembered so the next try asks again`() = runTest {
        val service = FakeService().apply { fail("tt1", 500) }
        val remote = TvMazeRemote(service)

        assertTrue(runCatching { remote.showIdByImdb("tt1") }.exceptionOrNull() is HttpException)
        service.answer("tt1", SHOW)

        assertEquals(42L, remote.showIdByImdb("tt1"))
        assertEquals(2, service.lookupCalls.size)
    }
}
