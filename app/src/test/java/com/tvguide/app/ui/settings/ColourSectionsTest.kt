package com.tvguide.app.ui.settings

import androidx.compose.runtime.saveable.SaverScope
import com.tvguide.app.domain.appearance.ColourGroup
import com.tvguide.app.domain.appearance.ColourKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Colours page: the live strip at the top is tappable and acts like tapping the colour's own section; the rows form an
 * accordion (one open at a time) with "More status colours" collapsed at first.
 */
class ColourSectionsTest {
    // ---- strip element -> colour ----

    @Test
    fun `every strip element stands for its own colour`() {
        assertEquals(ColourKind.LIKE, ColourStrip.kindFor(StripElement.LIKE))
        assertEquals(ColourKind.NEW, ColourStrip.kindFor(StripElement.NEW))
        assertEquals(ColourKind.STAR, ColourStrip.kindFor(StripElement.STAR))
        assertEquals(ColourKind.ERROR, ColourStrip.kindFor(StripElement.ERROR))
        assertEquals(ColourKind.WARNING, ColourStrip.kindFor(StripElement.WARNING))
        assertEquals(ColourKind.INFO, ColourStrip.kindFor(StripElement.INFO))
        assertEquals(ColourKind.SUCCESS, ColourStrip.kindFor(StripElement.SUCCESS))
    }

    @Test
    fun `the strip covers every colour exactly once`() {
        val kinds = StripElement.entries.map { ColourStrip.kindFor(it) }
        assertEquals(ColourKind.entries.toSet(), kinds.toSet())
        assertEquals(kinds.size, kinds.toSet().size)
    }

    // ---- accordion ----

    @Test
    fun `at first Like is open and More status colours is collapsed`() {
        val state = AccordionState()
        assertEquals(ColourKind.LIKE, state.open)
        assertFalse(state.moreExpanded)
    }

    @Test
    fun `tapping a closed row opens it and closes the one that was open`() {
        val state = AccordionState().toggle(ColourKind.STAR)
        assertEquals(ColourKind.STAR, state.open)
    }

    @Test
    fun `tapping the open row closes it`() {
        assertNull(AccordionState().toggle(ColourKind.LIKE).open)
    }

    @Test
    fun `tapping the header of Info or Success while More is collapsed cannot happen, but if it does it opens the row and expands More`() {
        // Chosen rule: a row that is opened must be visible, so toggle expands More for its group (same as reveal).
        val state = AccordionState().toggle(ColourKind.INFO)
        assertEquals(ColourKind.INFO, state.open)
        assertTrue(state.moreExpanded)
        assertNull(state.toggle(ColourKind.INFO).open) // a second tap closes it, More stays expanded
        assertTrue(state.toggle(ColourKind.INFO).moreExpanded)
    }

    @Test
    fun `the state survives being saved and restored, for example over a rotation`() {
        listOf(
            AccordionState(),
            AccordionState(open = null),
            AccordionState(open = ColourKind.SUCCESS, moreExpanded = true),
            AccordionState(open = ColourKind.NEW, moreExpanded = true),
        ).forEach { original ->
            val saved = with(AccordionState.Saver) { SaverScope { true }.save(original) }
            assertEquals(original, AccordionState.Saver.restore(saved!!))
        }
    }

    @Test
    fun `Like, NEW, star and the two alerts are visible at first, Info and Success are not`() {
        val state = AccordionState()
        listOf(ColourKind.LIKE, ColourKind.NEW, ColourKind.STAR, ColourKind.ERROR, ColourKind.WARNING).forEach { assertTrue(it.name, state.isVisible(it)) }
        listOf(ColourKind.INFO, ColourKind.SUCCESS).forEach { assertFalse(it.name, state.isVisible(it)) }
    }

    @Test
    fun `expanding More status colours shows Info and Success`() {
        val state = AccordionState().toggleMore()
        assertTrue(state.moreExpanded)
        assertTrue(state.isVisible(ColourKind.INFO))
        assertTrue(state.isVisible(ColourKind.SUCCESS))
    }

    @Test
    fun `collapsing More status colours closes an open Info or Success row`() {
        val open = AccordionState(open = ColourKind.INFO, moreExpanded = true).toggleMore()
        assertFalse(open.moreExpanded)
        assertNull(open.open)
    }

    @Test
    fun `collapsing More status colours keeps an open row of another group`() {
        val state = AccordionState(open = ColourKind.NEW, moreExpanded = true).toggleMore()
        assertEquals(ColourKind.NEW, state.open)
    }

    // ---- tapping the strip ----

    @Test
    fun `tapping a strip element opens that colour and closes the others`() {
        val state = AccordionState(open = ColourKind.LIKE).reveal(ColourKind.WARNING)
        assertEquals(ColourKind.WARNING, state.open)
        assertFalse(state.moreExpanded)
    }

    @Test
    fun `tapping Info or Success on the strip expands More status colours too`() {
        val info = AccordionState().reveal(ColourKind.INFO)
        assertEquals(ColourKind.INFO, info.open)
        assertTrue(info.moreExpanded)
        assertTrue(info.isVisible(ColourKind.INFO))
        val success = AccordionState().reveal(ColourKind.SUCCESS)
        assertEquals(ColourKind.SUCCESS, success.open)
        assertTrue(success.moreExpanded)
    }

    @Test
    fun `tapping the strip for the row that is already open keeps it open`() {
        // Unlike a tap on the row header, the strip never closes a row: the next pick must change that colour.
        val state = AccordionState(open = ColourKind.NEW).reveal(ColourKind.NEW)
        assertEquals(ColourKind.NEW, state.open)
    }

    @Test
    fun `tapping the strip never collapses More status colours`() {
        val state = AccordionState(open = ColourKind.INFO, moreExpanded = true).reveal(ColourKind.LIKE)
        assertTrue(state.moreExpanded)
        assertEquals(ColourKind.LIKE, state.open)
    }

    @Test
    fun `a strip tap on a colour of More only ever needs expanding for that group`() {
        ColourKind.entries.forEach {
            val state = AccordionState().reveal(it)
            assertEquals(it, state.open)
            assertEquals(it.group == ColourGroup.MORE, state.moreExpanded)
            assertTrue(state.isVisible(it))
        }
    }
}
