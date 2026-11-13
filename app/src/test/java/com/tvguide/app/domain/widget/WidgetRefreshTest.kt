package com.tvguide.app.domain.widget

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** When the widget is redrawn because Liked or the watched marks changed, and when the daily refresh runs. */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetRefreshTest {
    private class CountingUpdater(private var failuresLeft: Int = 0) : WidgetUpdater {
        var updates = 0
        override suspend fun updateAll() {
            if (failuresLeft > 0) {
                failuresLeft--
                throw IllegalStateException("widget could not be drawn")
            }
            updates++
        }
    }

    private val taste = TasteRepository(InMemoryTasteStore(), MutableClock(Instant.parse("2026-11-13T10:00:00Z")))
    private val watched = InMemoryWatchedEpisodes()
    private var updater = CountingUpdater()
    private val show = title("tt1")
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val network = FakeNetwork(onWifi = true)
    private val detailsStore = InMemoryTitleDetailsStore()
    private val episodeSource = FakeEpisodeSource(mapOf("tt1" to listOf(Episode(1, 1, LocalDate.of(2026, 11, 12)))), failingIds = setOf("tt9"))
    private val saver = LikedEpisodesSaver(taste, episodeSource, detailsStore, clock, network)

    // runCurrent (not advanceUntilIdle): advanceUntilIdle ignores coroutines of backgroundScope and would never start the watcher.
    private fun TestScope.startWatching() {
        backgroundScope.launch { WidgetRefreshWatcher(taste, watched, updater, saver).run() }
        runCurrent()
    }

    @Test
    fun `starting to watch does not redraw by itself`() = runTest {
        startWatching()
        assertEquals(0, updater.updates)
    }

    @Test
    fun `liking a title redraws once`() = runTest {
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `removing a like redraws`() = runTest {
        taste.toggleLike(show)
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `disliking a neutral title does not redraw`() = runTest {
        startWatching()
        taste.toggleDislike(show)
        runCurrent()
        assertEquals(0, updater.updates)
    }

    @Test
    fun `disliking a liked title redraws because it leaves the widget`() = runTest {
        taste.toggleLike(show)
        startWatching()
        taste.toggleDislike(show)
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `marking an episode watched redraws`() = runTest {
        startWatching()
        watched.mark("tt1", EpisodeRef(1, 2))
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `marking the same episode again does not redraw`() = runTest {
        watched.mark("tt1", EpisodeRef(1, 2))
        startWatching()
        watched.mark("tt1", EpisodeRef(1, 2))
        runCurrent()
        assertEquals(0, updater.updates)
    }

    @Test
    fun `removing a mark redraws`() = runTest {
        watched.mark("tt1", EpisodeRef(1, 2))
        startWatching()
        watched.unmark("tt1")
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `a failing redraw does not stop the watching`() = runTest {
        updater = CountingUpdater(failuresLeft = 1)
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(1, updater.updates) // the first redraw failed, the second one worked
    }

    @Test
    fun `a newly liked show gets its episodes saved before the redraw`() = runTest {
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertNotNull(detailsStore.load("tt1"))
        assertEquals(listOf("tt1"), episodeSource.asked)
    }

    @Test
    fun `only the newly added ids are fetched, not the whole list`() = runTest {
        val other = title("tt2")
        taste.toggleLike(other)
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(listOf("tt1"), episodeSource.asked)
        assertNull(detailsStore.load("tt2"))
    }

    @Test
    fun `removing a like fetches nothing`() = runTest {
        taste.toggleLike(show)
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(emptyList<String>(), episodeSource.asked)
    }

    @Test
    fun `a newly liked show off Wi-Fi is not fetched but the widget is still redrawn`() = runTest {
        network.onWifi = false
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        assertEquals(emptyList<String>(), episodeSource.asked)
        assertEquals(1, updater.updates)
    }

    @Test
    fun `a failing fetch of a newly liked show is ignored and the widget is redrawn`() = runTest {
        val failing = title("tt9")
        startWatching()
        taste.toggleLike(failing)
        runCurrent()
        assertEquals(1, updater.updates)
    }

    @Test
    fun `daily refresh waits until the next local midnight`() {
        val at2330 = Instant.parse("2026-11-13T23:30:00Z")
        assertEquals(Duration.ofMinutes(30), WidgetRefreshSchedule.delayUntilNextRefresh(at2330, ZoneId.of("UTC")))
    }

    @Test
    fun `daily refresh uses the local zone not UTC`() {
        // 23:30 UTC is 00:30 the next day in Berlin (+1 in winter), so 23.5 hours remain.
        val at2330Utc = Instant.parse("2026-11-13T23:30:00Z")
        assertEquals(
            Duration.ofMinutes(23 * 60 + 30),
            WidgetRefreshSchedule.delayUntilNextRefresh(at2330Utc, ZoneId.of("Europe/Berlin")),
        )
    }

    @Test
    fun `exactly at midnight the next refresh is a full day away`() {
        val midnight = Instant.parse("2026-11-13T00:00:00Z")
        assertEquals(Duration.ofHours(24), WidgetRefreshSchedule.delayUntilNextRefresh(midnight, ZoneId.of("UTC")))
    }

    @Test
    fun `on the spring clock change day the wait is the real 23 hours`() {
        // London moves to summer time on 2026-03-29, so that local day is only 23 hours long.
        val startOfDay = Instant.parse("2026-03-29T00:00:00Z")
        assertEquals(Duration.ofHours(23), WidgetRefreshSchedule.delayUntilNextRefresh(startOfDay, ZoneId.of("Europe/London")))
    }
}
