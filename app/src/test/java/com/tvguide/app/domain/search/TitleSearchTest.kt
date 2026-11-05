package com.tvguide.app.domain.search

import app.cash.turbine.test
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.title
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The search flow: saved data first, then a debounced online search (Wi-Fi, or mobile data after consent)
 * with a 10 second timeout. Time is virtual, so the 400 ms and 10 s rules are tested exactly.
 *
 * Emission contract: [SearchState.Loading] is emitted immediately (t=0) and stays until the online result arrives.
 * The online call itself starts after the 400 ms debounce. The UI draws the loading line only after the debounce.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TitleSearchTest {
    private val network = FakeNetwork(onWifi = true)

    /** An English series that the online sources return; genre Drama. */
    private fun onlineShow(id: String) = title(id = id, name = "Online $id").copy(language = "English")

    private fun TestScope.titleSearch(
        online: List<Title> = emptyList(),
        onlineCall: suspend () -> Unit = {},
        onlineError: Throwable? = null,
        callTimes: MutableList<Long>? = null,
        queries: MutableList<String>? = null,
    ): TitleSearch {
        // An error must make BOTH sources fail, otherwise the other source would still deliver results.
        val record: suspend (String) -> Unit = { query ->
            callTimes?.add(testScheduler.currentTime)
            queries?.add(query)
            onlineCall()
        }
        val cinemeta = RecordingSource(FakeCandidateSource(online, onlineError), record)
        val tvMaze = RecordingSource(FakeCandidateSource(emptyList(), onlineError), record)
        return TitleSearch(
            OnlineSearch(cinemeta, tvMaze, FakeDetailsSource(online.associate { it.id to it }), FakeLanguageSource()),
            network,
        )
    }

    /** Runs [before] (time stamps, hanging) on every call, then delegates. */
    private class RecordingSource(
        private val inner: SearchCandidateSource,
        private val before: suspend (String) -> Unit,
    ) : SearchCandidateSource {
        override suspend fun search(kind: TitleKind, query: String): List<Title> {
            before(query)
            return inner.search(kind, query)
        }
    }

    private fun request(
        query: String = "dark",
        kind: TitleKind = TitleKind.TV,
        filters: Filters = Filters.NONE,
        loaded: List<Title> = emptyList(),
        allowMobileData: Boolean = false,
    ) = SearchRequest(query, kind, filters, loaded, allowMobileData)

    // ---- query rules ----

    @Test
    fun `a query under two characters shows nothing and never goes online`() = runTest {
        val calls = mutableListOf<Long>()
        titleSearch(callTimes = calls).search(request(query = " a ")).test {
            assertEquals(SearchState.Idle, awaitItem())
            awaitComplete()
        }
        assertTrue(calls.isEmpty())
    }

    // ---- saved data first ----

    @Test
    fun `saved matches of the selected section are shown first, matched by name ignoring case`() = runTest {
        val loaded = listOf(
            title(id = "a", name = "The Dark Tower"),
            title(id = "b", name = "Bright"),
            title(id = "c", name = "Dark Knight", kind = TitleKind.MOVIE), // other section: never shown
        )
        titleSearch().search(request(query = "DARK", loaded = loaded)).test {
            assertEquals(SearchState.Results(listOf(loaded[0])), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saved matches obey the genre filter and the TV service filter`() = runTest {
        val loaded = listOf(
            title(id = "a", name = "Dark One", genres = listOf("Drama"), service = Service.NETFLIX),
            title(id = "b", name = "Dark Two", genres = listOf("Comedy"), service = Service.NETFLIX),
            title(id = "c", name = "Dark Three", genres = listOf("Drama"), service = Service.HULU),
            title(id = "d", name = "Dark Four", genres = emptyList(), service = Service.NETFLIX), // unknown genre
        )
        val filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Drama"))
        titleSearch().search(request(filters = filters, loaded = loaded)).test {
            assertEquals(SearchState.Results(listOf(loaded[0])), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---- online on Wi-Fi ----

    @Test
    fun `online search starts only after the 400 ms debounce`() = runTest {
        val calls = mutableListOf<Long>()
        val loaded = listOf(title(id = "a", name = "Dark One"))
        titleSearch(online = listOf(onlineShow("o1")), callTimes = calls).search(request(loaded = loaded)).test {
            assertEquals(SearchState.Results(loaded), awaitItem())
            assertEquals(SearchState.Loading(loaded), awaitItem())
            assertTrue("no online call yet", calls.isEmpty())
            advanceTimeBy(399)
            assertTrue("still inside the debounce", calls.isEmpty())
            advanceTimeBy(1)
            runCurrent()
            assertEquals("both sources start at exactly 400 ms", listOf(400L, 400L), calls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `final results are saved matches first then new online titles without duplicates`() = runTest {
        val saved = title(id = "o1", name = "Dark One")
        val online = listOf(onlineShow("o1"), onlineShow("o2"))
        titleSearch(online = online).search(request(loaded = listOf(saved))).test {
            assertEquals(SearchState.Results(listOf(saved)), awaitItem())
            assertEquals(SearchState.Loading(listOf(saved)), awaitItem())
            val results = awaitItem() as SearchState.Results
            assertEquals(listOf("o1", "o2"), results.titles.map { it.id })
            assertEquals("the saved copy of o1 is kept", saved, results.titles[0])
            awaitComplete()
        }
    }

    @Test
    fun `with nothing saved the screen waits in loading and then shows the online results`() = runTest {
        titleSearch(online = listOf(onlineShow("o1"))).search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(listOf("o1"), (awaitItem() as SearchState.Results).titles.map { it.id })
            awaitComplete()
        }
    }

    @Test
    fun `nothing found anywhere gives no results without a filter hint`() = runTest {
        titleSearch().search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(SearchState.NoResults(hiddenByFilters = false), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `no results caused only by the filters says so`() = runTest {
        val online = listOf(onlineShow("o1").copy(genres = listOf("Comedy")))
        titleSearch(online = online).search(request(filters = Filters(genres = setOf("Drama")))).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(SearchState.NoResults(hiddenByFilters = true), awaitItem())
            awaitComplete()
        }
    }

    // ---- failure, timeout, cancellation ----

    @Test
    fun `an online error keeps the saved matches and offers retry`() = runTest {
        val loaded = listOf(title(id = "a", name = "Dark One"))
        titleSearch(onlineError = IOException("down")).search(request(loaded = loaded)).test {
            assertEquals(SearchState.Results(loaded), awaitItem())
            assertEquals(SearchState.Loading(loaded), awaitItem())
            assertEquals(SearchState.Failed(loaded), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `an online search that takes longer than 10 seconds fails exactly then`() = runTest {
        titleSearch(onlineCall = { awaitCancellation() }).search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(SearchState.Failed(emptyList()), awaitItem())
            assertEquals("400 ms debounce + 10 s timeout", 10_400L, testScheduler.currentTime)
            awaitComplete()
        }
    }

    @Test
    fun `a search stopped during the debounce never goes online`() = runTest {
        val calls = mutableListOf<Long>()
        titleSearch(callTimes = calls).search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            advanceTimeBy(300)
            cancelAndIgnoreRemainingEvents()
        }
        advanceTimeBy(1_000)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `a search stopped while online really cancels the online call`() = runTest {
        var cancelled = false
        val search = titleSearch(onlineCall = { try { awaitCancellation() } finally { cancelled = true } })
        search.search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            advanceTimeBy(1_000) // past the debounce, the online call is hanging
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(cancelled)
    }

    // ---- not on Wi-Fi ----

    @Test
    fun `off Wi-Fi with saved matches shows them with the mobile data action and does not go online`() = runTest {
        network.onWifi = false
        val calls = mutableListOf<Long>()
        val loaded = listOf(title(id = "a", name = "Dark One"))
        titleSearch(online = listOf(onlineShow("o1")), callTimes = calls).search(request(loaded = loaded)).test {
            assertEquals(SearchState.Results(loaded, offersMobileData = true), awaitItem())
            awaitComplete()
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `off Wi-Fi with saved matches and consent searches online and no longer offers the action`() = runTest {
        network.onWifi = false
        val loaded = listOf(title(id = "a", name = "Dark One"))
        titleSearch(online = listOf(onlineShow("o1"))).search(request(loaded = loaded, allowMobileData = true)).test {
            assertEquals(SearchState.Results(loaded), awaitItem())
            assertEquals(SearchState.Loading(loaded), awaitItem())
            assertEquals(listOf("a", "o1"), (awaitItem() as SearchState.Results).titles.map { it.id })
            awaitComplete()
        }
    }

    @Test
    fun `on Wi-Fi the mobile data action is never offered`() = runTest {
        val loaded = listOf(title(id = "a", name = "Dark One"))
        titleSearch(online = listOf(onlineShow("o1"))).search(request(loaded = loaded)).test {
            assertFalse((awaitItem() as SearchState.Results).offersMobileData)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `off Wi-Fi with no saved match asks before using mobile data`() = runTest {
        network.onWifi = false
        val calls = mutableListOf<Long>()
        titleSearch(online = listOf(onlineShow("o1")), callTimes = calls).search(request()).test {
            assertEquals(SearchState.NeedsMobileDataConsent, awaitItem())
            awaitComplete()
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `off Wi-Fi with consent for this search searches online`() = runTest {
        network.onWifi = false
        titleSearch(online = listOf(onlineShow("o1"))).search(request(allowMobileData = true)).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(listOf("o1"), (awaitItem() as SearchState.Results).titles.map { it.id })
            awaitComplete()
        }
    }

    @Test
    fun `consent is only a flag of the request so the next search asks again`() = runTest {
        network.onWifi = false
        val search = titleSearch(online = listOf(onlineShow("o1")))
        search.search(request(allowMobileData = true)).test {
            awaitItem(); awaitItem(); awaitComplete()
        }
        search.search(request(query = "other")).test {
            assertEquals(SearchState.NeedsMobileDataConsent, awaitItem())
            awaitComplete()
        }
    }
    @Test
    fun `an online answer just under 10 seconds still counts`() = runTest {
        // The source needs 9_999 ms on top of the 400 ms debounce.
        titleSearch(online = listOf(onlineShow("o1")), onlineCall = { delay(9_999) }).search(request()).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(listOf("o1"), (awaitItem() as SearchState.Results).titles.map { it.id })
            awaitComplete()
        }
    }

    @Test
    fun `a query of exactly two characters goes online`() = runTest {
        val calls = mutableListOf<Long>()
        titleSearch(online = listOf(onlineShow("o1")), callTimes = calls).search(request(query = "ab")).test {
            assertEquals(SearchState.Loading(emptyList()), awaitItem())
            assertEquals(listOf("o1"), (awaitItem() as SearchState.Results).titles.map { it.id })
            awaitComplete()
        }
        assertFalse(calls.isEmpty())
    }

    @Test
    fun `the query sent to the sources is trimmed`() = runTest {
        val queries = mutableListOf<String>()
        titleSearch(online = listOf(onlineShow("o1")), queries = queries).search(request(query = "  dark  ")).test {
            awaitItem() // Loading
            awaitItem() // Results
            awaitComplete()
        }
        assertEquals("both sources got the trimmed text", listOf("dark", "dark"), queries)
    }
}
