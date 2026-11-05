package com.tvguide.app.domain

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltersTest {
    private val severance = title("tv1", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"))
    private val theBear = title("tv2", service = Service.HULU, genres = listOf("Comedy", "Drama"))
    private val unknownService = title("tt1", service = null, genres = listOf("Drama"))
    private val noGenres = title("tv3", service = Service.HULU, genres = emptyList())

    @Test
    fun `no filters match every title`() {
        listOf(severance, theBear, unknownService, noGenres).forEach {
            assertTrue(it.name, Filters.NONE.matches(it))
        }
    }

    @Test
    fun `active count adds services and genres`() {
        val filters = Filters(setOf(Service.HULU, Service.NETFLIX), setOf("Drama"))
        assertEquals(3, filters.activeCount)
        assertEquals(0, Filters.NONE.activeCount)
    }

    @Test
    fun `service filter keeps only titles on a selected service`() {
        val filters = Filters(services = setOf(Service.HULU))
        assertTrue(filters.matches(theBear))
        assertFalse(filters.matches(severance))
    }

    @Test
    fun `several services are alternatives not requirements`() {
        val filters = Filters(services = setOf(Service.HULU, Service.APPLE_TV_PLUS))
        assertTrue(filters.matches(theBear))
        assertTrue(filters.matches(severance))
    }

    @Test
    fun `service filter rejects titles whose service is unknown`() {
        assertFalse(Filters(services = setOf(Service.HULU)).matches(unknownService))
    }

    @Test
    fun `genre filter matches when any selected genre is present`() {
        val filters = Filters(genres = setOf("Comedy", "Horror"))
        assertTrue(filters.matches(theBear))
        assertFalse(filters.matches(severance))
    }

    @Test
    fun `genre matching ignores case`() {
        assertTrue(Filters(genres = setOf("sci-fi")).matches(severance))
    }

    @Test
    fun `genre filter rejects titles without genres`() {
        assertFalse(Filters(genres = setOf("Drama")).matches(noGenres))
    }

    @Test
    fun `service and genre must both match`() {
        val filters = Filters(services = setOf(Service.HULU), genres = setOf("Sci-Fi"))
        assertFalse("Hulu but not Sci-Fi", filters.matches(theBear))
        assertFalse("Sci-Fi but not Hulu", filters.matches(severance))
        assertTrue(filters.matches(title("x", service = Service.HULU, genres = listOf("Sci-Fi"))))
    }

    @Test
    fun `toggling a service adds then removes it`() {
        val added = Filters.NONE.toggleService(Service.NETFLIX)
        assertEquals(setOf(Service.NETFLIX), added.services)
        assertEquals(Filters.NONE, added.toggleService(Service.NETFLIX))
    }

    @Test
    fun `toggling a genre adds then removes it ignoring case`() {
        val added = Filters.NONE.toggleGenre("Drama")
        assertEquals(setOf("Drama"), added.genres)
        assertEquals(Filters.NONE, added.toggleGenre("drama"))
    }

    @Test
    fun `toggling one group leaves the other untouched`() {
        val start = Filters(services = setOf(Service.HBO), genres = setOf("Drama"))
        assertEquals(setOf("Drama"), start.toggleService(Service.HULU).genres)
        assertEquals(setOf(Service.HBO), start.toggleGenre("Comedy").services)
    }
}
