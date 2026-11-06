package com.tvguide.app.domain.scan

import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Page source double: answers by (genre, page). Pages not scripted are empty and last. Records every call. */
private class FakePageSource : CatalogPageSource {
    private val answers = mutableMapOf<Pair<String?, Int>, Result<TopPage>>()
    val calls = mutableListOf<Pair<String?, Int>>()

    /** Runs while a fetch is "on the network" (before it answers): lets a test change the cache meanwhile. */
    var duringFetch: suspend () -> Unit = {}

    fun page(number: Int, titles: List<Title>, isLast: Boolean = false, genre: String? = null) {
        answers[genre to number] = Result.success(TopPage(titles, isLast))
    }

    fun fail(number: Int, genre: String? = null) {
        answers[genre to number] = Result.failure(IOException("page $number failed"))
    }

    override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
        calls += request.genre to page
        duringFetch()
        return (answers[request.genre to page] ?: Result.success(TopPage(emptyList(), isLast = true))).getOrThrow()
    }
}

/** Gives the listed ids a service, like the TVmaze lookup would. */
private class ServiceByIdEnricher(private val services: Map<String, Service>) : ServiceEnricher {
    val asked = mutableListOf<List<String>>()
    override suspend fun withServices(titles: List<Title>): List<Title> {
        asked += titles.map { it.id }
        return titles.map { t -> services[t.id]?.let { t.copy(service = it) } ?: t }
    }
}

/** Enricher whose lookup always fails with [error]. */
private class FailingEnricher(private val error: Throwable) : ServiceEnricher {
    override suspend fun withServices(titles: List<Title>): List<Title> = throw error
}

/** The scan already fetched pages 0 until MAX_PAGES, so lazy loading starts right after them. */
private val FIRST = CinemetaTopSource.MAX_PAGES

private fun shows(range: IntRange, genres: List<String> = emptyList()) =
    range.map { title("tt$it", genres = genres) }

private fun List<Title>.ids() = map { it.id }

/**
 * `TopPager` fetches the pages AFTER the ones the scan already loaded, applies the same rules as the Top row
 * (filters, premiered and not ended; English-only happens inside the page source) and reports what is new.
 * One page is always handled as a whole: either all of it is added or (on failure) none of it.
 * A single `loadMore` may fetch several pages in a row (up to the cap) when pages add nothing visible.
 */
class TopPagerTest {
    private val source = FakePageSource()
    private val cache = InMemoryTitleCache()
    private val network = FakeNetwork(onWifi = true)
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))

    private fun pager(enricher: ServiceEnricher? = null) = TopPager(source, enricher, cache, network, clock)

    private suspend fun load(
        filters: Filters = Filters.NONE,
        kind: TitleKind = TitleKind.TV,
        fromPage: Int = FIRST,
        knownIds: Set<String> = emptySet(),
        enricher: ServiceEnricher? = null,
    ) = pager(enricher).loadMore(kind, filters, fromPage, knownIds)

    // ---- where it starts and what it returns ----

    @Test
    fun `starts at the page it is given and does not refetch earlier pages`() = runTest {
        source.page(FIRST, shows(0..29))
        load()
        assertEquals(listOf(null to FIRST), source.calls)
    }

    @Test
    fun `returns the new titles in catalog order and points at the next page`() = runTest {
        source.page(FIRST, shows(0..29))
        val result = load()
        assertEquals((0..29).map { "tt$it" }, result.newTitles.ids())
        assertEquals(FIRST + 1, result.nextPage)
        assertEquals(PagerStatus.HAS_MORE, result.status)
    }

    @Test
    fun `titles already known are left out`() = runTest {
        source.page(FIRST, shows(0..29))
        val result = load(knownIds = setOf("tt0", "tt1", "tt2"))
        assertEquals((3..29).map { "tt$it" }, result.newTitles.ids())
    }

    @Test
    fun `a title repeated on two fetched pages appears once`() = runTest {
        source.page(FIRST, shows(0..9))
        source.page(FIRST + 1, shows(5..24)) // 5..9 repeat
        val result = load()
        assertEquals((0..24).map { "tt$it" }, result.newTitles.ids())
    }

    // ---- how many pages one call fetches ----

    @Test
    fun `keeps fetching when a page adds nothing visible after the filters`() = runTest {
        // The Comedy request returns Drama-only titles on the first two pages (the catalog can do that).
        source.page(FIRST, shows(0..49, listOf("Drama")), genre = "Comedy")
        source.page(FIRST + 1, shows(50..99, listOf("Drama")), genre = "Comedy")
        source.page(FIRST + 2, shows(100..129, listOf("Comedy")), genre = "Comedy")
        val result = load(Filters(genres = setOf("Comedy")))
        assertEquals(listOf(FIRST, FIRST + 1, FIRST + 2), source.calls.map { it.second })
        assertEquals((100..129).map { "tt$it" }, result.newTitles.ids())
        assertEquals(FIRST + 3, result.nextPage)
    }

    @Test
    fun `with one less than the target it fetches another page`() = runTest {
        val almost = TopPager.TARGET_NEW_TITLES - 1
        source.page(FIRST, shows(0 until almost))
        source.page(FIRST + 1, shows(1000..1009))
        val result = load()
        assertEquals(listOf(FIRST, FIRST + 1), source.calls.map { it.second })
        assertEquals(almost + 10, result.newTitles.size)
    }

    @Test
    fun `with exactly the target it stops`() = runTest {
        source.page(FIRST, shows(0 until TopPager.TARGET_NEW_TITLES))
        source.page(FIRST + 1, shows(1000..1009))
        val result = load()
        assertEquals(listOf(FIRST), source.calls.map { it.second })
        assertEquals(TopPager.TARGET_NEW_TITLES, result.newTitles.size)
        assertEquals(PagerStatus.HAS_MORE, result.status)
    }

    // ---- end of catalog and the cap ----

    @Test
    fun `a last page ends the catalog and keeps its titles`() = runTest {
        source.page(FIRST, shows(0..9), isLast = true)
        val result = load()
        assertEquals(10, result.newTitles.size)
        assertEquals(PagerStatus.END_OF_CATALOG, result.status)
        assertEquals(listOf(FIRST), source.calls.map { it.second })
    }

    @Test
    fun `an empty last page with no new titles is the end of the catalog`() = runTest {
        val result = load()
        assertEquals(emptyList<Title>(), result.newTitles)
        assertEquals(PagerStatus.END_OF_CATALOG, result.status)
    }

    @Test
    fun `stops at the page cap even when nothing matched`() = runTest {
        for (page in FIRST until TopPager.MAX_PAGES) {
            source.page(page, shows(page * 100..page * 100 + 49, listOf("Drama")), genre = "Comedy")
        }
        val result = load(Filters(genres = setOf("Comedy")))
        assertEquals((FIRST until TopPager.MAX_PAGES).toList(), source.calls.map { it.second })
        assertEquals(PagerStatus.CAP_REACHED, result.status)
        assertEquals(TopPager.MAX_PAGES, result.nextPage)
    }

    @Test
    fun `the last allowed page keeps its titles and then reports the cap`() = runTest {
        source.page(TopPager.MAX_PAGES - 1, shows(0..29))
        val result = load(fromPage = TopPager.MAX_PAGES - 1)
        assertEquals(30, result.newTitles.size)
        assertEquals(TopPager.MAX_PAGES, result.nextPage)
        assertEquals(PagerStatus.CAP_REACHED, result.status)
    }

    @Test
    fun `at the cap nothing is fetched`() = runTest {
        val result = load(fromPage = TopPager.MAX_PAGES)
        assertTrue(source.calls.isEmpty())
        assertEquals(PagerStatus.CAP_REACHED, result.status)
    }

    // ---- the same rules as the Top row ----

    @Test
    fun `shows that ended or have not premiered are left out like in the Top row`() = runTest {
        val ended = title("ended", isEnded = true)
        val future = title("future", premiered = "2027-01-01")
        val undated = title("undated", premiered = null)
        val ok = title("ok")
        source.page(FIRST, listOf(ended, future, undated, ok), isLast = true)
        assertEquals(listOf("ok"), load().newTitles.ids())
    }

    @Test
    fun `movies are not checked for premiere or end`() = runTest {
        source.page(FIRST, listOf(title("m1", kind = TitleKind.MOVIE, premiered = null)), isLast = true)
        assertEquals(listOf("m1"), load(kind = TitleKind.MOVIE).newTitles.ids())
    }

    @Test
    fun `a movie section ignores a stored service filter`() = runTest {
        source.page(FIRST, listOf(title("m1", kind = TitleKind.MOVIE)), isLast = true)
        val result = load(Filters(services = setOf(Service.NETFLIX)), TitleKind.MOVIE)
        assertEquals(listOf("m1"), result.newTitles.ids())
    }

    @Test
    fun `a TV service filter looks up services and keeps only that service`() = runTest {
        source.page(FIRST, shows(0..2), isLast = true)
        val enricher = ServiceByIdEnricher(mapOf("tt0" to Service.NETFLIX, "tt1" to Service.HBO))
        val result = load(Filters(services = setOf(Service.NETFLIX)), enricher = enricher)
        assertEquals(listOf("tt0"), result.newTitles.ids())
        assertEquals(Service.NETFLIX, result.newTitles.single().service)
    }

    @Test
    fun `no service lookups happen without a service filter`() = runTest {
        source.page(FIRST, shows(0..2, listOf("Drama")), isLast = true, genre = "Drama")
        val enricher = ServiceByIdEnricher(emptyMap())
        val result = load(Filters(genres = setOf("Drama")), enricher = enricher)
        assertTrue(enricher.asked.isEmpty())
        assertEquals(listOf("tt0", "tt1", "tt2"), result.newTitles.ids())
    }

    @Test
    fun `a failing service lookup is a failed page that can be retried`() = runTest {
        source.page(FIRST, shows(0..4))
        val result = load(Filters(services = setOf(Service.NETFLIX)), enricher = FailingEnricher(IOException("tvmaze down")))
        assertEquals(PagerStatus.FAILED, result.status)
        assertEquals(FIRST, result.nextPage)
        assertTrue(result.newTitles.isEmpty())
    }

    @Test
    fun `a cancelled service lookup is passed on and not reported as a failure`() = runTest {
        source.page(FIRST, shows(0..4))
        try {
            load(Filters(services = setOf(Service.NETFLIX)), enricher = FailingEnricher(CancellationException("screen left")))
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // ok
        }
    }

    // ---- several genres ----

    @Test
    fun `several genres are fetched for the same page number`() = runTest {
        source.page(FIRST, shows(0..11, listOf("Drama", "Comedy")), genre = "Drama")
        source.page(FIRST, shows(100..111, listOf("Drama", "Comedy")), genre = "Comedy") // 24 titles: enough for one page
        load(Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(setOf("Comedy" to FIRST, "Drama" to FIRST), source.calls.toSet())
    }

    @Test
    fun `a page of several genres is interleaved by rank so one genre does not come first`() = runTest {
        // Genres are requested in sorted order: Comedy, then Drama.
        source.page(FIRST, shows(10..12, listOf("Comedy")), genre = "Comedy")
        source.page(FIRST, shows(20..22, listOf("Drama")), genre = "Drama")
        val result = load(Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(listOf("tt10", "tt20", "tt11", "tt21", "tt12", "tt22"), result.newTitles.ids())
    }

    @Test
    fun `interleaving copes with genre lists of different length`() = runTest {
        source.page(FIRST, shows(10..10, listOf("Comedy")), genre = "Comedy")
        source.page(FIRST, shows(20..22, listOf("Drama")), genre = "Drama")
        val result = load(Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(listOf("tt10", "tt20", "tt21", "tt22"), result.newTitles.ids())
    }

    @Test
    fun `a title in two genre lists appears once at its best rank`() = runTest {
        val both = title("both", genres = listOf("Comedy", "Drama"))
        source.page(FIRST, listOf(title("c1", genres = listOf("Comedy")), both), genre = "Comedy")
        source.page(FIRST, listOf(both, title("d2", genres = listOf("Drama"))), genre = "Drama")
        val result = load(Filters(genres = setOf("Drama", "Comedy")))
        // Round robin: c1, both (Drama rank 1), both again (dropped), d2.
        assertEquals(listOf("c1", "both", "d2"), result.newTitles.ids())
    }

    @Test
    fun `when one genre has ended but another has more the catalog is not at its end`() = runTest {
        source.page(FIRST, shows(0..24, listOf("Comedy")), isLast = true, genre = "Comedy")
        source.page(FIRST, shows(100..124, listOf("Drama")), isLast = false, genre = "Drama")
        val result = load(Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(PagerStatus.HAS_MORE, result.status)
        assertEquals(FIRST + 1, result.nextPage)
    }

    @Test
    fun `when every genre has ended the catalog ends`() = runTest {
        source.page(FIRST, shows(0..4, listOf("Comedy")), isLast = true, genre = "Comedy")
        source.page(FIRST, shows(100..104, listOf("Drama")), isLast = true, genre = "Drama")
        assertEquals(PagerStatus.END_OF_CATALOG, load(Filters(genres = setOf("Drama", "Comedy"))).status)
    }

    @Test
    fun `when one genre fails the whole page failed and none of its titles are kept`() = runTest {
        source.page(FIRST, shows(0..24, listOf("Comedy")), genre = "Comedy")
        source.fail(FIRST, genre = "Drama")
        val result = load(Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(PagerStatus.FAILED, result.status)
        assertEquals(FIRST, result.nextPage) // a retry fetches the page again, so nothing is shown twice
        assertTrue(result.newTitles.isEmpty())
    }

    // ---- Wi-Fi and failures ----

    @Test
    fun `off Wi-Fi nothing is fetched and the page stays the same`() = runTest {
        network.onWifi = false
        val result = load()
        assertTrue(source.calls.isEmpty())
        assertEquals(PagerStatus.NOT_ON_WIFI, result.status)
        assertEquals(FIRST, result.nextPage)
        assertTrue(result.newTitles.isEmpty())
    }

    @Test
    fun `a failed page keeps what earlier pages found and points at the failed page for a retry`() = runTest {
        source.page(FIRST, shows(0..4))
        source.fail(FIRST + 1)
        val result = load()
        assertEquals((0..4).map { "tt$it" }, result.newTitles.ids())
        assertEquals(PagerStatus.FAILED, result.status)
        assertEquals(FIRST + 1, result.nextPage)
    }

    @Test
    fun `a failure on the first page returns no titles and the same page`() = runTest {
        source.fail(FIRST)
        val result = load()
        assertEquals(PagerStatus.FAILED, result.status)
        assertEquals(FIRST, result.nextPage)
        assertTrue(result.newTitles.isEmpty())
    }

    // ---- the saved title cache ----

    @Test
    fun `new titles are saved in the title cache next to the old ones`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(title("old")))
        source.page(FIRST, shows(0..2), isLast = true)
        load()
        assertEquals(listOf("old", "tt0", "tt1", "tt2"), cache.load(TitleKind.TV).ids())
    }

    @Test
    fun `the cache is read when writing so a scan that finished during the fetch is not overwritten`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(title("before")))
        source.page(FIRST, shows(0..2), isLast = true)
        // While the page is "downloading" a scan saves its own result.
        source.duringFetch = { cache.replaceAll(TitleKind.TV, listOf(title("before"), title("scan-new"))) }
        load()
        assertEquals(listOf("before", "scan-new", "tt0", "tt1", "tt2"), cache.load(TitleKind.TV).ids())
    }

    @Test
    fun `a failed load saves nothing`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(title("old")))
        source.fail(FIRST)
        load()
        assertEquals(listOf("old"), cache.load(TitleKind.TV).ids())
    }
}
