package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.MovieLanguageSource
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

private class OnePage(private val page: TopPage, private val error: Throwable? = null) : CatalogPageSource {
    val requests = mutableListOf<Pair<ScanRequest.Top, Int>>()
    override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
        requests += request to page
        error?.let { throw it }
        return this.page
    }
}

private class Languages(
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

/**
 * The English-only rule for ONE page (`EnglishOnlyPageSource`), same rules as `EnglishOnlyCatalogSource`.
 * Whether a page is the last one is decided on the RAW page, before filtering: a full page of 50 that is
 * filtered down to 20 titles must NOT end the catalog.
 */
class EnglishOnlyPageSourceTest {
    private val tvTop = ScanRequest.Top(TitleKind.TV, null)
    private val movieTop = ScanRequest.Top(TitleKind.MOVIE, "Drama")

    private fun tv(id: String, country: String?, language: String? = null) =
        title(id = id).copy(country = country, language = language)

    private fun movie(id: String, country: String?) = title(id = id, kind = TitleKind.MOVIE).copy(country = country)

    @Test
    fun `tv titles are kept by country and by language, in order`() = runTest {
        val inner = OnePage(TopPage(listOf(tv("a", "United States"), tv("b", "France"), tv("c", null), tv("d", "Australia"), tv("e", "France", "English")), false))
        val languages = Languages()
        val page = EnglishOnlyPageSource(inner, languages).fetchPage(tvTop, 3)
        assertEquals(listOf("a", "d", "e"), page.titles.map { it.id })
        assertTrue("tv never asks Wikidata", languages.batches.isEmpty())
    }

    @Test
    fun `movies are checked against Wikidata in one batch`() = runTest {
        val inner = OnePage(TopPage(listOf(movie("tt1", "France"), movie("tt2", "United States"), movie("tt3", "Japan"), movie("tt4", "United States")), false))
        val languages = Languages(mapOf("tt1" to setOf("English", "French"), "tt2" to setOf("Korean")))
        val page = EnglishOnlyPageSource(inner, languages).fetchPage(movieTop, 3)
        assertEquals(listOf("tt1", "tt4"), page.titles.map { it.id })
        assertEquals(listOf(listOf("tt1", "tt2", "tt3", "tt4")), languages.batches)
    }

    @Test
    fun `when Wikidata fails movies fall back to the country rule`() = runTest {
        val inner = OnePage(TopPage(listOf(movie("tt1", "Canada"), movie("tt2", "Japan")), false))
        val page = EnglishOnlyPageSource(inner, Languages(error = IOException("down"))).fetchPage(movieTop, 3)
        assertEquals(listOf("tt1"), page.titles.map { it.id })
    }

    @Test
    fun `a cancelled Wikidata question is passed on`() = runTest {
        val inner = OnePage(TopPage(listOf(movie("tt1", "Canada")), false))
        try {
            EnglishOnlyPageSource(inner, Languages(error = CancellationException("left"))).fetchPage(movieTop, 3)
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // ok
        }
    }

    @Test
    fun `a full page filtered down is still not the last page`() = runTest {
        val fifty = (0 until 50).map { tv("t$it", if (it < 20) "United States" else "France") }
        val page = EnglishOnlyPageSource(OnePage(TopPage(fifty, isLast = false)), Languages()).fetchPage(tvTop, 3)
        assertEquals(20, page.titles.size)
        assertFalse(page.isLast)
    }

    @Test
    fun `a last page stays the last page after filtering`() = runTest {
        val page = EnglishOnlyPageSource(OnePage(TopPage(listOf(tv("a", "France")), isLast = true)), Languages()).fetchPage(tvTop, 3)
        assertEquals(emptyList<Title>(), page.titles)
        assertTrue(page.isLast)
    }

    @Test
    fun `an empty page does not ask Wikidata`() = runTest {
        val languages = Languages()
        val page = EnglishOnlyPageSource(OnePage(TopPage(emptyList(), true)), languages).fetchPage(movieTop, 3)
        assertTrue(page.titles.isEmpty())
        assertTrue(languages.batches.isEmpty())
    }

    @Test
    fun `the request and page number are passed to the inner source`() = runTest {
        val inner = OnePage(TopPage(emptyList(), true))
        EnglishOnlyPageSource(inner, Languages()).fetchPage(movieTop, 7)
        assertEquals(listOf(movieTop to 7), inner.requests)
    }

    @Test
    fun `an inner failure is passed on`() = runTest {
        val inner = OnePage(TopPage(emptyList(), true), error = IOException("offline"))
        try {
            EnglishOnlyPageSource(inner, Languages()).fetchPage(tvTop, 3)
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("offline", expected.message)
        }
    }
}
