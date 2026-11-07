package com.tvguide.app.ui.collections

import com.tvguide.app.domain.collections.NameProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The wording of the collection messages (snackbars) and the name error, copied from the approved mockup. */
class CollectionTextTest {
    @Test
    fun `messages after create, rename, delete and undo of a delete`() {
        assertEquals("Collection \"Road trip\" created", CollectionText.created("Road trip"))
        assertEquals("Renamed to \"Road trip\"", CollectionText.renamed("Road trip"))
        assertEquals("\"Sunday night\" deleted", CollectionText.deleted("Sunday night"))
        assertEquals("\"Sunday night\" restored", CollectionText.restored("Sunday night"))
    }

    @Test
    fun `messages for titles inside a collection`() {
        assertEquals("Silo removed from Sunday night", CollectionText.titleRemoved("Silo", "Sunday night"))
        assertEquals("\"Silo\" is back in Sunday night", CollectionText.titleBack("Silo", "Sunday night"))
        assertEquals("1 title added to Sunday night", CollectionText.titlesAdded(1, "Sunday night"))
        assertEquals("3 titles added to Sunday night", CollectionText.titlesAdded(3, "Sunday night"))
    }

    @Test
    fun `messages of the Add to collection sheet`() {
        assertEquals("Added to \"Road trip\"", CollectionText.addedTo("Road trip"))
        assertEquals("Removed from \"Road trip\"", CollectionText.removedFrom("Road trip"))
    }

    @Test
    fun `the duplicate error shows the name as it is saved`() {
        assertEquals(
            "You already have a collection called \"Sci-fi picks\".",
            CollectionText.nameError(NameProblem.DUPLICATE, existingName = "Sci-fi picks"),
        )
    }

    @Test
    fun `blank and too long names show no error text because the button and counter say it`() {
        assertNull(CollectionText.nameError(NameProblem.BLANK, existingName = null))
        assertNull(CollectionText.nameError(NameProblem.TOO_LONG, existingName = null))
        assertNull(CollectionText.nameError(null, existingName = null))
    }

    @Test
    fun `the counter shows used of 40`() {
        assertEquals("0 / 40", CollectionText.nameCounter(""))
        assertEquals("10 / 40", CollectionText.nameCounter("Road trip!"))
    }
}
