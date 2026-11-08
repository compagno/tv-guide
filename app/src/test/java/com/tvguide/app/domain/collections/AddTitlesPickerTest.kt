package com.tvguide.app.domain.collections

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "Add titles" picker: saved titles (Liked and Watch later) with a search and a source filter. */
class AddTitlesPickerTest {
    private val andor = title("tt1", "Andor")
    private val silo = title("tt2", "Silo")
    private val dune = title("tt3", "Dune", kind = TitleKind.MOVIE)
    private val heat = title("tt4", "Heat", kind = TitleKind.MOVIE)

    private val liked = listOf(andor, dune)
    private val later = listOf(silo, dune, heat) // Dune is on both lists

    private fun rows(
        filter: PickerFilter = PickerFilter.ALL_SAVED,
        query: String = "",
        inside: Set<String> = emptySet(),
    ) = AddTitlesPicker.rows(liked, later, inside, filter, query)

    private fun ids(rows: List<PickerRow>) = rows.map { it.title.id }

    @Test
    fun `all saved lists liked titles first, then Watch later titles, each title once`() {
        assertEquals(listOf("tt1", "tt3", "tt2", "tt4"), ids(rows()))
    }

    @Test
    fun `the Liked filter shows only liked titles`() {
        assertEquals(listOf("tt1", "tt3"), ids(rows(PickerFilter.LIKED)))
    }

    @Test
    fun `the Watch later filter shows only Watch later titles`() {
        assertEquals(listOf("tt2", "tt3", "tt4"), ids(rows(PickerFilter.WATCH_LATER)))
    }

    @Test
    fun `search matches part of the name, ignoring letter case and spaces around the text`() {
        assertEquals(listOf("tt2"), ids(rows(query = "  SIL ")))
    }

    @Test
    fun `search and filter work together`() {
        assertEquals(listOf("tt3"), ids(rows(PickerFilter.LIKED, query = "dun")))
        assertTrue(rows(PickerFilter.LIKED, query = "silo").isEmpty())
    }

    @Test
    fun `a search with no match gives an empty list`() {
        assertTrue(rows(query = "zzz").isEmpty())
    }

    @Test
    fun `titles already in the collection are marked and still listed`() {
        val result = rows(inside = setOf("tt2"))
        assertEquals(4, result.size)
        assertTrue(result.first { it.title.id == "tt2" }.alreadyInside)
        assertFalse(result.first { it.title.id == "tt1" }.alreadyInside)
    }

    @Test
    fun `nothing saved gives no rows`() {
        assertTrue(AddTitlesPicker.rows(emptyList(), emptyList(), emptySet(), PickerFilter.ALL_SAVED, "").isEmpty())
    }

    @Test
    fun `the filter chips have the labels of the design`() {
        assertEquals(listOf("All saved", "Liked", "Watch later"), PickerFilter.entries.map { it.label })
    }

    @Test
    fun `the confirm button text states the count`() {
        assertEquals("Select titles to add", AddTitlesPicker.confirmLabel(0))
        assertEquals("Add 1 title", AddTitlesPicker.confirmLabel(1))
        assertEquals("Add 3 titles", AddTitlesPicker.confirmLabel(3))
    }
}
