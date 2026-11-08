package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import com.tvguide.app.util.RandomSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Top randomisation (owner rule): the first 10 titles are chosen at random from the best 30, weighted toward higher
 * ranks; the rest keep their ranked order. The random source is injected ([RandomSource.nextDouble] gives [0, 1)),
 * so these tests script it: 0.0 always prefers the best ranks, a value just below 1.0 the worst ones in the pool.
 */
class TopRankingTest {
    private fun ranked(count: Int): List<Title> = (1..count).map { title("t$it") }

    private fun List<Title>.ids() = map { it.id }

    private fun idsOfRanks(range: IntRange) = range.map { "t$it" }

    private val alwaysFirst = RandomSource { 0.0 }
    private val alwaysLast = RandomSource { 0.999999 }

    @Test
    fun `the lowest random values pick the 10 best ranks`() {
        val result = TopRanking.arrange(ranked(50), alwaysFirst)
        assertEquals(idsOfRanks(1..10).toSet(), result.take(10).ids().toSet())
    }

    @Test
    fun `the highest random values still stay inside the best 30`() {
        val result = TopRanking.arrange(ranked(50), alwaysLast)
        assertEquals(idsOfRanks(21..30).toSet(), result.take(10).ids().toSet())
    }

    @Test
    fun `the titles after the picked 10 keep their ranked order and nothing is lost or repeated`() {
        val result = TopRanking.arrange(ranked(50), alwaysLast)

        val expectedTail = ranked(50).ids().filter { it !in result.take(10).ids() }
        assertEquals(expectedTail, result.drop(10).ids())
        assertEquals(50, result.size)
        assertEquals(50, result.ids().toSet().size)
    }

    @Test
    fun `higher ranks are picked more often than lower ranks`() {
        val random = Random(42)
        val source = RandomSource { random.nextDouble() }
        val timesPicked = IntArray(41)
        repeat(1000) {
            TopRanking.arrange(ranked(40), source).take(10).forEach { timesPicked[it.id.removePrefix("t").toInt()]++ }
        }

        val bestFive = (1..5).sumOf { timesPicked[it] }
        val worstFive = (26..30).sumOf { timesPicked[it] }
        assertTrue("best five $bestFive should beat worst five $worstFive", bestFive > worstFive)
        assertTrue("every one of the best 30 can still be picked", (1..30).all { timesPicked[it] > 0 })
        assertTrue("rank 31 or lower is never picked", (31..40).all { timesPicked[it] == 0 })
    }

    @Test
    fun `fewer than 30 candidates are picked from what exists`() {
        val result = TopRanking.arrange(ranked(12), alwaysLast)
        assertEquals(12, result.size)
        assertEquals(ranked(12).ids().toSet(), result.ids().toSet())
        assertEquals(idsOfRanks(3..12).toSet(), result.take(10).ids().toSet())
    }

    @Test
    fun `10 or fewer candidates all stay in ranked order`() {
        assertEquals(ranked(7).ids(), TopRanking.arrange(ranked(7), alwaysLast).ids())
        assertEquals(ranked(10).ids(), TopRanking.arrange(ranked(10), alwaysLast).ids())
    }

    @Test
    fun `an empty list gives an empty list`() {
        assertTrue(TopRanking.arrange(emptyList(), alwaysFirst).isEmpty())
    }

    @Test
    fun `a title listed twice appears once`() {
        val withDuplicate = ranked(15) + title("t3")
        val result = TopRanking.arrange(withDuplicate, alwaysFirst)
        assertEquals(ranked(15).ids().toSet(), result.ids().toSet())
        assertEquals("no repeated title", 15, result.size)
    }

    // ---- refresh: a different set ----

    @Test
    fun `refresh gives a different set of 10 even when the random source insists on the same one`() {
        val first = TopRanking.arrange(ranked(50), alwaysFirst)

        val again = TopRanking.arrangeDifferent(ranked(50), first, alwaysFirst)

        assertNotNull(again)
        assertFalse(again!!.take(10).ids().toSet() == first.take(10).ids().toSet())
        assertEquals(50, again.size)
        assertEquals(50, again.ids().toSet().size)
    }

    @Test
    fun `refresh with a pool of 11 can still change one title`() {
        val first = TopRanking.arrange(ranked(11), alwaysFirst)
        val again = TopRanking.arrangeDifferent(ranked(11), first, alwaysFirst)
        assertNotNull(again)
        assertFalse(again!!.take(10).ids().toSet() == first.take(10).ids().toSet())
    }

    @Test
    fun `refresh is impossible with 10 or fewer titles`() {
        val ten = ranked(10)
        assertNull(TopRanking.arrangeDifferent(ten, TopRanking.arrange(ten, alwaysFirst), alwaysFirst))
        assertNull(TopRanking.arrangeDifferent(emptyList(), emptyList(), alwaysFirst))
    }

    // ---- keeping the picks ----

    @Test
    fun `picks that are still there stay and a missing one is replaced by the best ranked title left`() {
        val first = TopRanking.arrange(ranked(50), alwaysLast) // picks r21..r30
        val remaining = ranked(50).filter { it.id != "t25" }

        val result = TopRanking.keepPicks(remaining, first.map { it.id })!!

        assertEquals((idsOfRanks(21..24) + idsOfRanks(26..30) + "t1").toSet(), result.take(10).ids().toSet())
        assertEquals(49, result.size)
        assertEquals(49, result.ids().toSet().size)
    }

    @Test
    fun `nothing changes when all picks are still there`() {
        val first = TopRanking.arrange(ranked(50), alwaysLast)
        assertEquals(first.ids(), TopRanking.keepPicks(ranked(50), first.ids())!!.ids())
    }

    @Test
    fun `without any remaining pick the caller must choose again`() {
        assertNull(TopRanking.keepPicks(ranked(20), listOf("gone1", "gone2")))
        assertNull(TopRanking.keepPicks(ranked(20), emptyList()))
    }
}
