package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeCatalogSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryScanLog
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant

/**
 * Decision (owner confirmation pending): the 24h skip is tracked PER REQUEST, and `ScanTitles` (with
 * `ScanPolicy`) owns that rule; the ViewModel just asks for a scan every time.
 * Uses the real planner and policy with in-memory fakes at the edges (network, storage, clock). */
class ScanTitlesTest {
    private val start = Instant.parse("2026-11-05T10:00:00Z")
    private val clock = MutableClock(start)
    private val source = FakeCatalogSource()
    private val cache = InMemoryTitleCache()
    private val log = InMemoryScanLog()
    private val network = FakeNetwork(onWifi = true)
    private val scanner = ScanTitles(source, cache, log, network, clock)

    // Two different "top" requests (a Drama list and a Comedy list); the names are historical.
    private val netflix: ScanRequest = ScanRequest.Top(TitleKind.TV, "Drama")
    private val hbo: ScanRequest = ScanRequest.Top(TitleKind.TV, "Comedy")
    private val stranger = title("tv1", "Stranger Things", service = Service.NETFLIX, rating = 8.4)
    private val thrones = title("tv2", "Game of Thrones", service = Service.HBO, rating = 8.9)
    private val onlyNetflix = Filters(genres = setOf("Drama"))

    @Test
    fun `fetches only what the filters need`() = runTest {
        scanner.scan(TitleKind.TV, onlyNetflix)
        assertEquals(listOf<ScanRequest>(netflix), source.requests)
    }

    @Test
    fun `without filters fetches one general top list`() = runTest {
        scanner.scan(TitleKind.TV, Filters.NONE)
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, null)), source.requests)
    }

    @Test
    fun `fresh scan returns fetched titles and marks them fresh`() = runTest {
        source.answer(netflix, listOf(stranger))
        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)
        assertEquals(listOf(stranger), outcome.titles)
        assertEquals(ScanStatus.Fresh, outcome.status)
    }

    @Test
    fun `fetched titles are saved for later`() = runTest {
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.TV, onlyNetflix)
        assertEquals(listOf(stranger), cache.load(TitleKind.TV))
    }

    @Test
    fun `a second scan within 24 hours uses saved data and does not touch the network`() = runTest {
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        clock.advance(Duration.ofHours(23))

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertTrue(source.requests.isEmpty())
        assertEquals(listOf(stranger), outcome.titles)
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.SCANNED_RECENTLY), outcome.status)
    }

    @Test
    fun `after 24 hours the section is scanned again`() = runTest {
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        clock.advance(Duration.ofHours(24))

        scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(listOf<ScanRequest>(netflix), source.requests)
    }

    @Test
    fun `changing filters to something not yet fetched fetches only the missing part`() = runTest {
        source.answer(netflix, listOf(stranger))
        source.answer(hbo, listOf(thrones))
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        clock.advance(Duration.ofHours(1))

        val outcome = scanner.scan(TitleKind.TV, Filters(genres = setOf("Drama", "Comedy")))

        assertEquals("Drama was fresh, only Comedy is fetched", listOf<ScanRequest>(hbo), source.requests)
        assertEquals(setOf(stranger, thrones), outcome.titles.toSet())
        assertEquals(ScanStatus.Fresh, outcome.status)
    }

    @Test
    fun `not on wifi returns saved data and never fetches`() = runTest {
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        network.onWifi = false
        clock.advance(Duration.ofDays(3))

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertTrue(source.requests.isEmpty())
        assertEquals(listOf(stranger), outcome.titles)
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI), outcome.status)
    }

    @Test
    fun `not on wifi with nothing saved gives an empty list not a crash`() = runTest {
        network.onWifi = false
        val outcome = scanner.scan(TitleKind.TV, Filters.NONE)
        assertTrue(outcome.titles.isEmpty())
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI), outcome.status)
    }

    @Test
    fun `a network failure falls back to saved data`() = runTest {
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.TV, onlyNetflix)
        clock.advance(Duration.ofDays(2))
        source.fail(netflix, IOException("timeout"))

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(listOf(stranger), outcome.titles)
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED), outcome.status)
    }

    @Test
    fun `a failed scan is not recorded so the next open retries`() = runTest {
        source.fail(netflix, IOException("timeout"))
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        source.answer(netflix, listOf(stranger))

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(listOf<ScanRequest>(netflix), source.requests)
        assertEquals(ScanStatus.Fresh, outcome.status)
    }

    @Test
    fun `when one request fails the others are still kept and recorded`() = runTest {
        source.answer(netflix, listOf(stranger))
        source.fail(hbo, IOException("server error"))

        val outcome = scanner.scan(TitleKind.TV, Filters(genres = setOf("Drama", "Comedy")))

        assertEquals(listOf(stranger), outcome.titles)
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED), outcome.status)
        assertEquals(setOf<ScanRequest>(netflix), log.lastScans(TitleKind.TV).keys)
    }

    @Test
    fun `not on wifi does not record a scan`() = runTest {
        network.onWifi = false
        scanner.scan(TitleKind.TV, onlyNetflix)
        assertTrue(log.lastScans(TitleKind.TV).isEmpty())
    }

    @Test
    fun `an offline open does not stop the next wifi open within 24 hours from fetching`() = runTest {
        network.onWifi = false
        scanner.scan(TitleKind.TV, onlyNetflix)
        clock.advance(Duration.ofHours(2))
        network.onWifi = true

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(listOf<ScanRequest>(netflix), source.requests)
        assertEquals(ScanStatus.Fresh, outcome.status)
    }

    @Test
    fun `a failed request keeps its previously saved titles while the others are updated`() = runTest {
        source.answer(netflix, listOf(stranger))
        source.answer(hbo, listOf(thrones))
        val both = Filters(genres = setOf("Drama", "Comedy"))
        scanner.scan(TitleKind.TV, both)
        clock.advance(Duration.ofDays(2))
        val strangerUpdated = stranger.copy(rating = 9.0)
        source.answer(netflix, listOf(strangerUpdated))
        source.fail(hbo, IOException("server error"))

        val outcome = scanner.scan(TitleKind.TV, both)

        assertEquals(setOf(strangerUpdated, thrones), outcome.titles.toSet())
        assertEquals(2, outcome.titles.size)
        assertEquals(ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED), outcome.status)
    }

    @Test
    fun `a successful fetch is recorded with the current time per request`() = runTest {
        scanner.scan(TitleKind.TV, onlyNetflix)
        assertEquals(mapOf<ScanRequest, Instant>(netflix to start), log.lastScans(TitleKind.TV))
    }

    @Test
    fun `an empty but successful answer still counts as a scan`() = runTest {
        source.answer(netflix, emptyList())
        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)
        assertEquals(ScanStatus.Fresh, outcome.status)
        assertEquals(listOf<ScanRequest>(netflix), log.lastScans(TitleKind.TV).keys.toList())
    }

    @Test
    fun `tv and movies are scanned independently`() = runTest {
        scanner.scan(TitleKind.TV, onlyNetflix)
        source.requests.clear()
        clock.advance(Duration.ofMinutes(5))

        scanner.scan(TitleKind.MOVIE, Filters.NONE)

        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.MOVIE, null)), source.requests)
    }

    @Test
    fun `saved titles of the other section are not mixed in`() = runTest {
        val movie = title("tt1", "Coraline", kind = TitleKind.MOVIE)
        source.answer(ScanRequest.Top(TitleKind.MOVIE, null), listOf(movie))
        source.answer(netflix, listOf(stranger))
        scanner.scan(TitleKind.MOVIE, Filters.NONE)

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(listOf(stranger), outcome.titles)
    }

    @Test
    fun `a refetched title replaces the saved one and comes first`() = runTest {
        val old = title("tv1", "Stranger Things", service = Service.NETFLIX, rating = 8.0)
        val updated = old.copy(rating = 8.4)
        source.answer(netflix, listOf(old, thrones.copy(service = Service.NETFLIX)))
        scanner.scan(TitleKind.TV, onlyNetflix)
        clock.advance(Duration.ofDays(1))
        source.answer(netflix, listOf(updated))

        val outcome = scanner.scan(TitleKind.TV, onlyNetflix)

        assertEquals(2, outcome.titles.size)
        assertEquals(updated, outcome.titles.first())
        assertEquals("tv2", outcome.titles.last().id)
    }

    @Test
    fun `the same title returned by two requests appears once`() = runTest {
        val horrorComedy = title("tt9", "Beetlejuice", kind = TitleKind.MOVIE, genres = listOf("Horror", "Comedy"))
        source.answer(ScanRequest.Top(TitleKind.MOVIE, "Horror"), listOf(horrorComedy))
        source.answer(ScanRequest.Top(TitleKind.MOVIE, "Comedy"), listOf(horrorComedy))

        val outcome = scanner.scan(TitleKind.MOVIE, Filters(genres = setOf("Horror", "Comedy")))

        assertEquals(listOf(horrorComedy), outcome.titles)
    }

    @Test
    fun `cancelling the scan is not swallowed as a failure`() = runTest {
        source.fail(netflix, CancellationException("screen closed"))
        try {
            scanner.scan(TitleKind.TV, onlyNetflix)
            fail("CancellationException must propagate")
        } catch (expected: CancellationException) {
            // expected
        }
    }

    @Test
    fun `a cancelled scan saves nothing and is not marked as scanned`() = runTest {
        val hang = kotlinx.coroutines.CompletableDeferred<Unit>()
        val twoGenres = Filters(genres = setOf("Drama", "Comedy"))
        val slowSource = object : CatalogSource {
            override suspend fun fetch(request: ScanRequest): List<com.tvguide.app.domain.model.Title> {
                if (request == hbo) hang.await() // the second list never answers: the scan is cancelled while waiting
                return listOf(stranger)
            }
        }
        val slowScanner = ScanTitles(slowSource, cache, log, network, clock)

        val job = launch { slowScanner.scan(TitleKind.TV, twoGenres) }
        testScheduler.advanceUntilIdle()
        job.cancel()
        testScheduler.advanceUntilIdle()

        assertTrue("nothing saved from a half-done scan", cache.load(TitleKind.TV).isEmpty())
        assertTrue("not marked as scanned, so the next scan fetches again", log.lastScans(TitleKind.TV).isEmpty())
    }
}
