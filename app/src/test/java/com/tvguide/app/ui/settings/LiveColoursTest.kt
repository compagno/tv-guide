package com.tvguide.app.ui.settings

import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the live (not yet saved) colours of a slider drag are laid over the saved colours on the Colours page. */
class LiveColoursTest {
    private val green = 0xFF00C853.toInt()
    private val blue = 0xFF2962FF.toInt()
    private val saved = ColourChoices()

    @Test
    fun `without a drag the saved colours are shown`() {
        assertEquals(saved, LiveColours().merge(saved))
    }

    @Test
    fun `a drag shows its colour before anything is saved`() {
        val live = LiveColours().drag(ColourKind.LIKE, green)
        assertEquals(green, live.merge(saved).colour(ColourKind.LIKE))
        assertEquals(ColourKind.LIKE, live.dragging)
    }

    @Test
    fun `a drag changes only its own colour`() {
        val merged = LiveColours().drag(ColourKind.LIKE, green).merge(saved.with(ColourKind.STAR, blue))
        assertEquals(blue, merged.colour(ColourKind.STAR))
        assertEquals(ColourKind.NEW.original, merged.colour(ColourKind.NEW))
    }

    @Test
    fun `after the finger lifts the value stays, so the preview does not jump back`() {
        val live = LiveColours().drag(ColourKind.LIKE, green).lift(ColourKind.LIKE)
        assertEquals(null, live.dragging)
        assertEquals(green, live.merge(saved).colour(ColourKind.LIKE))
    }

    @Test
    fun `when the save arrives the value is dropped and the saved colour shows`() {
        val live = LiveColours().drag(ColourKind.LIKE, green).lift(ColourKind.LIKE).onSavedChanged()
        assertTrue(live.values.isEmpty())
        assertEquals(green, live.merge(saved.with(ColourKind.LIKE, green)).colour(ColourKind.LIKE))
    }

    @Test
    fun `a drag that is still going on survives a change of the saved colours`() {
        val live = LiveColours().drag(ColourKind.LIKE, green).onSavedChanged()
        assertEquals(green, live.merge(saved).colour(ColourKind.LIKE))
    }

    @Test
    fun `lifting at the value that was already saved leaves a stale entry that Reset then clears`() {
        // The slider is lifted at the saved value: no save happens, so the entry stays.
        val savedGreen = saved.with(ColourKind.LIKE, green)
        val live = LiveColours().drag(ColourKind.LIKE, green).lift(ColourKind.LIKE)
        assertEquals(green, live.merge(savedGreen).colour(ColourKind.LIKE))

        // Reset changes the saved colours: the stale entry must not bring the old colour back.
        val afterReset = live.onSavedChanged()
        assertEquals(ColourKind.LIKE.original, afterReset.merge(savedGreen.reset(ColourKind.LIKE)).colour(ColourKind.LIKE))
    }

    @Test
    fun `a preset pick while a stale entry exists shows the preset, not the old drag`() {
        val live = LiveColours().drag(ColourKind.STAR, green).lift(ColourKind.STAR)
        val afterPreset = live.onSavedChanged()
        assertEquals(blue, afterPreset.merge(saved.with(ColourKind.STAR, blue)).colour(ColourKind.STAR))
    }

    @Test
    fun `Make it readable replacing the saved colour is shown, not a stale drag`() {
        val live = LiveColours().drag(ColourKind.ERROR, green).lift(ColourKind.ERROR)
        val fixed = 0xFFFF8A80.toInt()
        assertEquals(fixed, live.onSavedChanged().merge(saved.with(ColourKind.ERROR, fixed)).colour(ColourKind.ERROR))
    }

    @Test
    fun `lifting a slider of another colour does not end the drag`() {
        val live = LiveColours().drag(ColourKind.LIKE, green).lift(ColourKind.NEW)
        assertEquals(ColourKind.LIKE, live.dragging)
    }

    @Test
    fun `a live value equal to the original is shown as the original`() {
        val live = LiveColours().drag(ColourKind.LIKE, ColourKind.LIKE.original)
        assertEquals(ColourChoices(), live.merge(saved))
    }
}
