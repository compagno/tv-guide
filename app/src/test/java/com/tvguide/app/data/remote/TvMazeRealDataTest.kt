package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeCatalogSource
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.testutil.FakeTvMazeApi
import com.tvguide.app.testutil.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Uses a REAL TVmaze `/shows` page sample (27 shows, trimmed), saved in `src/test/resources/tvmaze/`.
 * Expected values below were read from that data by hand, not computed with the code under test.
 * Includes the real channel names TVmaze uses ("Apple TV", "HBO Max", "Hulu Japan", "Disney Channel" ...).
 */
class TvMazeRealDataTest {
    private val today = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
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

    private suspend fun topIds(service: Service): List<String> {
        val source = TvMazeCatalogSource(FakeTvMazeApi(pages = mapOf(0 to sample)), today)
        return source.fetch(ScanRequest.TvService(service)).map { it.id }
    }

    @Test
    fun `netflix top is by popularity and leaves out ended shows`() = runTest {
        assertEquals(listOf("tv75138", "tv82595"), topIds(Service.NETFLIX)) // 95, 93; Seven Dials (97) has ended
    }

    @Test
    fun `prime video top`() = runTest {
        assertEquals(listOf("tv82707", "tv75046"), topIds(Service.PRIME_VIDEO)) // 100, 82; Kill Jackie (99) has ended
    }

    @Test
    fun `disney plus top keeps source order for equal popularity and rating`() = runTest {
        assertEquals(listOf("tv75096", "tv82549", "tv82550"), topIds(Service.DISNEY_PLUS))
    }

    @Test
    fun `apple tv top leaves out unaired and undated shows`() = runTest {
        // Neuromancer (premieres 2027-01-22) and Pascagoula 73 (no premiere date) are not on top yet.
        assertEquals(listOf("tv80179"), topIds(Service.APPLE_TV_PLUS))
    }

    @Test
    fun `hbo top merges HBO and HBO Max`() = runTest {
        assertEquals(listOf("tv80035", "tv75052", "tv75177", "tv77572"), topIds(Service.HBO)) // 97, 84, 79, 58
    }

    @Test
    fun `hulu top`() = runTest {
        assertEquals(listOf("tv75030", "tv77696"), topIds(Service.HULU)) // 100, 27; Murdaugh (94) has ended
    }

    @Test
    fun `every service in the sample has something on top`() = runTest {
        Service.entries.forEach { assertTrue(it.name, topIds(it).isNotEmpty()) }
    }
}
