package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.wikidata.WikidataApi
import com.tvguide.app.data.remote.wikidata.WikidataLanguageSource
import com.tvguide.app.data.remote.wikidata.WikidataParser
import com.tvguide.app.data.remote.wikidata.WikidataQuery
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/** Answer shape copied from a real query to https://query.wikidata.org/sparql (checked 2026-11-05). */
private fun binding(imdb: String, language: String?) = buildString {
    append("""{"imdb":{"type":"literal","value":"$imdb"}""")
    if (language != null) append(""","langLabel":{"xml:lang":"en","type":"literal","value":"$language"}""")
    append("}")
}

private fun answer(vararg bindings: String) =
    """{"head":{"vars":["imdb","langLabel"]},"results":{"bindings":[${bindings.joinToString(",")}]}}"""

class WikidataQueryTest {
    @Test
    fun `asks for the language of each IMDb id through the IMDb id and original language properties`() {
        val query = WikidataQuery.build(listOf("tt0468569", "tt0107120"))
        assertTrue(query.contains("\"tt0468569\""))
        assertTrue(query.contains("\"tt0107120\""))
        assertTrue("IMDb id property", query.contains("wdt:P345"))
        assertTrue("original language property", query.contains("wdt:P364"))
        assertTrue("a movie without language must still be answered", query.contains("OPTIONAL"))
    }

    @Test
    fun `text that is not an IMDb id never reaches the query`() {
        val query = WikidataQuery.build(listOf("tt1", "x\"} } DROP", "tt2"))
        assertFalse(query.contains("DROP"))
        assertTrue(query.contains("\"tt1\"") && query.contains("\"tt2\""))
    }
}

class WikidataParserTest {
    @Test
    fun `groups languages by IMDb id`() {
        val parsed = WikidataParser.parseLanguages(
            answer(binding("tt1", "English"), binding("tt1", "French"), binding("tt2", "Korean")),
        )
        assertEquals(mapOf("tt1" to setOf("English", "French"), "tt2" to setOf("Korean")), parsed)
    }

    @Test
    fun `an entry without a language is an entry with an empty set`() {
        assertEquals(mapOf("tt1" to emptySet<String>()), WikidataParser.parseLanguages(answer(binding("tt1", null))))
    }

    @Test
    fun `an id Wikidata does not know is simply absent`() {
        assertEquals(emptyMap<String, Set<String>>(), WikidataParser.parseLanguages(answer()))
    }

    @Test
    fun `a broken binding is skipped and the others are kept`() {
        val parsed = WikidataParser.parseLanguages(answer("""{"langLabel":{"value":"English"}}""", binding("tt2", "English")))
        assertEquals(mapOf("tt2" to setOf("English")), parsed)
    }

    @Test
    fun `an answer that is not a SPARQL result is reported`() {
        for (bad in listOf("<html>Too many requests</html>", "{}", "[]")) {
            try {
                WikidataParser.parseLanguages(bad)
                fail("expected CatalogParseException for $bad")
            } catch (expected: CatalogParseException) {
                // ok
            }
        }
    }
}

class WikidataLanguageSourceTest {
    private class FakeWikidata(private val error: Throwable? = null) : WikidataApi {
        val queries = mutableListOf<String>()
        override suspend fun sparql(query: String): String {
            queries += query
            error?.let { throw it }
            // Answer English for every id mentioned in the query.
            val ids = Regex("\"(tt\\d+)\"").findAll(query).map { it.groupValues[1] }.toList()
            return answer(*ids.map { binding(it, "English") }.toTypedArray())
        }
    }

    @Test
    fun `250 ids are asked in batches of 100 and the answers are merged`() = runTest {
        val api = FakeWikidata()
        val ids = (1..250).map { "tt$it" }

        val result = WikidataLanguageSource(api).originalLanguages(ids)

        assertEquals(3, api.queries.size)
        assertEquals(setOf("English"), result["tt250"])
        assertEquals(ids.toSet(), result.keys)
        assertEquals(100, WikidataLanguageSource.BATCH_SIZE)
    }

    @Test
    fun `a repeated id is asked once`() = runTest {
        val api = FakeWikidata()
        WikidataLanguageSource(api).originalLanguages(listOf("tt1", "tt1"))
        assertEquals(1, Regex("\"tt1\"").findAll(api.queries.single()).count())
    }

    @Test
    fun `no ids means no call`() = runTest {
        val api = FakeWikidata()
        assertEquals(emptyMap<String, Set<String>>(), WikidataLanguageSource(api).originalLanguages(emptyList()))
        assertTrue(api.queries.isEmpty())
    }

    @Test
    fun `a network error is passed on`() = runTest {
        try {
            WikidataLanguageSource(FakeWikidata(IOException("down"))).originalLanguages(listOf("tt1"))
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("down", expected.message)
        }
    }
}
