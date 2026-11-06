package com.tvguide.app.domain.detail

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** "Last aired" and "Coming soon" tiles. Dates are written out so the expected values are not computed by the code. */
class EpisodeTilesTest {
    private val today = LocalDate.of(2026, 11, 5)

    private fun episode(season: Int, number: Int, date: String?, name: String? = null) =
        Episode(season, number, date?.let { LocalDate.parse(it) }, name)

    @Test
    fun `last aired is the latest episode on or before today with its name and date`() {
        val tiles = EpisodeTiles.from(
            listOf(
                episode(1, 1, "2026-10-01", "Pilot"),
                episode(1, 2, "2026-11-02", "Cold Open"),
                episode(1, 3, "2026-11-12", "Fault Lines"),
            ),
            today,
        )

        assertEquals(AiredEpisodeTile(EpisodeRef(1, 2), "Cold Open", LocalDate.of(2026, 11, 2), EpisodeFreshness.NEW), tiles.lastAired)
        assertEquals(UpcomingEpisodeTile(EpisodeRef(1, 3), "Fault Lines", LocalDate.of(2026, 11, 12)), tiles.next)
    }

    @Test
    fun `coming soon is the earliest future episode and undated ones are ignored`() {
        val tiles = EpisodeTiles.from(
            listOf(
                episode(2, 3, "2026-12-01"),
                episode(2, 1, "2026-11-06"),
                episode(2, 2, null),
                episode(1, 8, "2026-06-01"),
            ),
            today,
        )

        assertEquals(EpisodeRef(2, 1), tiles.next?.ref)
        assertEquals(LocalDate.of(2026, 11, 6), tiles.next?.date)
        assertEquals(EpisodeRef(1, 8), tiles.lastAired?.ref)
    }

    @Test
    fun `an episode airing today counts as aired`() {
        val tiles = EpisodeTiles.from(listOf(episode(1, 1, "2026-11-05")), today)
        assertEquals(EpisodeRef(1, 1), tiles.lastAired?.ref)
        assertEquals(EpisodeFreshness.NEW, tiles.lastAired?.freshness)
        assertNull(tiles.next)
    }

    @Test
    fun `freshness is NEW up to 7 days, RECENT up to 30 days, then OLD`() {
        fun freshnessOf(date: String) = EpisodeTiles.from(listOf(episode(1, 1, date)), today).lastAired?.freshness

        assertEquals(EpisodeFreshness.NEW, freshnessOf("2026-10-29")) // 7 days ago
        assertEquals(EpisodeFreshness.RECENT, freshnessOf("2026-10-28")) // 8 days ago
        assertEquals(EpisodeFreshness.RECENT, freshnessOf("2026-10-06")) // 30 days ago
        assertEquals(EpisodeFreshness.OLD, freshnessOf("2026-10-05")) // 31 days ago
    }

    @Test
    fun `a show with only future episodes has no last aired tile`() {
        val tiles = EpisodeTiles.from(listOf(episode(1, 1, "2027-01-10")), today)
        assertNull(tiles.lastAired)
        assertEquals(EpisodeRef(1, 1), tiles.next?.ref)
    }

    @Test
    fun `no episodes or no dates give no tiles`() {
        assertEquals(EpisodeTiles(null, null), EpisodeTiles.from(emptyList(), today))
        assertEquals(EpisodeTiles(null, null), EpisodeTiles.from(listOf(episode(1, 1, null)), today))
    }

    @Test
    fun `list order does not matter and same-day episodes pick the highest and lowest number`() {
        val tiles = EpisodeTiles.from(
            listOf(
                episode(3, 2, "2026-11-01"),
                episode(3, 1, "2026-11-01"),
                episode(4, 2, "2026-11-20"),
                episode(4, 1, "2026-11-20"),
            ),
            today,
        )
        assertEquals(EpisodeRef(3, 2), tiles.lastAired?.ref) // binge drop: the last one of the day
        assertEquals(EpisodeRef(4, 1), tiles.next?.ref) // the first one of the day
    }

    @Test
    fun `a missing episode name stays null`() {
        val tiles = EpisodeTiles.from(listOf(episode(1, 1, "2026-11-01")), today)
        assertNull(tiles.lastAired?.name)
    }
}
