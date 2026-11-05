package com.tvguide.app.domain

import com.tvguide.app.domain.hero.HeroSelector
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroSelectorTest {
    private val severance = title("tv1", "Severance", service = Service.APPLE_TV_PLUS)
    private val silo = title("tv2", "Silo", service = Service.APPLE_TV_PLUS)
    private val bear = title("tv3", "The Bear", service = Service.HULU)
    private val got = title("tv4", "Game of Thrones", service = Service.HBO)
    private val stranger = title("tv5", "Stranger Things", service = Service.NETFLIX)
    private val dark = title("tv6", "Dark", service = Service.NETFLIX)

    private val newEp = EpisodeRef(3, 4)

    private fun select(
        top: List<com.tvguide.app.domain.model.Title> = emptyList(),
        favourites: List<com.tvguide.app.domain.model.Title> = emptyList(),
        newEpisodes: Map<String, EpisodeRef> = emptyMap(),
        filters: Filters = Filters.NONE,
    ) = HeroSelector.select(top, favourites, newEpisodes, filters)

    @Test
    fun `nothing available gives an empty hero`() {
        assertTrue(select().isEmpty())
    }

    @Test
    fun `with no new episodes the hero shows the top titles`() {
        val hero = select(top = listOf(got, stranger, dark, bear))
        assertEquals(listOf("Game of Thrones", "Stranger Things", "Dark"), hero.map { it.title.name })
        hero.forEach { assertNull(it.newEpisode) }
    }

    @Test
    fun `favourites with a new episode come first and carry the episode`() {
        val hero = select(
            top = listOf(got, stranger),
            favourites = listOf(severance),
            newEpisodes = mapOf("tv1" to newEp),
        )
        assertEquals(listOf("Severance", "Game of Thrones", "Stranger Things"), hero.map { it.title.name })
        assertEquals(newEp, hero.first().newEpisode)
    }

    @Test
    fun `a favourite without a new episode is not promoted`() {
        val hero = select(top = listOf(got), favourites = listOf(severance), newEpisodes = emptyMap())
        assertEquals(listOf("Game of Thrones"), hero.map { it.title.name })
    }

    @Test
    fun `a favourite with a new episode that is also in top appears once and keeps its episode`() {
        val hero = select(
            top = listOf(severance, got),
            favourites = listOf(severance),
            newEpisodes = mapOf("tv1" to newEp),
        )
        assertEquals(listOf("Severance", "Game of Thrones"), hero.map { it.title.name })
        assertEquals(newEp, hero.first().newEpisode)
    }

    @Test
    fun `a favourite with a new episode is dropped when the filters exclude it`() {
        val hero = select(
            top = listOf(bear),
            favourites = listOf(severance),
            newEpisodes = mapOf("tv1" to newEp),
            filters = Filters(services = setOf(Service.HULU)),
        )
        assertEquals(listOf("The Bear"), hero.map { it.title.name })
    }

    @Test
    fun `never more than three slides even with many new episodes`() {
        val hero = select(
            top = listOf(got),
            favourites = listOf(severance, silo, bear, stranger),
            newEpisodes = mapOf(
                "tv1" to newEp, "tv2" to newEp, "tv3" to newEp, "tv5" to newEp,
            ),
        )
        assertEquals(HeroSelector.MAX_ITEMS, hero.size)
        assertEquals(listOf("Severance", "Silo", "The Bear"), hero.map { it.title.name })
    }

    @Test
    fun `fewer titles than slots gives fewer slides`() {
        assertEquals(1, select(top = listOf(got)).size)
    }

    @Test
    fun `favourites with new episodes keep the favourites order`() {
        val hero = select(
            favourites = listOf(silo, severance),
            newEpisodes = mapOf("tv1" to newEp, "tv2" to EpisodeRef(1, 2)),
        )
        assertEquals(listOf("Silo", "Severance"), hero.map { it.title.name })
        assertEquals(EpisodeRef(1, 2), hero.first().newEpisode)
    }
}
