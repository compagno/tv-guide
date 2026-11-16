package com.tvguide.app.domain

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NewEpisodeJobResult
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryPendingAlerts
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The new-episode job in two steps: `collect` (any time, Wi-Fi rule) holds new episodes as pending, `deliver` (at the
 * notification time, no network) shows ONE grouped notification and marks only what was really shown.
 */
class NewEpisodeJobTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 5)
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val notified = object : NotifiedEpisodes {
        val keys = mutableSetOf<String>()
        override suspend fun contains(key: String) = key in keys
        override suspend fun add(key: String) {
            yield() // a real store suspends here, so a cancellation can hit between two marks
            keys += key
        }
    }
    private val pending = InMemoryPendingAlerts()
    private val episodes = FakeEpisodeSource(
        mapOf("tv1" to listOf(Episode(3, 4, today)), "tv2" to listOf(Episode(2, 1, today))),
    )
    private val network = FakeNetwork(onWifi = true)
    private val job = NewEpisodeJob(NewEpisodeChecker(taste, episodes, notified, clock), network, pending, taste)

    private val silo = title("tv1", "Silo")
    private val andor = title("tv2", "Andor")

    /** Delivers and records the show names of every group the job handed over. */
    private suspend fun deliverAll(groups: MutableList<List<String>>, answer: Boolean = true) =
        job.deliver { alerts -> groups += alerts.map { it.title.name }; answer }

    @Test
    fun `collect off wifi skips without looking at episodes or holding anything`() = runTest {
        taste.toggleLike(silo)
        network.onWifi = false

        val result = job.collect()

        assertEquals(NewEpisodeJobResult.SKIPPED_NOT_ON_WIFI, result)
        assertTrue(episodes.asked.isEmpty())
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun `collect holds the new episode but marks nothing as notified`() = runTest {
        taste.toggleLike(silo)

        val result = job.collect()

        assertEquals(NewEpisodeJobResult.DONE, result)
        assertEquals(listOf("Silo" to EpisodeRef(3, 4)), pending.all().map { it.title.name to it.episode })
        assertTrue(notified.keys.isEmpty())
    }

    @Test
    fun `collecting twice does not hold the same episode twice`() = runTest {
        taste.toggleLike(silo)
        job.collect()
        job.collect()
        assertEquals(1, pending.all().size)
    }

    @Test
    fun `collect does not hold an episode that was already announced`() = runTest {
        taste.toggleLike(silo)
        notified.add("tv1:S3E4")
        job.collect()
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun `deliver gives all pending episodes in ONE group and remembers them`() = runTest {
        taste.toggleLike(silo)
        taste.toggleLike(andor)
        job.collect()
        val groups = mutableListOf<List<String>>()

        val shownCount = deliverAll(groups)

        assertEquals(1, groups.size)
        assertEquals(setOf("Silo", "Andor"), groups.single().toSet())
        assertEquals(2, shownCount)
        assertEquals(setOf("tv1:S3E4", "tv2:S2E1"), notified.keys)
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun `deliver with nothing pending shows nothing`() = runTest {
        val groups = mutableListOf<List<String>>()
        assertEquals(0, deliverAll(groups))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `deliver works off wifi because it needs no network`() = runTest {
        taste.toggleLike(silo)
        job.collect()
        network.onWifi = false
        val groups = mutableListOf<List<String>>()

        assertEquals(1, deliverAll(groups))
    }

    @Test
    fun `a group that could not be shown is cleared from pending, not announced, and found again by the next collect`() = runTest {
        taste.toggleLike(silo)
        job.collect()
        val groups = mutableListOf<List<String>>()

        assertEquals(0, deliverAll(groups, answer = false)) // e.g. notification permission missing
        assertTrue(notified.keys.isEmpty())
        assertTrue("pending must not keep growing", pending.all().isEmpty())

        job.collect() // the episode is not marked as notified, so it is found again
        assertEquals(1, deliverAll(groups))
        assertEquals(listOf(listOf("Silo"), listOf("Silo")), groups)
    }

    @Test
    fun `a notification that was shown is marked and cleared even if the work is cancelled right then`() = runTest {
        taste.toggleLike(silo)
        job.collect()
        lateinit var work: kotlinx.coroutines.Job
        work = launch { job.deliver { work.cancel(); true } } // cancelled while the notification is being shown

        work.join()

        assertEquals(setOf("tv1:S3E4"), notified.keys)
        assertTrue(pending.all().isEmpty())
        val again = mutableListOf<List<String>>()
        assertEquals(0, deliverAll(again)) // so the next alert cannot announce it a second time
    }

    @Test
    fun `an episode found after the alert waits for the next alert and is not sent early`() = runTest {
        taste.toggleLike(silo)
        job.collect()
        val firstAlert = mutableListOf<List<String>>()
        deliverAll(firstAlert)

        taste.toggleLike(andor) // its episode is found only after today's alert time
        job.collect()
        val nextAlert = mutableListOf<List<String>>()
        deliverAll(nextAlert)

        assertEquals(listOf(listOf("Silo")), firstAlert)
        assertEquals(listOf(listOf("Andor")), nextAlert) // Silo is not announced a second time
    }

    @Test
    fun `a show that is no longer liked at alert time is not announced`() = runTest {
        taste.toggleLike(silo)
        taste.toggleLike(andor)
        job.collect()
        taste.toggleLike(silo) // un-like between the check and the alert
        val groups = mutableListOf<List<String>>()

        deliverAll(groups)

        assertEquals(listOf(listOf("Andor")), groups)
        assertTrue(pending.all().isEmpty()) // the dropped alert is forgotten, not kept forever
        assertTrue("tv1:S3E4" !in notified.keys) // never announced
    }

    @Test
    fun `collect with no liked shows holds nothing`() = runTest {
        assertEquals(NewEpisodeJobResult.DONE, job.collect())
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun `when the group cannot be shown, only the still-liked show is found again`() = runTest {
        taste.toggleLike(silo)
        taste.toggleLike(andor)
        job.collect()
        taste.toggleLike(silo)
        val groups = mutableListOf<List<String>>()

        assertEquals(0, deliverAll(groups, answer = false))

        assertTrue(pending.all().isEmpty()) // both are gone: the dropped one for good, the unshown one is re-found later
        assertTrue(notified.keys.isEmpty())
        job.collect()
        assertEquals(listOf("Andor"), pending.all().map { it.title.name }) // only the still-liked show comes back
    }
}
