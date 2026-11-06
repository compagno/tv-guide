package com.tvguide.app.domain

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "Show disliked" option of the main filters (off by default). */
class ShowDislikedFilterTest {
    @Test
    fun `it is off by default`() {
        assertFalse(Filters.NONE.showDisliked)
        assertFalse(Filters().showDisliked)
    }

    @Test
    fun `toggling switches it on and off again`() {
        val on = Filters.NONE.toggleShowDisliked()
        assertTrue(on.showDisliked)
        assertFalse(on.toggleShowDisliked().showDisliked)
    }

    @Test
    fun `toggling keeps the services and genres`() {
        val filters = Filters(setOf(Service.HULU), setOf("Drama")).toggleShowDisliked()
        assertEquals(setOf(Service.HULU), filters.services)
        assertEquals(setOf("Drama"), filters.genres)
    }

    @Test
    fun `it counts as one active filter on the badge`() {
        assertEquals(1, Filters(showDisliked = true).activeCount)
        assertEquals(3, Filters(setOf(Service.HULU), setOf("Drama"), showDisliked = true).activeCount)
    }

    @Test
    fun `it never changes which titles match`() {
        val drama = title("tt1", genres = listOf("Drama"))
        val comedy = title("tt2", genres = listOf("Comedy"))
        val filters = Filters(genres = setOf("Drama"), showDisliked = true)
        assertTrue(filters.matches(drama))
        assertFalse(filters.matches(comedy))
    }

    @Test
    fun `movies keep it although they lose the service filter`() {
        val filters = Filters(setOf(Service.NETFLIX), setOf("Drama"), showDisliked = true).forKind(TitleKind.MOVIE)
        assertTrue(filters.showDisliked)
        assertTrue(filters.services.isEmpty())
    }
}
