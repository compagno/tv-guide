package com.tvguide.app.ui.home

import com.tvguide.app.domain.suggest.RefreshOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state of one refreshable row: feedback, and which cards play their reveal (once per refresh). */
class RefreshRowStateTest {
    private val state = RefreshRowState()

    @Test
    fun `before any refresh no card reveals`() {
        assertFalse(state.shouldReveal("a", 0))
    }

    @Test
    fun `after a refresh a visible card reveals once, a card scrolled back in does not play it again`() {
        state.onOutcome(RefreshOutcome.Updated(3)) {}
        assertTrue(state.shouldReveal("a", 0))
        assertFalse(state.shouldReveal("a", 0))
    }

    @Test
    fun `cards beyond the first visible ones never reveal`() {
        state.onOutcome(RefreshOutcome.Updated(3)) {}
        assertFalse(state.shouldReveal("late", 6))
        assertFalse(state.shouldReveal("late", 11))
    }

    @Test
    fun `a new refresh lets cards reveal again`() {
        state.onOutcome(RefreshOutcome.Updated(3)) {}
        state.shouldReveal("a", 0)
        state.onOutcome(RefreshOutcome.Updated(2)) {}
        assertTrue(state.shouldReveal("a", 0))
    }

    @Test
    fun `an update sets the feedback and no message, nothing else sends the message`() {
        val messages = mutableListOf<String>()
        state.onOutcome(RefreshOutcome.Updated(5), messages::add)
        assertEquals("Updated - 5 new suggestions", state.feedback)
        assertTrue(messages.isEmpty())

        state.onOutcome(RefreshOutcome.NoOtherSuggestions, messages::add)
        assertEquals(listOf("No other suggestions right now"), messages)
        assertEquals(1, state.tick)
    }
}
