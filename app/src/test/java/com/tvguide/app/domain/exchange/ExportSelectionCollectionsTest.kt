package com.tvguide.app.domain.exchange

import com.tvguide.app.ui.exchange.ExchangeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tick rows of the Export card with Disliked and the single tri-state "Collections" parent row.
 * Collections are told apart by id; empty ones cannot be ticked and are not counted.
 */
class ExportSelectionCollectionsTest {
    private val lists = mapOf(TransferList.LIKED to 8, TransferList.WATCH_LATER to 5, TransferList.DISLIKED to 6)

    /** Four collections: ids 1, 2, 3 have titles; id 4 is empty. */
    private val collections = mapOf(1L to 7, 2L to 6, 3L to 5, 4L to 0)

    private fun selection() = ExportSelection.initial(lists, collections)

    // --- lists ---

    @Test
    fun `Disliked is a third list that starts ticked`() {
        assertTrue(selection().isTicked(TransferList.DISLIKED))
        assertEquals(6, selection().countOf(TransferList.DISLIKED))
    }

    @Test
    fun `an empty Disliked list cannot be ticked`() {
        val s = ExportSelection.initial(lists + (TransferList.DISLIKED to 0), collections)
        assertFalse(s.canTick(TransferList.DISLIKED))
        assertFalse(s.isTicked(TransferList.DISLIKED))
    }

    // --- collections start state ---

    @Test
    fun `every collection with titles starts ticked and the empty one does not`() {
        val s = selection()
        assertTrue(s.isCollectionTicked(1L))
        assertTrue(s.isCollectionTicked(3L))
        assertFalse(s.isCollectionTicked(4L))
        assertFalse(s.canTickCollection(4L))
        assertEquals(listOf(1L, 2L, 3L), s.tickedCollectionIds)
    }

    @Test
    fun `the parent is fully ticked when every tickable collection is ticked`() {
        assertEquals(TickState.ALL, selection().collectionsState)
    }

    @Test
    fun `the count of titles adds lists and ticked collections`() {
        assertEquals(8 + 5 + 6 + 7 + 6 + 5, selection().selectedCount)
    }

    @Test
    fun `list count and collection count are given separately for the summary line`() {
        val s = selection()
        assertEquals(3, s.tickedListCount)
        assertEquals(3, s.tickedCollectionIds.size)
    }

    // --- single collection ---

    @Test
    fun `unticking one collection gives the middle state and takes its titles off the count`() {
        val s = selection().toggleCollection(2L)
        assertEquals(TickState.SOME, s.collectionsState)
        assertFalse(s.isCollectionTicked(2L))
        assertEquals(8 + 5 + 6 + 7 + 5, s.selectedCount)
    }

    @Test
    fun `an empty collection cannot be toggled`() {
        assertEquals(selection(), selection().toggleCollection(4L))
    }

    @Test
    fun `an unknown collection id is ignored`() {
        assertEquals(selection(), selection().toggleCollection(99L))
    }

    @Test
    fun `unticking all single collections gives the empty parent state`() {
        val s = selection().toggleCollection(1L).toggleCollection(2L).toggleCollection(3L)
        assertEquals(TickState.NONE, s.collectionsState)
    }

    // --- parent ---

    @Test
    fun `tapping a fully ticked parent unticks every collection`() {
        val s = selection().toggleAllCollections()
        assertEquals(TickState.NONE, s.collectionsState)
        assertTrue(s.tickedCollectionIds.isEmpty())
    }

    @Test
    fun `tapping an empty parent ticks every non-empty collection`() {
        val s = selection().toggleAllCollections().toggleAllCollections()
        assertEquals(TickState.ALL, s.collectionsState)
        assertEquals(listOf(1L, 2L, 3L), s.tickedCollectionIds)
    }

    @Test
    fun `tapping a parent in the middle state ticks everything`() {
        val s = selection().toggleCollection(1L).toggleAllCollections()
        assertEquals(TickState.ALL, s.collectionsState)
    }

    @Test
    fun `with no collections at all the parent is empty and tapping it changes nothing`() {
        val s = ExportSelection.initial(lists, emptyMap())
        assertEquals(TickState.NONE, s.collectionsState)
        assertEquals(s, s.toggleAllCollections())
    }

    @Test
    fun `with only empty collections the parent cannot be ticked`() {
        val s = ExportSelection.initial(lists, mapOf(4L to 0))
        assertEquals(TickState.NONE, s.collectionsState)
        assertTrue(s.tickedCollectionIds.isEmpty())
    }

    // --- can export ---

    @Test
    fun `collections alone are enough to export`() {
        val s = ExportSelection.initial(lists, collections)
            .toggle(TransferList.LIKED).toggle(TransferList.WATCH_LATER).toggle(TransferList.DISLIKED)
        assertTrue(s.canExport)
    }

    @Test
    fun `with everything unticked export is not possible`() {
        val s = selection().toggleAllCollections()
            .toggle(TransferList.LIKED).toggle(TransferList.WATCH_LATER).toggle(TransferList.DISLIKED)
        assertEquals(0, s.selectedCount)
        assertFalse(s.canExport)
    }

    // --- wording ---

    @Test
    fun `the summary line counts lists and collections`() {
        assertEquals("3 lists and 2 collections selected", ExchangeText.selectionSummary(lists = 3, collections = 2))
        assertEquals("1 list and 1 collection selected", ExchangeText.selectionSummary(lists = 1, collections = 1))
    }

    @Test
    fun `the summary line leaves a zero part out`() {
        assertEquals("2 lists selected", ExchangeText.selectionSummary(lists = 2, collections = 0))
        assertEquals("4 collections selected", ExchangeText.selectionSummary(lists = 0, collections = 4))
    }

    @Test
    fun `the parent subtitle says All or n of total`() {
        assertEquals("All 4 collections", ExchangeText.collectionsParentSubtitle(selected = 4, total = 4))
        assertEquals("All 1 collection", ExchangeText.collectionsParentSubtitle(selected = 1, total = 1))
        assertEquals("2 of 4 selected", ExchangeText.collectionsParentSubtitle(selected = 2, total = 4))
        assertEquals("0 of 4 selected", ExchangeText.collectionsParentSubtitle(selected = 0, total = 4))
    }
}
