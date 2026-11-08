package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The refresh icon of the Because rows and the For you row. [RowRefresh.next] gives the NEXT set of at most
 * `pageSize` titles from the whole ranked pool: it continues in ranked order right after the last shown title and
 * wraps around to the start of the pool at the end. It returns null when the pool fits in one set (no other set).
 */
class RowRefreshTest {
    private fun pool(count: Int): List<Title> = (1..count).map { title("t$it") }

    private fun List<Title>.ids() = map { it.id }

    private fun ids(range: IntRange) = range.map { "t$it" }

    @Test
    fun `the next set holds the next titles in ranked order, after the shown ones`() {
        val result = RowRefresh.next(pool(30), shown = pool(30).take(12), pageSize = 12)
        assertEquals(ids(13..24), result!!.ids())
    }

    @Test
    fun `when fewer unseen titles remain the list wraps around to the best ones`() {
        val shown = pool(30).subList(12, 24) // t13..t24
        val result = RowRefresh.next(pool(30), shown, pageSize = 12)
        assertEquals(ids(25..30) + ids(1..6), result!!.ids())
    }

    @Test
    fun `a pool of 13 swaps in the one title that was hidden`() {
        val result = RowRefresh.next(pool(13), shown = pool(13).take(12), pageSize = 12)
        assertEquals(setOf("t13") + ids(1..11), result!!.ids().toSet())
        assertEquals(12, result.size)
    }

    @Test
    fun `no other set exists when the whole pool already fits`() {
        assertNull(RowRefresh.next(pool(12), shown = pool(12), pageSize = 12))
        assertNull(RowRefresh.next(pool(5), shown = pool(5), pageSize = 12))
        assertNull(RowRefresh.next(emptyList(), shown = emptyList(), pageSize = 12))
    }

    @Test
    fun `repeated refreshes never run out and never repeat a title in one set`() {
        var shown = pool(30).take(12)
        repeat(6) {
            val next = RowRefresh.next(pool(30), shown, pageSize = 12)
            assertNotNull(next)
            assertEquals(12, next!!.size)
            assertEquals(12, next.ids().toSet().size)
            assertNotEquals("a different set each time", shown.ids().toSet(), next.ids().toSet())
            shown = next
        }
    }

    @Test
    fun `shown titles that are no longer in the pool do not crash and start from the best ones`() {
        val gone = (101..112).map { title("t$it") }
        val result = RowRefresh.next(pool(30), shown = gone, pageSize = 12)
        assertEquals(ids(1..12), result!!.ids())
    }

    @Test
    fun `nothing shown yet starts from the best ones`() {
        val result = RowRefresh.next(pool(30), shown = emptyList(), pageSize = 12)
        assertEquals(ids(1..12), result!!.ids())
    }

    @Test
    fun `a title listed twice in the pool is used once`() {
        val result = RowRefresh.next(pool(14) + title("t1"), shown = pool(14).take(12), pageSize = 12)
        assertEquals(12, result!!.ids().toSet().size)
    }
}

/** The feedback after a refresh: "Updated - N new suggestions" on the subtitle, or a snackbar when nothing changed. */
class RefreshOutcomeTest {
    @Test
    fun `the subtitle names how many titles are new`() {
        assertEquals("Updated - 12 new suggestions", RefreshOutcome.Updated(12).subtitle)
        assertEquals("Updated - 4 new suggestions", RefreshOutcome.Updated(4).subtitle)
    }

    @Test
    fun `one new title is singular`() {
        assertEquals("Updated - 1 new suggestion", RefreshOutcome.Updated(1).subtitle)
    }

    @Test
    fun `the snackbar text when nothing differs`() {
        assertEquals("No other suggestions right now", RefreshOutcome.NoOtherSuggestions.MESSAGE)
    }
}
