package com.tvguide.app.domain.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Like, NEW, star and alert colour choices: absent means original, and what counts as "changed". */
class ColourChoicesTest {
    private val green = 0xFF00C853.toInt()
    private val blue = 0xFF2962FF.toInt()

    @Test
    fun `the original colours are the ones the app always had, the same everywhere`() {
        assertEquals(
            listOf(0xFFFF4D79, 0xFFFFB020, 0xFFFFB020, 0xFFFF9A9A, 0xFFFFE3A8, 0xFFCFE8FF, 0xFF4CD6A0).map { it.toInt() },
            ColourKind.entries.map { it.original },
        )
    }

    @Test
    fun `the kinds are grouped as on the Colours page`() {
        assertEquals(listOf(ColourKind.LIKE, ColourKind.NEW, ColourKind.STAR), ColourKind.entries.filter { it.group == ColourGroup.HIGHLIGHTS })
        assertEquals(listOf(ColourKind.ERROR, ColourKind.WARNING), ColourKind.entries.filter { it.group == ColourGroup.ALERTS })
        assertEquals(listOf(ColourKind.INFO, ColourKind.SUCCESS), ColourKind.entries.filter { it.group == ColourGroup.MORE })
    }

    @Test
    fun `nothing chosen means every colour is the original and nothing is changed`() {
        val choices = ColourChoices()
        ColourKind.entries.forEach {
            assertEquals(it.original, choices.colour(it))
            assertFalse(choices.isChanged(it))
        }
        assertEquals(0, choices.changedCount)
        assertEquals("Original - Like, NEW, star, alerts", choices.summary)
    }

    @Test
    fun `the default appearance has the original colours`() {
        assertEquals(ColourChoices(), Appearance.DEFAULT.colours)
    }

    @Test
    fun `a chosen colour is returned and counts as changed`() {
        val choices = ColourChoices().with(ColourKind.LIKE, green)
        assertEquals(green, choices.colour(ColourKind.LIKE))
        assertTrue(choices.isChanged(ColourKind.LIKE))
        assertFalse(choices.isChanged(ColourKind.NEW))
        assertEquals(1, choices.changedCount)
        assertEquals("1 changed - Like, NEW, star, alerts", choices.summary)
    }

    @Test
    fun `several changes are counted`() {
        val choices = ColourChoices().with(ColourKind.LIKE, green).with(ColourKind.STAR, blue).with(ColourKind.SUCCESS, blue)
        assertEquals(3, choices.changedCount)
        assertEquals("3 changed - Like, NEW, star, alerts", choices.summary)
    }

    @Test
    fun `a chosen colour is always opaque`() {
        assertEquals(0xFF00C853.toInt(), ColourChoices().with(ColourKind.LIKE, 0x8000C853.toInt()).colour(ColourKind.LIKE))
    }

    @Test
    fun `choosing the original colour again is the same as never having changed it`() {
        val back = ColourChoices().with(ColourKind.ERROR, green).with(ColourKind.ERROR, ColourKind.ERROR.original)
        assertEquals(ColourChoices(), back)
        assertFalse(back.isChanged(ColourKind.ERROR))
    }

    @Test
    fun `the original written with transparency is still the original`() {
        assertEquals(ColourChoices(), ColourChoices().with(ColourKind.LIKE, 0x80FF4D79.toInt()))
    }

    @Test
    fun `reset puts back one colour and leaves the others`() {
        val choices = ColourChoices().with(ColourKind.LIKE, green).with(ColourKind.STAR, blue).reset(ColourKind.LIKE)
        assertEquals(ColourKind.LIKE.original, choices.colour(ColourKind.LIKE))
        assertEquals(blue, choices.colour(ColourKind.STAR))
        assertEquals(1, choices.changedCount)
    }

    @Test
    fun `a label other than Auto makes NEW changed even with the original colour`() {
        val choices = ColourChoices().withNewLabel(NewLabelMode.DARK)
        assertTrue(choices.isChanged(ColourKind.NEW))
        assertEquals(1, choices.changedCount)
        assertEquals(ColourKind.NEW.original, choices.colour(ColourKind.NEW))
    }

    @Test
    fun `going back to the Auto label makes NEW unchanged again`() {
        val choices = ColourChoices().withNewLabel(NewLabelMode.LIGHT).withNewLabel(NewLabelMode.AUTO)
        assertFalse(choices.isChanged(ColourKind.NEW))
        assertEquals(ColourChoices(), choices)
    }

    @Test
    fun `resetting NEW also puts the label back to Auto`() {
        val choices = ColourChoices().with(ColourKind.NEW, green).withNewLabel(NewLabelMode.LIGHT).reset(ColourKind.NEW)
        assertEquals(ColourChoices(), choices)
    }

    @Test
    fun `resetting another colour does not touch the NEW label`() {
        val choices = ColourChoices().with(ColourKind.LIKE, green).withNewLabel(NewLabelMode.DARK).reset(ColourKind.LIKE)
        assertEquals(NewLabelMode.DARK, choices.newLabel)
        assertTrue(choices.isChanged(ColourKind.NEW))
    }

    @Test
    fun `a changed colour and a changed label of NEW count once`() {
        val choices = ColourChoices().with(ColourKind.NEW, green).withNewLabel(NewLabelMode.DARK)
        assertEquals(1, choices.changedCount)
    }
}
