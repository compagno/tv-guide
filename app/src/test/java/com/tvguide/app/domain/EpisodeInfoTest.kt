package com.tvguide.app.domain

import com.tvguide.app.domain.episodes.CardBadge
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.episodes.EpisodeLine
import com.tvguide.app.domain.episodes.EpisodeLineKind
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.UpcomingEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class EpisodeInfoResolverTest {
    // 2026-11-05 is a Thursday.
    private val today = LocalDate.of(2026, 11, 5)

    private fun ep(season: Int, number: Int, date: LocalDate?) = Episode(season, number, date)

    @Test
    fun `no episodes means nothing new and nothing upcoming`() {
        assertEquals(EpisodeInfo.NONE, EpisodeInfoResolver.resolve(emptyList(), today))
    }

    @Test
    fun `an episode that aired two days ago is new`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(3, 4, today.minusDays(2))), today)
        assertEquals(EpisodeRef(3, 4), info.newEpisode)
        assertNull(info.upcoming)
    }

    @Test
    fun `an episode airing today counts as new`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(1, 1, today)), today)
        assertEquals(EpisodeRef(1, 1), info.newEpisode)
    }

    @Test
    fun `an episode aired exactly 7 days ago is still new but 8 days ago is not`() {
        assertEquals(
            EpisodeRef(1, 1),
            EpisodeInfoResolver.resolve(listOf(ep(1, 1, today.minusDays(7))), today).newEpisode,
        )
        assertNull(EpisodeInfoResolver.resolve(listOf(ep(1, 1, today.minusDays(8))), today).newEpisode)
    }

    @Test
    fun `with several recent episodes the latest one is the new one`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(3, 2, today.minusDays(6)), ep(3, 4, today.minusDays(1)), ep(3, 3, today.minusDays(3))),
            today,
        )
        assertEquals(EpisodeRef(3, 4), info.newEpisode)
    }

    @Test
    fun `the earliest future episode is the upcoming one`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(3, 8, today.plusDays(20)), ep(3, 7, today.plusDays(9)), ep(3, 9, today.plusDays(30))),
            today,
        )
        assertEquals(UpcomingEpisode(EpisodeRef(3, 7), today.plusDays(9)), info.upcoming)
        assertNull(info.newEpisode)
    }

    @Test
    fun `tomorrow is upcoming`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(2, 1, today.plusDays(1))), today)
        assertEquals(UpcomingEpisode(EpisodeRef(2, 1), today.plusDays(1)), info.upcoming)
    }

    @Test
    fun `a show can have both a new and an upcoming episode`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(3, 6, today.minusDays(2)), ep(3, 7, today.plusDays(5))),
            today,
        )
        assertEquals(EpisodeRef(3, 6), info.newEpisode)
        assertEquals(UpcomingEpisode(EpisodeRef(3, 7), today.plusDays(5)), info.upcoming)
    }

    @Test
    fun `episodes without a date are ignored`() {
        assertEquals(EpisodeInfo.NONE, EpisodeInfoResolver.resolve(listOf(ep(4, 1, null)), today))
    }

    @Test
    fun `an episode aired 8 days ago is recent not new`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(2, 3, today.minusDays(8))), today)
        assertNull(info.newEpisode)
        assertEquals(EpisodeRef(2, 3), info.recentEpisode)
    }

    @Test
    fun `an episode aired 30 days ago is still recent but 31 days ago is nothing`() {
        assertEquals(
            EpisodeRef(2, 3),
            EpisodeInfoResolver.resolve(listOf(ep(2, 3, today.minusDays(30))), today).recentEpisode,
        )
        assertEquals(EpisodeInfo.NONE.copy(latestAiredDate = today.minusDays(31)), EpisodeInfoResolver.resolve(listOf(ep(2, 3, today.minusDays(31))), today))
    }

    @Test
    fun `a new episode excludes a recent one`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(1, 1, today.minusDays(20)), ep(1, 2, today.minusDays(3))),
            today,
        )
        assertEquals(EpisodeRef(1, 2), info.newEpisode)
        assertNull(info.recentEpisode)
    }

    @Test
    fun `with several recent episodes the latest is the recent one`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(1, 1, today.minusDays(28)), ep(1, 2, today.minusDays(12))),
            today,
        )
        assertEquals(EpisodeRef(1, 2), info.recentEpisode)
    }

    @Test
    fun `recent and upcoming can both be set`() {
        val info = EpisodeInfoResolver.resolve(
            listOf(ep(1, 2, today.minusDays(15)), ep(1, 3, today.plusDays(6))),
            today,
        )
        assertEquals(EpisodeRef(1, 2), info.recentEpisode)
        assertEquals(UpcomingEpisode(EpisodeRef(1, 3), today.plusDays(6)), info.upcoming)
    }

    @Test
    fun `old episodes alone give nothing`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(1, 1, today.minusYears(2))), today)
        assertEquals(EpisodeInfo.NONE.copy(latestAiredDate = today.minusYears(2)), info)
    }

    @Test
    fun `input order does not matter`() {
        val episodes = listOf(ep(3, 7, today.plusDays(9)), ep(3, 5, today.minusDays(1)), ep(3, 6, today.minusDays(4)))
        assertEquals(
            EpisodeInfoResolver.resolve(episodes, today),
            EpisodeInfoResolver.resolve(episodes.reversed(), today),
        )
    }

    @Test
    fun `two episodes on the same day pick the higher episode number as the latest`() {
        val info = EpisodeInfoResolver.resolve(listOf(ep(1, 1, today), ep(1, 2, today)), today)
        assertEquals(EpisodeRef(1, 2), info.newEpisode)
    }

    @Test
    fun `the latest aired date is kept even when it is too old to be new or recent`() {
        val episodes = listOf(ep(1, 1, today.minusDays(400)), ep(1, 2, today.minusDays(200)), ep(1, 3, today.plusDays(3)))
        assertEquals(today.minusDays(200), EpisodeInfoResolver.resolve(episodes, today).latestAiredDate)
    }

    @Test
    fun `no aired episode means no latest aired date`() {
        val episodes = listOf(ep(1, 1, today.plusDays(3)), ep(1, 2, null))
        assertNull(EpisodeInfoResolver.resolve(episodes, today).latestAiredDate)
    }
}

class EpisodeInfoFormatterTest {
    @Test
    fun `badge is short season and episode`() {
        assertEquals("S3 E4", EpisodeInfoFormatter.badge(EpisodeRef(3, 4)))
    }

    @Test
    fun `new episode gives an amber NEW badge with the short label`() {
        assertEquals(
            CardBadge(EpisodeLineKind.NEW, "NEW S3 E4"),
            EpisodeInfoFormatter.cardBadge(EpisodeInfo(EpisodeRef(3, 4), null)),
        )
    }

    @Test
    fun `a watched new episode gives a NEW badge marked watched`() {
        assertEquals(
            CardBadge(EpisodeLineKind.NEW, "NEW S3 E4", watched = true),
            EpisodeInfoFormatter.cardBadge(EpisodeInfo(EpisodeRef(3, 4), null), newEpisodeWatched = true),
        )
    }

    @Test
    fun `the watched flag does not change a RECENT badge`() {
        assertEquals(
            CardBadge(EpisodeLineKind.RECENT, "RECENT S3 E12"),
            EpisodeInfoFormatter.cardBadge(EpisodeInfo(null, null, recentEpisode = EpisodeRef(3, 12)), newEpisodeWatched = true),
        )
    }

    @Test
    fun `only the NEW line is marked watched`() {
        val info = EpisodeInfo(EpisodeRef(3, 4), UpcomingEpisode(EpisodeRef(3, 5), LocalDate.of(2026, 11, 14)))
        val lines = EpisodeInfoFormatter.lines(info, newEpisodeWatched = true)
        assertEquals(listOf(true, false), lines.map { it.watched })
    }

    @Test
    fun `a watched NEW line ends with - watched and other lines do not`() {
        val info = EpisodeInfo(EpisodeRef(2, 3), UpcomingEpisode(EpisodeRef(2, 4), LocalDate.of(2026, 11, 14)))
        val texts = EpisodeInfoFormatter.lines(info, newEpisodeWatched = true).map { it.text }
        assertEquals(listOf("New episode: Season 2, Episode 3 - watched", "Coming soon: Sat 14 Nov – Season 2, Episode 4"), texts)
    }

    @Test
    fun `lines are not marked watched by default`() {
        assertEquals(listOf(false), EpisodeInfoFormatter.lines(EpisodeInfo(EpisodeRef(3, 4), null)).map { it.watched })
    }

    @Test
    fun `recent episode gives a grey RECENT badge with the short label`() {
        assertEquals(
            CardBadge(EpisodeLineKind.RECENT, "RECENT S3 E12"),
            EpisodeInfoFormatter.cardBadge(EpisodeInfo(null, null, recentEpisode = EpisodeRef(3, 12))),
        )
    }

    @Test
    fun `an upcoming episode alone gives no badge`() {
        val info = EpisodeInfo(null, UpcomingEpisode(EpisodeRef(3, 7), LocalDate.of(2026, 11, 14)))
        assertNull(EpisodeInfoFormatter.cardBadge(info))
    }

    @Test
    fun `no information gives no badge`() {
        assertNull(EpisodeInfoFormatter.cardBadge(EpisodeInfo.NONE))
    }

    @Test
    fun `badge follows the age of the latest episode at every boundary`() {
        val today = LocalDate.of(2026, 11, 5)
        fun badgeFor(daysAgo: Long) = EpisodeInfoFormatter.cardBadge(
            EpisodeInfoResolver.resolve(listOf(Episode(3, 4, today.minusDays(daysAgo))), today),
        )?.label
        assertEquals("NEW S3 E4", badgeFor(7))
        assertEquals("RECENT S3 E4", badgeFor(8))
        assertEquals("RECENT S3 E4", badgeFor(30))
        assertNull(badgeFor(31))
    }

    @Test
    fun `new episode line spells out season and episode`() {
        val lines = EpisodeInfoFormatter.lines(EpisodeInfo(EpisodeRef(1, 1), null))
        assertEquals(listOf(EpisodeLine(EpisodeLineKind.NEW, "New episode: Season 1, Episode 1")), lines)
    }

    @Test
    fun `upcoming line shows weekday day and month`() {
        val upcoming = UpcomingEpisode(EpisodeRef(3, 7), LocalDate.of(2026, 11, 14)) // a Saturday
        val lines = EpisodeInfoFormatter.lines(EpisodeInfo(null, upcoming))
        assertEquals(
            listOf(EpisodeLine(EpisodeLineKind.UPCOMING, "Coming soon: Sat 14 Nov – Season 3, Episode 7")),
            lines,
        )
    }

    @Test
    fun `new comes before upcoming when both exist`() {
        val info = EpisodeInfo(EpisodeRef(3, 6), UpcomingEpisode(EpisodeRef(3, 7), LocalDate.of(2026, 11, 14)))
        assertEquals(listOf(EpisodeLineKind.NEW, EpisodeLineKind.UPCOMING), EpisodeInfoFormatter.lines(info).map { it.kind })
    }

    @Test
    fun `recent episode line spells out season and episode`() {
        val lines = EpisodeInfoFormatter.lines(EpisodeInfo(null, null, recentEpisode = EpisodeRef(2, 5)))
        assertEquals(listOf(EpisodeLine(EpisodeLineKind.RECENT, "Recent episode: Season 2, Episode 5")), lines)
    }

    @Test
    fun `recent comes before upcoming`() {
        val info = EpisodeInfo(null, UpcomingEpisode(EpisodeRef(2, 6), LocalDate.of(2026, 11, 14)), EpisodeRef(2, 5))
        assertEquals(listOf(EpisodeLineKind.RECENT, EpisodeLineKind.UPCOMING), EpisodeInfoFormatter.lines(info).map { it.kind })
    }

    @Test
    fun `nothing known gives one muted line`() {
        assertEquals(
            listOf(EpisodeLine(EpisodeLineKind.NONE, "No new or upcoming episodes known")),
            EpisodeInfoFormatter.lines(EpisodeInfo.NONE),
        )
    }
}
