package com.tvguide.app.domain.search

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/** Source double: answers a fixed list (or fails), optionally runs [onCall] first, remembers what it was asked. */
internal class FakeCandidateSource(
    private val hits: List<Title> = emptyList(),
    private val error: Throwable? = null,
    private val onCall: suspend () -> Unit = {},
) : SearchCandidateSource {
    val asked = mutableListOf<Pair<TitleKind, String>>()
    override suspend fun search(kind: TitleKind, query: String): List<Title> {
        asked += kind to query
        onCall()
        error?.let { throw it }
        return hits
    }
}

internal class FakeDetailsSource(
    private val byId: Map<String, Title> = emptyMap(),
    private val failingIds: Set<String> = emptySet(),
) : TitleDetailsSource {
    val askedIds = mutableListOf<String>()
    override suspend fun details(kind: TitleKind, imdbId: String): Title? {
        askedIds += imdbId
        if (imdbId in failingIds) throw IOException("details failed for $imdbId")
        return byId[imdbId]
    }
}

internal class FakeLanguageSource(
    private val languages: Map<String, Set<String>> = emptyMap(),
    private val error: Throwable? = null,
) : MovieLanguageSource {
    val batches = mutableListOf<List<String>>()
    override suspend fun originalLanguages(imdbIds: List<String>): Map<String, Set<String>> {
        batches += imdbIds
        error?.let { throw it }
        return languages.filterKeys { it in imdbIds }
    }
}

class OnlineSearchTest {
    private fun search(
        cinemeta: SearchCandidateSource = FakeCandidateSource(),
        tvMaze: SearchCandidateSource = FakeCandidateSource(),
        details: TitleDetailsSource = FakeDetailsSource(),
        languages: MovieLanguageSource = FakeLanguageSource(),
        kind: TitleKind = TitleKind.TV,
        filters: Filters = Filters.NONE,
    ) = suspend { OnlineSearch(cinemeta, tvMaze, details, languages).search("sev", kind, filters) }

    /** A Cinemeta hit: name, poster and year only (no genres, language or service yet). */
    private fun stub(id: String, name: String = id, kind: TitleKind = TitleKind.TV) =
        title(id = id, name = name, kind = kind, imageUrl = "https://img/$id", year = 2022)

    /** What Cinemeta /meta later adds for [id]. */
    private fun meta(id: String, genres: List<String> = listOf("Drama"), country: String? = "United States", kind: TitleKind = TitleKind.TV) =
        title(id = id, kind = kind, genres = genres, rating = 8.0).copy(country = country)

    // ---- merging ----

    @Test
    fun `the same IMDb id from both sources becomes one title with the best of each`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1", "Severance")))
        val tvMaze = FakeCandidateSource(
            listOf(title(id = "tt1", name = "Severance (TVmaze)", service = Service.APPLE_TV_PLUS, genres = listOf("Science-Fiction")).copy(language = "English")),
        )
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1", genres = listOf("Drama", "Sci-Fi"))))

        val result = search(cinemeta, tvMaze, details)().matches.single()

        assertEquals("tt1", result.id)
        assertEquals("Cinemeta name and poster win", "Severance", result.name)
        assertEquals("https://img/tt1", result.imageUrl)
        assertEquals("Cinemeta genres win (same names as the filter chips)", listOf("Drama", "Sci-Fi"), result.genres)
        assertEquals("TVmaze knows the service", Service.APPLE_TV_PLUS, result.service)
        assertEquals("English", result.language)
        assertEquals(8.0, result.rating!!, 0.0)
    }

    @Test
    fun `Cinemeta hits come first in their order then TVmaze-only hits`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"), stub("tt2")))
        val tvMaze = FakeCandidateSource(listOf(title(id = "tt3").copy(language = "English"), title(id = "tt1").copy(language = "English")))
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1"), "tt2" to meta("tt2"), "tt3" to meta("tt3")))

        assertEquals(listOf("tt1", "tt2", "tt3"), search(cinemeta, tvMaze, details)().matches.map { it.id })
    }

    @Test
    fun `both sources are asked for the section and the query at the same time`() = runTest {
        val cinemetaStarted = CompletableDeferred<Unit>()
        val tvMazeStarted = CompletableDeferred<Unit>()
        // Each source waits until the other one has started. One after the other would wait forever.
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"))) { cinemetaStarted.complete(Unit); withTimeout(1_000) { tvMazeStarted.await() } }
        val tvMaze = FakeCandidateSource(emptyList()) { tvMazeStarted.complete(Unit); withTimeout(1_000) { cinemetaStarted.await() } }

        val result = search(cinemeta, tvMaze, FakeDetailsSource(mapOf("tt1" to meta("tt1"))))()

        assertEquals("a sequential implementation would have failed with a timeout instead", listOf("tt1"), result.matches.map { it.id })
        assertEquals(listOf(TitleKind.TV to "sev"), cinemeta.asked)
        assertEquals(listOf(TitleKind.TV to "sev"), tvMaze.asked)
    }

    @Test
    fun `when one source fails the other one still gives results`() = runTest {
        val cinemeta = FakeCandidateSource(error = IOException("cinemeta down"))
        val tvMaze = FakeCandidateSource(listOf(title(id = "tt3", genres = listOf("Drama")).copy(language = "English")))
        assertEquals(listOf("tt3"), search(cinemeta, tvMaze)().matches.map { it.id })
    }

    @Test
    fun `when one source fails and the other finds nothing the search fails so the user can retry`() = runTest {
        val failing = FakeCandidateSource(error = IOException("tvmaze down"))
        try {
            search(FakeCandidateSource(emptyList()), failing)()
            fail("expected IOException")
        } catch (expected: IOException) {
            // ok
        }
        try {
            search(failing, FakeCandidateSource(emptyList()))()
            fail("expected IOException")
        } catch (expected: IOException) {
            // ok
        }
    }

    @Test
    fun `when both sources work but find nothing there are simply no results`() = runTest {
        val result = search(FakeCandidateSource(emptyList()), FakeCandidateSource(emptyList()))()
        assertEquals(emptyList<Title>(), result.matches)
    }

    @Test
    fun `when both sources fail the search fails`() = runTest {
        val failing = FakeCandidateSource(error = IOException("down"))
        try {
            search(failing, FakeCandidateSource(error = IOException("down too")))()
            fail("expected IOException")
        } catch (expected: IOException) {
            // ok
        }
    }

    @Test
    fun `no hits at all gives an empty result`() = runTest {
        val result = search()()
        assertEquals(emptyList<Title>(), result.matches)
        assertEquals(0, result.filteredOut)
    }

    // ---- lazy enrichment ----

    @Test
    fun `details are fetched only for the first ten results`() = runTest {
        val hits = (1..12).map { stub("tt$it") }
        val details = FakeDetailsSource((1..12).associate { "tt$it" to meta("tt$it") })

        search(FakeCandidateSource(hits), details = details)()

        assertEquals((1..10).map { "tt$it" }.toSet(), details.askedIds.toSet())
        assertEquals("each title is fetched once", 10, details.askedIds.size)
    }

    @Test
    fun `hits beyond the first ten are kept only when TVmaze confirms English`() = runTest {
        // 13 Cinemeta hits. The first ten get details (country United States). tt2 is French according to TVmaze.
        val cinemeta = FakeCandidateSource((1..13).map { stub("tt$it") })
        val tvMaze = FakeCandidateSource(
            listOf(
                title(id = "tt2").copy(language = "French"),
                title(id = "tt11").copy(language = "English"), // confirmed English: kept
                title(id = "tt12").copy(language = "French"), // confirmed French: dropped
            ),
        )
        // tt13 is not known to TVmaze at all and was never enriched: dropped.
        val details = FakeDetailsSource((1..13).associate { "tt$it" to meta("tt$it") })

        val result = search(cinemeta, tvMaze, details)()

        assertEquals(
            listOf("tt1", "tt3", "tt4", "tt5", "tt6", "tt7", "tt8", "tt9", "tt10", "tt11"),
            result.matches.map { it.id },
        )
        assertEquals("the first ten Cinemeta hits are enriched even though tt2 is dropped later", (1..10).map { "tt$it" }.toSet(), details.askedIds.toSet())
    }

    @Test
    fun `a failing details call only costs that title its genres`() = runTest {
        val details = FakeDetailsSource(mapOf("tt2" to meta("tt2", genres = listOf("Comedy"))), failingIds = setOf("tt1"))
        val tvMaze = FakeCandidateSource(listOf(title(id = "tt1").copy(language = "English"), title(id = "tt2").copy(language = "English")))

        val result = search(FakeCandidateSource(), tvMaze, details)()

        assertEquals(listOf("tt1", "tt2"), result.matches.map { it.id })
        assertEquals(emptyList<String>(), result.matches[0].genres)
        assertEquals(listOf("Comedy"), result.matches[1].genres)
    }

    // ---- English only: series ----

    @Test
    fun `series keep TVmaze English and drop other languages`() = runTest {
        val tvMaze = FakeCandidateSource(
            listOf(title(id = "tt1").copy(language = "English"), title(id = "tt2").copy(language = "French")),
        )
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1", country = "France"), "tt2" to meta("tt2", country = "United States")))
        assertEquals(listOf("tt1"), search(FakeCandidateSource(), tvMaze, details)().matches.map { it.id })
    }

    @Test
    fun `series without TVmaze language use the Cinemeta country`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"), stub("tt2")))
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1", country = "Canada"), "tt2" to meta("tt2", country = "Japan")))
        assertEquals(listOf("tt1"), search(cinemeta, details = details)().matches.map { it.id })
    }

    @Test
    fun `series search never asks Wikidata`() = runTest {
        val languages = FakeLanguageSource()
        search(FakeCandidateSource(listOf(stub("tt1"))), details = FakeDetailsSource(mapOf("tt1" to meta("tt1"))), languages = languages)()
        assertTrue(languages.batches.isEmpty())
    }

    // ---- English only: movies ----

    @Test
    fun `movies are checked against Wikidata in one batch`() = runTest {
        val hits = listOf(stub("tt1", kind = TitleKind.MOVIE), stub("tt2", kind = TitleKind.MOVIE), stub("tt3", kind = TitleKind.MOVIE))
        val languages = FakeLanguageSource(mapOf("tt1" to setOf("English"), "tt2" to setOf("French")))
        val details = FakeDetailsSource(hits.associate { it.id to meta(it.id, country = "United States", kind = TitleKind.MOVIE) })

        val result = search(FakeCandidateSource(hits), details = details, languages = languages, kind = TitleKind.MOVIE)()

        assertEquals("one batched call with every id", 1, languages.batches.size)
        assertEquals(setOf("tt1", "tt2", "tt3"), languages.batches.single().toSet())
        // tt1 English; tt2 French only; tt3 has no Wikidata entry and was made in the US.
        assertEquals(listOf("tt1", "tt3"), result.matches.map { it.id })
    }

    @Test
    fun `movie without Wikidata entry from a non English country is dropped`() = runTest {
        val hit = stub("tt1", kind = TitleKind.MOVIE)
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1", country = "Japan", kind = TitleKind.MOVIE)))
        assertEquals(emptyList<Title>(), search(FakeCandidateSource(listOf(hit)), details = details, kind = TitleKind.MOVIE)().matches)
    }

    @Test
    fun `when Wikidata is unreachable movies fall back to the country rule`() = runTest {
        val hits = listOf(stub("tt1", kind = TitleKind.MOVIE), stub("tt2", kind = TitleKind.MOVIE))
        val details = FakeDetailsSource(
            mapOf(
                "tt1" to meta("tt1", country = "United States", kind = TitleKind.MOVIE),
                "tt2" to meta("tt2", country = "Japan", kind = TitleKind.MOVIE),
            ),
        )
        val languages = FakeLanguageSource(error = IOException("wikidata down"))

        val result = search(FakeCandidateSource(hits), details = details, languages = languages, kind = TitleKind.MOVIE)()

        assertEquals(listOf("tt1"), result.matches.map { it.id })
    }

    // ---- filters ----

    @Test
    fun `genre filter keeps matching titles ignoring case and excludes titles with unknown genres`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"), stub("tt2"), stub("tt3")))
        val details = FakeDetailsSource(
            mapOf(
                "tt1" to meta("tt1", genres = listOf("drama", "Mystery")),
                "tt2" to meta("tt2", genres = listOf("Comedy")),
                "tt3" to meta("tt3", genres = emptyList()),
            ),
        )
        val result = search(cinemeta, details = details, filters = Filters(genres = setOf("Drama")))()
        assertEquals(listOf("tt1"), result.matches.map { it.id })
    }

    @Test
    fun `without a genre filter titles with unknown genres are kept`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt3")))
        val details = FakeDetailsSource(mapOf("tt3" to meta("tt3", genres = emptyList())))
        assertEquals(listOf("tt3"), search(cinemeta, details = details)().matches.map { it.id })
    }

    @Test
    fun `service filter keeps only shows on that service and drops shows with unknown service`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"), stub("tt2"), stub("tt3")))
        val tvMaze = FakeCandidateSource(
            listOf(
                title(id = "tt1", service = Service.NETFLIX).copy(language = "English"),
                title(id = "tt2", service = Service.HULU).copy(language = "English"),
            ),
        )
        val details = FakeDetailsSource((1..3).associate { "tt$it" to meta("tt$it") })

        val result = search(cinemeta, tvMaze, details, filters = Filters(services = setOf(Service.NETFLIX)))()

        assertEquals(listOf("tt1"), result.matches.map { it.id })
    }

    @Test
    fun `movies ignore the service filter`() = runTest {
        val hit = stub("tt1", kind = TitleKind.MOVIE)
        val details = FakeDetailsSource(mapOf("tt1" to meta("tt1", kind = TitleKind.MOVIE)))
        val languages = FakeLanguageSource(mapOf("tt1" to setOf("English")))
        val result = search(FakeCandidateSource(listOf(hit)), details = details, languages = languages, kind = TitleKind.MOVIE, filters = Filters(services = setOf(Service.HULU)))()
        assertEquals(listOf("tt1"), result.matches.map { it.id })
    }

    @Test
    fun `filteredOut counts English titles that only the filters hid`() = runTest {
        val cinemeta = FakeCandidateSource(listOf(stub("tt1"), stub("tt2"), stub("tt3")))
        val details = FakeDetailsSource(
            mapOf(
                "tt1" to meta("tt1", genres = listOf("Comedy")),
                "tt2" to meta("tt2", genres = listOf("Comedy")),
                "tt3" to meta("tt3", genres = listOf("Comedy"), country = "Japan"), // not English: not counted
            ),
        )
        val result = search(cinemeta, details = details, filters = Filters(genres = setOf("Drama")))()
        assertEquals(emptyList<Title>(), result.matches)
        assertEquals(2, result.filteredOut)
    }
}
