package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.PersonHit
import com.tvguide.app.data.remote.tvmaze.TvMazeCreditsSource
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.data.remote.tvmaze.TvMazePeopleApi
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TVmaze people: cast with person ids, cast credits (TV filmography), people search and the identity confirmation. */
class TvMazeCreditsTest {
    private fun creditJson(
        showId: Int,
        name: String,
        imdb: String?,
        character: String?,
        premiered: String? = "2011-04-17",
        language: String? = "English",
        status: String = "Ended",
        image: String? = "http://img/$showId.jpg",
        country: String? = "United States",
    ) = """
        {"self":false,"voice":false,
         "_links":{"show":{"href":"x","name":"$name"},"character":{"href":"y","name":"${character ?: ""}"}},
         "_embedded":{
           "show":{"id":$showId,"name":"$name","language":${language?.let { "\"$it\"" }},"status":"$status","premiered":${premiered?.let { "\"$it\"" }},
                   "network":{"name":"HBO","country":{"name":${country?.let { "\"$it\"" }},"code":"US"}},
                   "webChannel":null,
                   "externals":{"imdb":${imdb?.let { "\"$it\"" }}},
                   "image":${image?.let { """{"medium":"$it"}""" }},"genres":[]},
           "character":${character?.let { """{"id":1,"name":"$it"}""" }}
         }}
    """.trimIndent()

    private val gameOfThrones = creditJson(82, "Game of Thrones", "tt0944947", "Daenerys Targaryen")

    @Test
    fun `cast entries carry the TVmaze person id`() {
        val json = """[{"person":{"id":14079,"name":"Emilia Clarke","image":{"medium":"http://img/p.jpg"}},"character":{"name":"Daenerys"}}]"""
        val member = TvMazeParser.parseCast(json).single()
        assertEquals(14079L, member.tvMazeId)
        assertEquals("Emilia Clarke", member.name)
    }

    @Test
    fun `a cast entry without a person id still works and has no id`() {
        val json = """[{"person":{"name":"No Id"},"character":{"name":"X"}}]"""
        assertNull(TvMazeParser.parseCast(json).single().tvMazeId)
    }

    @Test
    fun `a credit has the IMDb id as title id, TV kind, name, year, poster and the character as role`() {
        val credit = TvMazeParser.parseCastCredits("[$gameOfThrones]").single()
        assertEquals("tt0944947", credit.title.id)
        assertEquals(TitleKind.TV, credit.title.kind)
        assertEquals("Game of Thrones", credit.title.name)
        assertEquals(2011, credit.title.year)
        assertEquals("https://img/82.jpg", credit.title.imageUrl)
        assertEquals("Daenerys Targaryen", credit.role)
    }

    @Test
    fun `ended shows are kept and flagged ended`() {
        assertTrue(TvMazeParser.parseCastCredits("[$gameOfThrones]").single().title.isEnded)
    }

    @Test
    fun `language and country are kept for the English-only rule`() {
        val credit = TvMazeParser.parseCastCredits("[$gameOfThrones]").single()
        assertEquals("English", credit.title.language)
        assertEquals("United States", credit.title.country)
    }

    @Test
    fun `shows without an IMDb id are skipped`() {
        val json = "[${creditJson(1, "No Imdb", null, "X")},$gameOfThrones]"
        assertEquals(listOf("tt0944947"), TvMazeParser.parseCastCredits(json).map { it.title.id })
    }

    @Test
    fun `a show without a premiere date has no year`() {
        val json = "[${creditJson(2, "Undated", "tt2", "X", premiered = null)}]"
        assertNull(TvMazeParser.parseCastCredits(json).single().title.year)
    }

    @Test
    fun `a blank or missing character gives no role`() {
        val json = "[${creditJson(3, "A", "tt3", null)},${creditJson(4, "B", "tt4", "  ")}]"
        assertEquals(listOf(null, null), TvMazeParser.parseCastCredits(json).map { it.role })
    }

    @Test
    fun `the same show twice becomes one credit with both roles`() {
        val json = "[$gameOfThrones,${creditJson(82, "Game of Thrones", "tt0944947", "Young Daenerys")}]"
        val credits = TvMazeParser.parseCastCredits(json)
        assertEquals(1, credits.size)
        assertEquals("Daenerys Targaryen, Young Daenerys", credits.single().role)
    }

    @Test
    fun `an empty list gives no credits and a broken entry does not lose the others`() {
        assertTrue(TvMazeParser.parseCastCredits("[]").isEmpty())
        assertEquals(listOf("tt0944947"), TvMazeParser.parseCastCredits("""[{"nonsense":true},$gameOfThrones]""").map { it.title.id })
    }

    @Test
    fun `people search reads id, name and photo and skips broken entries`() {
        val json = """
            [{"score":1,"person":{"id":14079,"name":"Emilia Clarke","image":{"medium":"http://img/p.jpg"}}},
             {"score":0.5,"person":{"name":"No Id"}},
             {"score":0.4,"person":{"id":7,"name":"Plain","image":null}}]
        """.trimIndent()
        assertEquals(
            listOf(PersonHit(14079L, "Emilia Clarke", "https://img/p.jpg"), PersonHit(7L, "Plain", null)),
            TvMazeParser.parsePeopleSearch(json),
        )
    }

    // ---- the source ----

    private class FakePeopleApi(
        private val credits: Map<Long, String> = emptyMap(),
        private val hits: String = "[]",
    ) : TvMazePeopleApi {
        val creditCalls = mutableListOf<Long>()
        val searches = mutableListOf<String>()
        var failWith: Throwable? = null
        override suspend fun castCredits(personId: Long): String {
            creditCalls += personId
            failWith?.let { throw it }
            return credits[personId] ?: "[]"
        }

        override suspend fun searchPeople(name: String): String {
            searches += name
            failWith?.let { throw it }
            return hits
        }
    }

    private fun hitJson(id: Long, name: String) = """{"score":1,"person":{"id":$id,"name":"$name"}}"""

    private val tvOrigin = TitleRef("tt0944947", TitleKind.TV)
    private val movieOrigin = TitleRef("tt7", TitleKind.MOVIE)

    @Test
    fun `with a TVmaze id the credits are fetched directly and nothing is searched`() = runTest {
        val api = FakePeopleApi(credits = mapOf(14079L to "[$gameOfThrones]"))
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Emilia Clarke", 14079L), tvOrigin)
        assertEquals(listOf("tt0944947"), result.credits.map { it.title.id })
        assertTrue(result.found)
        assertEquals(14079L, result.tvMazeId)
        assertTrue(api.searches.isEmpty())
    }

    @Test
    fun `with a TVmaze id the person is trusted even if the origin is not in the list`() = runTest {
        val api = FakePeopleApi(credits = mapOf(5L to "[${creditJson(9, "Other", "tt9", "X")}]"))
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Ann", 5L), tvOrigin)
        assertTrue(result.found)
        assertEquals(1, result.credits.size)
    }

    @Test
    fun `without an id an exact name match whose credits include the origin title is accepted`() = runTest {
        val api = FakePeopleApi(
            credits = mapOf(14079L to "[$gameOfThrones]"),
            hits = "[${hitJson(14079L, "Emilia Clarke")}]",
        )
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Emilia Clarke"), tvOrigin)
        assertTrue(result.found)
        assertEquals(14079L, result.tvMazeId)
        assertEquals(listOf("tt0944947"), result.credits.map { it.title.id })
    }

    @Test
    fun `the name match ignores case and surrounding spaces`() = runTest {
        val api = FakePeopleApi(credits = mapOf(1L to "[$gameOfThrones]"), hits = "[${hitJson(1L, "emilia clarke")}]")
        assertTrue(TvMazeCreditsSource(api).tvCredits(PersonRef("  Emilia Clarke "), tvOrigin).found)
    }

    @Test
    fun `a similar but not identical name is not accepted and its credits are not even fetched`() = runTest {
        val api = FakePeopleApi(credits = mapOf(1L to "[$gameOfThrones]"), hits = "[${hitJson(1L, "Emilia Clarkson")}]")
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Emilia Clarke"), tvOrigin)
        assertFalse(result.found)
        assertTrue(result.credits.isEmpty())
        assertTrue(api.creditCalls.isEmpty())
    }

    @Test
    fun `a person with the same name whose credits do not include the origin is rejected`() = runTest {
        val api = FakePeopleApi(
            credits = mapOf(1L to "[${creditJson(9, "Some Other Show", "tt9", "X")}]"),
            hits = "[${hitJson(1L, "Emilia Clarke")}]",
        )
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Emilia Clarke"), tvOrigin)
        assertFalse(result.found)
        assertTrue(result.credits.isEmpty())
        assertNull(result.tvMazeId)
    }

    @Test
    fun `with two people of the same name the one who was on the origin title is chosen`() = runTest {
        val api = FakePeopleApi(
            credits = mapOf(1L to "[${creditJson(9, "Other", "tt9", "X")}]", 2L to "[$gameOfThrones]"),
            hits = "[${hitJson(1L, "Sam Smith")},${hitJson(2L, "Sam Smith")}]",
        )
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Sam Smith"), tvOrigin)
        assertEquals(2L, result.tvMazeId)
        assertEquals(listOf("tt0944947"), result.credits.map { it.title.id })
    }

    @Test
    fun `a movie origin can never confirm a name only person`() = runTest {
        val api = FakePeopleApi(credits = mapOf(1L to "[$gameOfThrones]"), hits = "[${hitJson(1L, "Emilia Clarke")}]")
        val result = TvMazeCreditsSource(api).tvCredits(PersonRef("Emilia Clarke"), movieOrigin)
        assertFalse(result.found)
        assertTrue(result.credits.isEmpty())
    }

    @Test
    fun `no search result means TV credits not found`() = runTest {
        val result = TvMazeCreditsSource(FakePeopleApi()).tvCredits(PersonRef("Nobody"), tvOrigin)
        assertFalse(result.found)
        assertTrue(result.credits.isEmpty())
    }

    @Test
    fun `only a few same-name candidates are checked to protect the rate limit`() = runTest {
        val hits = (1L..10L).joinToString(",", "[", "]") { hitJson(it, "Sam Smith") }
        val api = FakePeopleApi(hits = hits)
        TvMazeCreditsSource(api).tvCredits(PersonRef("Sam Smith"), tvOrigin)
        assertEquals(TvMazeCreditsSource.MAX_NAME_CANDIDATES, api.creditCalls.size)
    }

    @Test
    fun `a person with an id and no credits is found with an empty list`() = runTest {
        val result = TvMazeCreditsSource(FakePeopleApi()).tvCredits(PersonRef("Ann", 5L), tvOrigin)
        assertTrue(result.found)
        assertTrue(result.credits.isEmpty())
    }

    @Test
    fun `a network problem or an HTTP error is passed on, with an id and by name`() = runTest {
        val http = retrofit2.HttpException(retrofit2.Response.error<String>(500, okhttp3.ResponseBody.create(null, "")))
        for (problem in listOf<Throwable>(java.io.IOException("down"), http)) {
            val byId = FakePeopleApi().apply { failWith = problem }
            assertTrue(runCatching { TvMazeCreditsSource(byId).tvCredits(PersonRef("Ann", 5L), tvOrigin) }.exceptionOrNull() === problem)
            val byName = FakePeopleApi().apply { failWith = problem }
            assertTrue(runCatching { TvMazeCreditsSource(byName).tvCredits(PersonRef("Ann"), tvOrigin) }.exceptionOrNull() === problem)
        }
    }

    @Test
    fun `once a candidate is confirmed the remaining candidates are not fetched`() = runTest {
        val api = FakePeopleApi(
            credits = mapOf(1L to "[$gameOfThrones]"),
            hits = "[${hitJson(1L, "Sam Smith")},${hitJson(2L, "Sam Smith")},${hitJson(3L, "Sam Smith")}]",
        )
        TvMazeCreditsSource(api).tvCredits(PersonRef("Sam Smith"), tvOrigin)
        assertEquals(listOf(1L), api.creditCalls)
    }
}
