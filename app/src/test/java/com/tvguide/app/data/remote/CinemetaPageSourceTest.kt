package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaCatalogApi
import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

private fun metas(first: Int, count: Int) =
    """{"metas":[${(first until first + count).joinToString(",") { """{"imdb_id":"tt$it","name":"Show $it"}""" }}]}"""

private class RecordingApi(
    private val pages: Map<Int, String>,
    private val error: Throwable? = null,
) : CinemetaCatalogApi {
    val calls = mutableListOf<Triple<TitleKind, String?, Int>>()
    val skips get() = calls.map { it.third }
    override suspend fun top(kind: TitleKind, genre: String?, skip: Int): String {
        calls += Triple(kind, genre, skip)
        error?.let { throw it }
        return pages[skip] ?: """{"metas":[]}"""
    }
}

/** Lazy loading asks Cinemeta for ONE numbered page (50 titles each); page 0 is skip=0, page 3 is skip=150. */
class CinemetaPageSourceTest {
    private val top = ScanRequest.Top(TitleKind.TV, null)
    private val firstLazyPage = CinemetaTopSource.MAX_PAGES // the scan already fetched the pages before it
    private val skipOfFirstLazyPage = firstLazyPage * CinemetaTopSource.PAGE_SIZE

    @Test
    fun `a page is requested with skip equal to page times page size and only that page is fetched`() = runTest {
        val api = RecordingApi(mapOf(skipOfFirstLazyPage to metas(150, 50)))
        val page = CinemetaTopSource(api).fetchPage(top, page = firstLazyPage)
        assertEquals(listOf(skipOfFirstLazyPage), api.skips)
        assertEquals((150 until 200).map { "tt$it" }, page.titles.map { it.id })
    }

    @Test
    fun `page 0 is skip 0`() = runTest {
        val api = RecordingApi(mapOf(0 to metas(0, 50)))
        CinemetaTopSource(api).fetchPage(top, page = 0)
        assertEquals(listOf(0), api.skips)
    }

    @Test
    fun `the section and genre of the request are passed to Cinemeta`() = runTest {
        val api = RecordingApi(emptyMap())
        CinemetaTopSource(api).fetchPage(ScanRequest.Top(TitleKind.MOVIE, "Horror"), page = 4)
        assertEquals(listOf(Triple(TitleKind.MOVIE, "Horror", 4 * CinemetaTopSource.PAGE_SIZE)), api.calls)
    }

    @Test
    fun `movie pages are parsed as movies`() = runTest {
        val api = RecordingApi(mapOf(0 to metas(0, 2)))
        val page = CinemetaTopSource(api).fetchPage(ScanRequest.Top(TitleKind.MOVIE, null), page = 0)
        assertEquals(listOf(TitleKind.MOVIE, TitleKind.MOVIE), page.titles.map { it.kind })
    }

    @Test
    fun `a full page is not the last page`() = runTest {
        val page = CinemetaTopSource(RecordingApi(mapOf(skipOfFirstLazyPage to metas(150, 50)))).fetchPage(top, firstLazyPage)
        assertFalse(page.isLast)
    }

    @Test
    fun `a short page is NOT the last page because Cinemeta sends 45 to 49 entries mid-catalog`() = runTest {
        for (count in listOf(49, 46, 1)) {
            val api = RecordingApi(mapOf(skipOfFirstLazyPage to metas(150, count)))
            val page = CinemetaTopSource(api).fetchPage(top, firstLazyPage)
            assertFalse("a page of $count entries must not end paging", page.isLast)
            assertEquals(count, page.titles.size)
        }
    }

    @Test
    fun `an empty page is the last page`() = runTest {
        val page = CinemetaTopSource(RecordingApi(emptyMap())).fetchPage(top, firstLazyPage)
        assertTrue(page.isLast)
        assertEquals(emptyList<String>(), page.titles.map { it.id })
    }

    @Test
    fun `a raw page of only unparseable entries is still not the last page`() = runTest {
        val entries = (0 until 5).joinToString(",") { """{"imdb_id":"tt$it"}""" } // no names: none parse
        val api = RecordingApi(mapOf(skipOfFirstLazyPage to """{"metas":[$entries]}"""))
        val page = CinemetaTopSource(api).fetchPage(top, firstLazyPage)
        assertEquals(0, page.titles.size)
        assertFalse(page.isLast)
    }

    @Test
    fun `a network error is passed on`() = runTest {
        val api = RecordingApi(emptyMap(), error = IOException("offline"))
        try {
            CinemetaTopSource(api).fetchPage(top, firstLazyPage)
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("offline", expected.message)
        }
    }

    @Test
    fun `the scan fetch still covers pages 0 until MAX_PAGES and nothing beyond`() = runTest {
        val api = RecordingApi((0..5).associate { it * 50 to metas(it * 50, 50) })
        val titles = CinemetaTopSource(api).fetch(top)
        assertEquals((0 until CinemetaTopSource.MAX_PAGES).map { it * 50 }, api.skips)
        assertEquals(CinemetaTopSource.MAX_PAGES * 50, titles.size)
    }

    @Test
    fun `the scan fetch does not stop at a short page`() = runTest {
        val api = RecordingApi(mapOf(0 to metas(0, 49), 50 to metas(50, 46), 100 to metas(100, 48)))
        val titles = CinemetaTopSource(api).fetch(top)
        assertEquals(listOf(0, 50, 100), api.skips)
        assertEquals(49 + 46 + 48, titles.size)
    }

    @Test
    fun `the scan fetch stops at an empty page`() = runTest {
        val api = RecordingApi(mapOf(0 to metas(0, 49)))
        val titles = CinemetaTopSource(api).fetch(top)
        assertEquals(listOf(0, 50), api.skips)
        assertEquals(49, titles.size)
    }
}
