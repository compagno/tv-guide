package com.tvguide.app.domain.collections

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** Name rules of the create / rename dialog: not empty, at most 40 characters, unique ignoring upper/lower case. */
class CollectionNameRulesTest {
    private fun existing(vararg names: String) =
        names.mapIndexed { index, name -> TitleCollection(index + 1L, name, Instant.EPOCH, emptyList()) }

    @Test
    fun `a normal new name is fine`() {
        assertNull(CollectionNameRules.check("Road trip", existing("Sci-fi picks")))
    }

    @Test
    fun `an empty name or only spaces is blank`() {
        assertEquals(NameProblem.BLANK, CollectionNameRules.check("", existing()))
        assertEquals(NameProblem.BLANK, CollectionNameRules.check("   ", existing()))
    }

    @Test
    fun `40 characters are allowed and 41 are too long`() {
        assertNull(CollectionNameRules.check("a".repeat(40), existing()))
        assertEquals(NameProblem.TOO_LONG, CollectionNameRules.check("a".repeat(41), existing()))
    }

    @Test
    fun `spaces around the name do not count towards the length`() {
        assertNull(CollectionNameRules.check("  " + "a".repeat(40) + "  ", existing()))
    }

    @Test
    fun `the same name in other letter case is a duplicate`() {
        assertEquals(NameProblem.DUPLICATE, CollectionNameRules.check("sci-fi PICKS", existing("Sci-fi picks")))
    }

    @Test
    fun `a duplicate is found even with spaces around it`() {
        assertEquals(NameProblem.DUPLICATE, CollectionNameRules.check("  Sci-fi picks ", existing("Sci-fi picks")))
    }

    @Test
    fun `renaming a collection to its own name in another case is allowed`() {
        assertNull(CollectionNameRules.check("SUNDAY NIGHT", existing("Sunday night"), ignoringId = 1L))
    }

    @Test
    fun `renaming to the name of another collection is a duplicate`() {
        assertEquals(NameProblem.DUPLICATE, CollectionNameRules.check("Two", existing("One", "Two"), ignoringId = 1L))
    }

    @Test
    fun `clean trims the name`() {
        assertEquals("Road trip", CollectionNameRules.clean("  Road trip "))
    }
}
