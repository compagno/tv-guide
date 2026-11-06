package com.tvguide.app.domain.exchange

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tick rows on the Export card: Liked and Watch later, with the number of titles in each. */
class ExportSelectionTest {
    private fun counts(liked: Int, later: Int) = mapOf(TransferList.LIKED to liked, TransferList.WATCH_LATER to later)

    @Test
    fun `both lists start ticked and the count adds them up`() {
        val selection = ExportSelection.initial(counts(liked = 12, later = 5))
        assertTrue(selection.isTicked(TransferList.LIKED))
        assertTrue(selection.isTicked(TransferList.WATCH_LATER))
        assertEquals(17, selection.selectedCount)
        assertTrue(selection.canExport)
    }

    @Test
    fun `unticking a list removes its titles from the count`() {
        val selection = ExportSelection.initial(counts(12, 5)).toggle(TransferList.LIKED)
        assertFalse(selection.isTicked(TransferList.LIKED))
        assertEquals(5, selection.selectedCount)
    }

    @Test
    fun `ticking again brings it back`() {
        val selection = ExportSelection.initial(counts(12, 5)).toggle(TransferList.LIKED).toggle(TransferList.LIKED)
        assertEquals(17, selection.selectedCount)
    }

    @Test
    fun `with nothing ticked export is not possible`() {
        val selection = ExportSelection.initial(counts(12, 5)).toggle(TransferList.LIKED).toggle(TransferList.WATCH_LATER)
        assertEquals(0, selection.selectedCount)
        assertFalse(selection.canExport)
    }

    @Test
    fun `an empty list cannot be ticked and starts unticked`() {
        val selection = ExportSelection.initial(counts(liked = 0, later = 5))
        assertFalse(selection.canTick(TransferList.LIKED))
        assertFalse(selection.isTicked(TransferList.LIKED))
        assertEquals(selection, selection.toggle(TransferList.LIKED))
        assertEquals(5, selection.selectedCount)
    }

    @Test
    fun `when both lists are empty there is nothing to export`() {
        val selection = ExportSelection.initial(counts(0, 0))
        assertFalse(selection.canExport)
        assertEquals(0, selection.selectedCount)
    }

    @Test
    fun `ticked lists are reported in a fixed order`() {
        val selection = ExportSelection.initial(counts(1, 1))
        assertEquals(listOf(TransferList.LIKED, TransferList.WATCH_LATER), selection.tickedLists)
    }

    @Test
    fun `the count of each list is available for its row`() {
        assertEquals(12, ExportSelection.initial(counts(12, 5)).countOf(TransferList.LIKED))
    }
}
