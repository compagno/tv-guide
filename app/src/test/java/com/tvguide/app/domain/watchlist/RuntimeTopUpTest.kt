package com.tvguide.app.domain.watchlist

import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which saved titles the one-off, Wi-Fi-only runtime top-up fetches, and when it runs. */
class RuntimeTopUpTest {
    private fun t(id: String, runtime: Int? = null) = title(id, runtimeMinutes = runtime)

    @Test
    fun `only titles without a runtime are selected`() {
        val picked = RuntimeTopUp.select(tracked = listOf(t("a", 50), t("b")), cached = emptyList(), limit = 10)
        assertEquals(listOf("b"), picked.map { it.id })
    }

    @Test
    fun `tracked titles come before cached ones`() {
        val picked = RuntimeTopUp.select(tracked = listOf(t("x")), cached = listOf(t("c1"), t("c2")), limit = 10)
        assertEquals(listOf("x", "c1", "c2"), picked.map { it.id })
    }

    @Test
    fun `a title in both lists is selected once`() {
        val picked = RuntimeTopUp.select(tracked = listOf(t("a")), cached = listOf(t("a"), t("b")), limit = 10)
        assertEquals(listOf("a", "b"), picked.map { it.id })
    }

    @Test
    fun `the limit caps how many are fetched`() {
        val picked = RuntimeTopUp.select(tracked = listOf(t("a"), t("b"), t("c")), cached = emptyList(), limit = 2)
        assertEquals(listOf("a", "b"), picked.map { it.id })
    }

    @Test
    fun `a title with a runtime on the tracked row is not selected even if its cached copy has none`() {
        val picked = RuntimeTopUp.select(tracked = listOf(t("a", 50)), cached = listOf(t("a")), limit = 10)
        assertTrue(picked.isEmpty())
    }

    @Test
    fun `limit zero selects nothing`() {
        assertTrue(RuntimeTopUp.select(listOf(t("a")), listOf(t("b")), limit = 0).isEmpty())
    }

    @Test
    fun `nothing to do when every title has a runtime`() {
        assertTrue(RuntimeTopUp.select(listOf(t("a", 40)), listOf(t("b", 90)), limit = 10).isEmpty())
    }

    @Test
    fun `runs only once and only when loading is allowed`() {
        assertTrue(RuntimeTopUp.shouldRun(alreadyDone = false, loadingAllowed = true))
        assertFalse(RuntimeTopUp.shouldRun(alreadyDone = true, loadingAllowed = true))
        assertFalse(RuntimeTopUp.shouldRun(alreadyDone = false, loadingAllowed = false))
    }
}
