package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.domain.model.Service
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Uses a REAL TVmaze `/shows` page sample (27 shows, trimmed), saved in `src/test/resources/tvmaze/`.
 * Expected values below were read from that data by hand, not computed with the code under test.
 * Includes the real channel names TVmaze uses ("Apple TV", "HBO Max", "Hulu Japan", "Disney Channel" ...).
 */
class TvMazeRealDataTest {
    private val sample: String = javaClass.getResource("/tvmaze/shows_sample.json")!!.readText()

    private fun titlesById() = TvMazeParser.parseShows(sample).associateBy { it.id }

    @Test
    fun `the whole real sample is read`() {
        assertEquals(27, TvMazeParser.parseShows(sample).size)
    }

    @Test
    fun `real channel names map to the right services`() {
        val services = titlesById().mapValues { it.value.service }
        assertEquals(Service.NETFLIX, services["tv75138"]) // Homicide
        assertEquals(Service.PRIME_VIDEO, services["tv82707"]) // Neagley, "Prime Video"
        assertEquals(Service.DISNEY_PLUS, services["tv75096"]) // Pauline, "Disney+"
        assertEquals(Service.HULU, services["tv75030"]) // Paradise
        assertEquals(Service.APPLE_TV_PLUS, services["tv80179"]) // Wonder Pets, "Apple TV"
        assertEquals(Service.APPLE_TV_PLUS, services["tv75029"]) // Neuromancer, "Apple TV"
        assertEquals(Service.HBO, services["tv80035"]) // It's Florida, Man, "HBO"
        assertEquals(Service.HBO, services["tv77572"]) // "HBO Max"
    }

    @Test
    fun `look-alike channels do not map to a service`() {
        val services = titlesById().mapValues { it.value.service }
        assertNull("Hulu Japan", services["tv82639"])
        assertNull("Disney Channel", services["tv80180"])
        assertNull("Newsmax", services["tv80161"])
    }

    @Test
    fun `popularity ended status and premiere date come from the real fields`() {
        val homicide = titlesById().getValue("tv75138")
        assertEquals(95, homicide.popularity)
        assertEquals(7.2, homicide.rating!!, 0.001)
        assertEquals("2024-03-20", homicide.premiered)
        assertEquals(false, homicide.isEnded)
        assertEquals(true, titlesById().getValue("tv77725").isEnded) // Seven Dials, status Ended
        assertNull(titlesById().getValue("tv82662").premiered) // Pascagoula 73 has no premiere date yet
    }
}
