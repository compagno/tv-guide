package com.tvguide.app.domain

import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NewEpisodeJobResult
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class NewEpisodeJobTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 5)
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val notified = object : NotifiedEpisodes {
        val keys = mutableSetOf<String>()
        override suspend fun contains(key: String) = key in keys
        override suspend fun add(key: String) { keys += key }
    }
    private val episodes = FakeEpisodeSource(mapOf("tv1" to listOf(Episode(3, 4, today))))
    private val network = FakeNetwork(onWifi = true)
    private val job = NewEpisodeJob(NewEpisodeChecker(taste, episodes, notified, clock), network)

    @Test
    fun `not on wifi skips the run without looking at episodes`() = runTest {
        taste.toggleLike(title("tv1", "Silo"))
        network.onWifi = false
        val shown = mutableListOf<String>()

        val result = job.run { shown += it.title.name; true }

        assertEquals(NewEpisodeJobResult.SKIPPED_NOT_ON_WIFI, result)
        assertTrue(episodes.asked.isEmpty())
        assertTrue(shown.isEmpty())
    }

    @Test
    fun `on wifi alerts are shown and remembered`() = runTest {
        taste.toggleLike(title("tv1", "Silo"))
        val shown = mutableListOf<String>()

        val result = job.run { shown += it.title.name; true }

        assertEquals(NewEpisodeJobResult.DONE, result)
        assertEquals(listOf("Silo"), shown)
        assertEquals(setOf("tv1:S3E4"), notified.keys)
    }

    @Test
    fun `an alert that could not be shown is not remembered and comes back next run`() = runTest {
        taste.toggleLike(title("tv1", "Silo"))
        job.run { false } // e.g. notification permission missing
        assertTrue(notified.keys.isEmpty())

        val shownLater = mutableListOf<String>()
        job.run { shownLater += it.title.name; true }
        assertEquals(listOf("Silo"), shownLater)
    }

    @Test
    fun `a skipped run does not mark anything so the next wifi run still alerts`() = runTest {
        taste.toggleLike(title("tv1", "Silo"))
        network.onWifi = false
        job.run { true }
        network.onWifi = true
        val shown = mutableListOf<String>()
        job.run { shown += it.title.name; true }
        assertEquals(listOf("Silo"), shown)
    }
}
