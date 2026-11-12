package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.wikidata.WikidataApi
import com.tvguide.app.data.remote.wikidata.WikidataCreditsParser
import com.tvguide.app.data.remote.wikidata.WikidataCreditsQuery
import com.tvguide.app.data.remote.wikidata.WikidataMovieCreditsSource
import com.tvguide.app.data.remote.wikidata.WikidataSearchApi
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wikidata movie credits: finding the person by exact name, reading their works, choosing the right person. */
class WikidataCreditsTest {
    // ---- the search answer ----

    private fun searchJson(vararg entries: Pair<String, String>) =
        """{"search":[${entries.joinToString(",") { (id, label) -> """{"id":"$id","label":"$label"}""" }}]}"""

    @Test
    fun `only entries whose label equals the name are kept`() {
        val json = searchJson("Q1" to "Ann Actor", "Q2" to "Ann Actors", "Q3" to "ann actor", "Q4" to "Dr Ann Actor")
        assertEquals(listOf("Q1", "Q3"), WikidataCreditsParser.parsePersonIds(json, "  Ann Actor "))
    }

    @Test
    fun `an entry without a label is skipped and an empty search gives no ids`() {
        assertTrue(WikidataCreditsParser.parsePersonIds("""{"search":[{"id":"Q1"}]}""", "Ann").isEmpty())
        assertTrue(WikidataCreditsParser.parsePersonIds("""{"search":[]}""", "Ann").isEmpty())
    }

    // ---- the SPARQL text ----

    @Test
    fun `the query lists the given people and asks for IMDb ids`() {
        val query = WikidataCreditsQuery.build(listOf("Q235132", "Q42"))
        assertTrue(query.contains("wd:Q235132"))
        assertTrue(query.contains("wd:Q42"))
        assertTrue(query.contains("P345"))
    }

    @Test
    fun `a strange id can never change the query`() {
        val query = WikidataCreditsQuery.build(listOf("Q1", "Q2 } DROP", "wd:Q3"))
        assertTrue(query.contains("wd:Q1"))
        assertFalse(query.contains("DROP"))
        assertFalse(query.contains("wd:wd:"))
    }

    // ---- the SPARQL answer ----

    private fun row(
        person: String = "Q1",
        imdb: String? = "tt1",
        name: String? = "A Film",
        released: String? = "2019-05-01T00:00:00Z",
        languages: String = "English",
        countries: String = "United Kingdom",
        isFilm: Boolean = true,
    ): String {
        val fields = buildList {
            add(""""person":{"type":"uri","value":"http://www.wikidata.org/entity/$person"}""")
            imdb?.let { add(""""imdb":{"type":"literal","value":"$it"}""") }
            name?.let { add(""""name":{"type":"literal","value":"$it"}""") }
            released?.let { add(""""released":{"type":"literal","value":"$it"}""") }
            add(""""languages":{"type":"literal","value":"$languages"}""")
            add(""""countries":{"type":"literal","value":"$countries"}""")
            add(""""isFilm":{"type":"literal","value":"$isFilm"}""")
        }
        return "{${fields.joinToString(",")}}"
    }

    private fun sparqlJson(vararg rows: String) = """{"head":{"vars":[]},"results":{"bindings":[${rows.joinToString(",")}]}}"""

    @Test
    fun `a work has person, IMDb id, name, year, languages, countries and the film flag`() {
        val work = WikidataCreditsParser.parseWorks(sparqlJson(row(languages = "English|French", countries = "France|United Kingdom"))).single()
        assertEquals("Q1", work.personId)
        assertEquals("tt1", work.imdbId)
        assertEquals("A Film", work.name)
        assertEquals(2019, work.year)
        assertEquals(setOf("English", "French"), work.languages)
        assertEquals(setOf("France", "United Kingdom"), work.countries)
        assertTrue(work.isFilm)
    }

    @Test
    fun `empty language and country texts give empty sets`() {
        val work = WikidataCreditsParser.parseWorks(sparqlJson(row(languages = "", countries = ""))).single()
        assertTrue(work.languages.isEmpty())
        assertTrue(work.countries.isEmpty())
    }

    @Test
    fun `a missing release date gives no year`() {
        assertNull(WikidataCreditsParser.parseWorks(sparqlJson(row(released = null))).single().year)
    }

    @Test
    fun `a series row is not a film`() {
        assertFalse(WikidataCreditsParser.parseWorks(sparqlJson(row(isFilm = false))).single().isFilm)
    }

    @Test
    fun `rows without an IMDb id are skipped`() {
        assertTrue(WikidataCreditsParser.parseWorks(sparqlJson(row(imdb = null))).isEmpty())
    }

    @Test
    fun `no rows give no works`() {
        assertTrue(WikidataCreditsParser.parseWorks(sparqlJson()).isEmpty())
    }

    // ---- the source ----

    private class FakeSearch(private val json: String, private val failWith: Throwable? = null) : WikidataSearchApi {
        val names = mutableListOf<String>()
        override suspend fun searchPeople(name: String): String {
            names += name
            failWith?.let { throw it }
            return json
        }
    }

    private class FakeSparql(private val json: String, private val failWith: Throwable? = null) : WikidataApi {
        val queries = mutableListOf<String>()
        override suspend fun sparql(query: String): String {
            queries += query
            failWith?.let { throw it }
            return json
        }
    }

    private val tvOrigin = TitleRef("tt0944947", TitleKind.TV)
    private val movieOrigin = TitleRef("tt100", TitleKind.MOVIE)

    private fun source(search: String, sparql: String) = WikidataMovieCreditsSource(FakeSearch(search), FakeSparql(sparql))

    @Test
    fun `films of the person who was on the origin title are returned as movie credits`() = runTest {
        val works = sparqlJson(
            row("Q1", "tt100", "Origin Movie", "2020-01-01T00:00:00Z"),
            row("Q1", "tt200", "Second Movie", "2015-06-01T00:00:00Z", languages = "French", countries = "France"),
        )
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, tvMazeConfirmed = false)
        assertEquals(listOf("tt100", "tt200"), credits.map { it.title.id })
        val second = credits[1]
        assertEquals(TitleKind.MOVIE, second.title.kind)
        assertEquals("Second Movie", second.title.name)
        assertEquals(2015, second.title.year)
        assertEquals(setOf("French"), second.originalLanguages)
        assertEquals("France", second.title.country)
        assertEquals("https://images.metahub.space/poster/medium/tt200/img", second.title.imageUrl)
    }

    @Test
    fun `series rows are not returned as movies but still confirm the person for a TV origin`() = runTest {
        val works = sparqlJson(
            row("Q1", "tt0944947", "Game of Thrones", isFilm = false),
            row("Q1", "tt200", "A Film"),
        )
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), tvOrigin, tvMazeConfirmed = false)
        assertEquals(listOf("tt200"), credits.map { it.title.id })
    }

    @Test
    fun `with two people of the same name only the one on the origin title is used`() = runTest {
        val works = sparqlJson(
            row("Q1", "tt300", "Other Persons Film"),
            row("Q2", "tt0944947", "Game of Thrones", isFilm = false),
            row("Q2", "tt200", "Right Persons Film"),
        )
        val credits = source(searchJson("Q1" to "Sam Smith", "Q2" to "Sam Smith"), works)
            .movieCredits(PersonRef("Sam Smith"), tvOrigin, tvMazeConfirmed = true)
        assertEquals(listOf("tt200"), credits.map { it.title.id })
    }

    @Test
    fun `a name match whose works do not include the origin is not accepted without TVmaze confirmation`() = runTest {
        val works = sparqlJson(row("Q1", "tt200", "Some Film"))
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, tvMazeConfirmed = false)
        assertTrue(credits.isEmpty())
    }

    @Test
    fun `a TV origin confirmed by TVmaze accepts the one and only person with works`() = runTest {
        val works = sparqlJson(row("Q1", "tt200", "Some Film"))
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor", 5L), tvOrigin, tvMazeConfirmed = true)
        assertEquals(listOf("tt200"), credits.map { it.title.id })
    }

    @Test
    fun `TVmaze confirmation is not enough when several people with that name have works and none is on the origin`() = runTest {
        val works = sparqlJson(row("Q1", "tt200", "Film A"), row("Q2", "tt300", "Film B"))
        val credits = source(searchJson("Q1" to "Sam Smith", "Q2" to "Sam Smith"), works)
            .movieCredits(PersonRef("Sam Smith", 5L), tvOrigin, tvMazeConfirmed = true)
        assertTrue(credits.isEmpty())
    }

    @Test
    fun `a movie origin that is not listed on Wikidata gives no movies even with one candidate`() = runTest {
        val works = sparqlJson(row("Q1", "tt200", "Some Film"))
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, tvMazeConfirmed = false)
        assertTrue(credits.isEmpty())
    }

    @Test
    fun `the same film in several rows is listed once`() = runTest {
        val works = sparqlJson(row("Q1", "tt100", "Origin Movie"), row("Q1", "tt100", "Origin Movie"))
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, tvMazeConfirmed = false)
        assertEquals(1, credits.size)
    }

    @Test
    fun `no person with that exact name means no credits and no film query`() = runTest {
        val sparql = FakeSparql(sparqlJson())
        val credits = WikidataMovieCreditsSource(FakeSearch(searchJson("Q1" to "Someone Else")), sparql)
            .movieCredits(PersonRef("Ann Actor"), tvOrigin, tvMazeConfirmed = true)
        assertTrue(credits.isEmpty())
        assertTrue(sparql.queries.isEmpty())
    }

    @Test
    fun `the person is searched by name`() = runTest {
        val search = FakeSearch(searchJson())
        WikidataMovieCreditsSource(search, FakeSparql(sparqlJson())).movieCredits(PersonRef("Ann Actor"), tvOrigin, tvMazeConfirmed = true)
        assertEquals(listOf("Ann Actor"), search.names)
    }

    @Test
    fun `countries are joined with a comma so the app English rule can read them`() = runTest {
        val works = sparqlJson(row("Q1", "tt100", "Origin Movie", countries = "France|United Kingdom"))
        val credit = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, false).single()
        assertEquals("France, United Kingdom", credit.title.country)
    }

    @Test
    fun `a film without countries has no country text`() = runTest {
        val works = sparqlJson(row("Q1", "tt100", "Origin Movie", countries = ""))
        val credit = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, false).single()
        assertNull(credit.title.country)
    }

    @Test
    fun `only a limited number of same-name people go into the film query`() = runTest {
        val sparql = FakeSparql(sparqlJson())
        val entries = (101..130).map { "Q$it" to "Sam Smith" }.toTypedArray()
        WikidataMovieCreditsSource(FakeSearch(searchJson(*entries)), sparql).movieCredits(PersonRef("Sam Smith"), tvOrigin, true)
        assertEquals(1, sparql.queries.size)
        assertEquals(WikidataMovieCreditsSource.MAX_CANDIDATES, Regex("wd:Q1[0-9][0-9]\\b").findAll(sparql.queries.single()).count())
    }

    @Test
    fun `a network problem in the search or the film query is passed on`() = runTest {
        val problem = java.io.IOException("down")
        val searchFails = WikidataMovieCreditsSource(FakeSearch("{}", problem), FakeSparql(sparqlJson()))
        assertTrue(runCatching { searchFails.movieCredits(PersonRef("Ann"), tvOrigin, true) }.exceptionOrNull() === problem)
        val sparqlFails = WikidataMovieCreditsSource(FakeSearch(searchJson("Q1" to "Ann")), FakeSparql("{}", problem))
        assertTrue(runCatching { sparqlFails.movieCredits(PersonRef("Ann"), tvOrigin, true) }.exceptionOrNull() === problem)
    }

    @Test
    fun `a film whose label is only a Wikidata Q id has no name and is skipped`() = runTest {
        val works = sparqlJson(row("Q1", "tt100", "Origin Movie"), row("Q1", "tt200", "Q15140437"))
        val credits = source(searchJson("Q1" to "Ann Actor"), works).movieCredits(PersonRef("Ann Actor"), movieOrigin, false)
        assertEquals(listOf("tt100"), credits.map { it.title.id })
    }

    @Test
    fun `the parser treats a Q id label as a missing name`() {
        assertNull(WikidataCreditsParser.parseWorks(sparqlJson(row(name = "Q42"))).single().name)
    }
}
