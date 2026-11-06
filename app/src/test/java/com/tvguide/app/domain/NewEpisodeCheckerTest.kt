package com.tvguide.app.domain

import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class NewEpisodeCheckerTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 5)
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val notified = object : NotifiedEpisodes {
        val keys = mutableSetOf<String>()
        override suspend fun contains(key: String) = key in keys
        override suspend fun add(key: String) { keys += key }
    }
    private val silo = title("tv1", "Silo")
    private val bear = title("tv2", "The Bear")

    private fun checker(episodes: FakeEpisodeSource) = NewEpisodeChecker(taste, episodes, notified, clock)

    @Test
    fun `a liked show with a new episode produces an alert`() = runTest {
        taste.toggleLike(silo)
        val alerts = checker(FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today.minusDays(1)))))).findNewAlerts()
        assertEquals(listOf(EpisodeRef(3, 4)), alerts.map { it.episode })
        assertEquals("Silo", alerts.single().title.name)
    }

    @Test
    fun `the same episode is announced only once`() = runTest {
        taste.toggleLike(silo)
        val checker = checker(FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today)))))
        val first = checker.findNewAlerts()
        assertEquals(1, first.size)
        checker.markNotified(first.single())
        assertTrue(checker.findNewAlerts().isEmpty())
    }

    @Test
    fun `an alert that was not marked as shown is offered again`() = runTest {
        taste.toggleLike(silo)
        val checker = checker(FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today)))))
        checker.findNewAlerts() // e.g. the notification permission was missing, nothing was shown
        assertEquals(1, checker.findNewAlerts().size)
    }

    @Test
    fun `a later episode is announced again`() = runTest {
        taste.toggleLike(silo)
        val first = checker(FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today))))).run {
            findNewAlerts().also { alerts -> alerts.forEach { markNotified(it) } }
        }
        assertEquals(1, first.size)
        val next = checker(FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 5, today))))).findNewAlerts()
        assertEquals(listOf(EpisodeRef(3, 5)), next.map { it.episode })
    }

    @Test
    fun `recent or upcoming episodes do not alert`() = runTest {
        taste.toggleLike(silo)
        val episodes = listOf(Episode(3, 3, today.minusDays(12)), Episode(3, 4, today.plusDays(3)))
        assertTrue(checker(FakeEpisodeSource(mapOf("tv1" to episodes))).findNewAlerts().isEmpty())
    }

    @Test
    fun `a failing lookup does not stop alerts for other liked shows`() = runTest {
        taste.toggleLike(silo)
        taste.toggleLike(bear)
        val episodes = FakeEpisodeSource(
            episodesById = mapOf("tv2" to listOf(Episode(1, 1, today))),
            failingIds = setOf("tv1"),
        )
        assertEquals(listOf("The Bear"), checker(episodes).findNewAlerts().map { it.title.name })
    }

    @Test
    fun `movies and non liked shows never alert`() = runTest {
        taste.toggleLike(title("tt1", "Coraline", kind = TitleKind.MOVIE))
        val episodes = FakeEpisodeSource(mapOf("tt1" to listOf(Episode(1, 1, today)), "tv1" to listOf(Episode(1, 1, today))))
        assertTrue(checker(episodes).findNewAlerts().isEmpty())
    }
}
