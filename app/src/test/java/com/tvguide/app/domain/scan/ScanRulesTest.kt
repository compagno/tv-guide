package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.ranking.TitleRelevance
import com.tvguide.app.domain.search.MovieLanguageSource
import com.tvguide.app.testutil.FakeCatalogSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryScanLog
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

private class RecordingMovieLanguages(
    private val answers: Map<String, Set<String>> = emptyMap(),
    private val error: Throwable? = null,
) : MovieLanguageSource {
    val batches = mutableListOf<List<String>>()
    override suspend fun originalLanguages(imdbIds: List<String>): Map<String, Set<String>> {
        batches += imdbIds
        error?.let { throw it }
        return answers.filterKeys { it in imdbIds }
    }
}

/** English-only rule for the browse rows: TV by Cinemeta country, movies by Wikidata languages. */
class EnglishOnlyCatalogSourceTest {
    private val tvTop = ScanRequest.Top(TitleKind.TV, null)
    private val movieTop = ScanRequest.Top(TitleKind.MOVIE, null)

    private fun tv(id: String, country: String?, language: String? = null) =
        title(id = id).copy(country = country, language = language)

    private fun movie(id: String, country: String?) =
        title(id = id, kind = TitleKind.MOVIE).copy(country = country)

    @Test
    fun `tv titles are kept by country because the catalog has no language`() = runTest {
        val inner = FakeCatalogSource().apply {
            answer(tvTop, listOf(tv("a", "United States"), tv("b", "France"), tv("c", null), tv("d", "Australia"), tv("e", "France", language = "English")))
        }
        val languages = RecordingMovieLanguages()

        val result = EnglishOnlyCatalogSource(inner, languages).fetch(tvTop)

        assertEquals(listOf("a", "d", "e"), result.map { it.id })
        assertTrue("tv never asks Wikidata", languages.batches.isEmpty())
    }

    @Test
    fun `movies are checked against Wikidata in one batch and keep their order`() = runTest {
        val inner = FakeCatalogSource().apply {
            answer(movieTop, listOf(movie("tt1", "France"), movie("tt2", "United States"), movie("tt3", "Japan"), movie("tt4", "United States")))
        }
        val languages = RecordingMovieLanguages(
            mapOf("tt1" to setOf("English", "French"), "tt2" to setOf("Korean")),
            // tt3 and tt4 have no Wikidata entry: tt3 is Japanese (dropped), tt4 American (kept)
        )

        val result = EnglishOnlyCatalogSource(inner, languages).fetch(movieTop)

        assertEquals(listOf("tt1", "tt4"), result.map { it.id })
        assertEquals(listOf(listOf("tt1", "tt2", "tt3", "tt4")), languages.batches)
    }

    @Test
    fun `an empty catalog does not ask Wikidata`() = runTest {
        val languages = RecordingMovieLanguages()
        assertEquals(emptyList<Title>(), EnglishOnlyCatalogSource(FakeCatalogSource(), languages).fetch(movieTop))
        assertTrue(languages.batches.isEmpty())
    }

    @Test
    fun `when Wikidata is unreachable movies fall back to the country rule`() = runTest {
        val inner = FakeCatalogSource().apply { answer(movieTop, listOf(movie("tt1", "Canada"), movie("tt2", "Japan"))) }
        val result = EnglishOnlyCatalogSource(inner, RecordingMovieLanguages(error = IOException("down"))).fetch(movieTop)
        assertEquals(listOf("tt1"), result.map { it.id })
    }

    @Test
    fun `a failing inner source is passed on so the scan falls back to saved data`() = runTest {
        val inner = FakeCatalogSource().apply { fail(tvTop, IOException("offline")) }
        try {
            EnglishOnlyCatalogSource(inner, RecordingMovieLanguages()).fetch(tvTop)
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("offline", expected.message)
        }
    }
}

/** Ended and unaired shows from the Cinemeta catalog stay out of Top/Hero/Suggested (rule: TitleRelevance). */
class CatalogRelevanceTest {
    private val today = LocalDate.of(2026, 11, 5)

    @Test
    fun `parsed catalog status and release date decide what is relevant`() {
        val json = """{"metas":[
          {"imdb_id":"tt1","name":"Running","status":"Continuing","released":"2024-01-01T00:00:00.000Z"},
          {"imdb_id":"tt2","name":"Over","status":"Ended","released":"2010-01-01T00:00:00.000Z"},
          {"imdb_id":"tt3","name":"Not yet","status":"Continuing","released":"2027-01-01T00:00:00.000Z"},
          {"imdb_id":"tt4","name":"Undated","status":"Continuing"},
          {"imdb_id":"tt5","name":"Premieres today","status":"Continuing","released":"2026-11-05T00:00:00.000Z"}
        ]}"""
        val shows = com.tvguide.app.data.remote.cinemeta.CinemetaParser.parseCatalog(json, TitleKind.TV)
        assertEquals(listOf("tt1", "tt5"), shows.filter { TitleRelevance.isRelevant(it, today) }.map { it.id })
    }
}

/** The service filter is resolved per title, only for TV, only while a service filter is active. */
class ScanServiceFilterTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val source = FakeCatalogSource()
    private val cache = InMemoryTitleCache()
    private val log = InMemoryScanLog()
    private val network = FakeNetwork(onWifi = true)

    private val tvTop = ScanRequest.Top(TitleKind.TV, null)
    private val movieTop = ScanRequest.Top(TitleKind.MOVIE, null)
    private val netflixOnly = Filters(services = setOf(Service.NETFLIX))
    private val a = title("tt1", "A")
    private val b = title("tt2", "B")

    /** Gives tt1 Netflix and tt2 Hulu; remembers what it was asked. */
    private class FakeEnricher(private val error: Throwable? = null) : ServiceEnricher {
        val asked = mutableListOf<List<String>>()
        override suspend fun withServices(titles: List<Title>): List<Title> {
            asked += titles.map { it.id }
            error?.let { throw it }
            return titles.map {
                when (it.id) {
                    "tt1" -> it.copy(service = Service.NETFLIX)
                    "tt2" -> it.copy(service = Service.HULU)
                    else -> it
                }
            }
        }
    }

    private fun scanner(enricher: ServiceEnricher) = ScanTitles(source, cache, log, network, clock, enricher)

    @Test
    fun `with a service filter the returned tv titles have their service filled in`() = runTest {
        source.answer(tvTop, listOf(a, b))
        val outcome = scanner(FakeEnricher()).scan(TitleKind.TV, netflixOnly)
        assertEquals(listOf(Service.NETFLIX, Service.HULU), outcome.titles.map { it.service })
    }

    @Test
    fun `the looked up services are saved with the titles`() = runTest {
        source.answer(tvTop, listOf(a, b))
        scanner(FakeEnricher()).scan(TitleKind.TV, netflixOnly)
        assertEquals(listOf(Service.NETFLIX, Service.HULU), cache.load(TitleKind.TV).map { it.service })
    }

    @Test
    fun `without a service filter nothing is looked up`() = runTest {
        source.answer(tvTop, listOf(a, b))
        val enricher = FakeEnricher()
        scanner(enricher).scan(TitleKind.TV, Filters(genres = setOf("Drama")))
        assertTrue(enricher.asked.isEmpty())
    }

    @Test
    fun `movies never look up services even when a service filter is saved`() = runTest {
        source.answer(movieTop, listOf(title("tt9", kind = TitleKind.MOVIE)))
        val enricher = FakeEnricher()
        scanner(enricher).scan(TitleKind.MOVIE, netflixOnly)
        assertTrue(enricher.asked.isEmpty())
    }

    @Test
    fun `when the scan is skipped because it was recent, saved titles still get their services`() = runTest {
        source.answer(tvTop, listOf(a, b))
        val enricher = FakeEnricher()
        scanner(enricher).scan(TitleKind.TV, Filters.NONE) // fills the cache and the scan log, no services yet
        clock.advance(Duration.ofHours(1))

        val outcome = scanner(enricher).scan(TitleKind.TV, netflixOnly) // 24h skip applies to the fetch only

        assertEquals(listOf(Service.NETFLIX, Service.HULU), outcome.titles.map { it.service })
        assertEquals("the catalog was fetched once", 1, source.requests.size)
    }

    @Test
    fun `off Wi-Fi no lookups are made`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(a, b))
        network.onWifi = false
        val enricher = FakeEnricher()
        val outcome = scanner(enricher).scan(TitleKind.TV, netflixOnly)
        assertTrue(enricher.asked.isEmpty())
        assertEquals(listOf("tt1", "tt2"), outcome.titles.map { it.id })
    }

    @Test
    fun `a failing lookup does not lose the titles`() = runTest {
        source.answer(tvTop, listOf(a, b))
        val outcome = scanner(FakeEnricher(error = IOException("tvmaze down"))).scan(TitleKind.TV, netflixOnly)
        assertEquals(listOf("tt1", "tt2"), outcome.titles.map { it.id })
    }
}
