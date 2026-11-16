package com.tvguide.app.domain.widget

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Widget bug, second cause: saving the episodes of a newly liked show (a network call) used to block the watcher, so an
 * un-like or un-mark made while that call was slow was not redrawn until it finished.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetRefreshSlowSaveTest {
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watched = InMemoryWatchedEpisodes()
    private val show = title("tt1")
    private val slowNetwork = CompletableDeferred<List<Episode>>()
    private val slowSource = object : EpisodeSource {
        override suspend fun episodes(title: Title): List<Episode> = slowNetwork.await()
    }
    private val updater = object : WidgetUpdater {
        var updates = 0
        override suspend fun updateAll() {
            updates++
        }
    }
    private val detailsStore = InMemoryTitleDetailsStore()
    private val saver = LikedEpisodesSaver(taste, slowSource, detailsStore, FakeNetwork(onWifi = true))

    private fun TestScope.startWatching() {
        backgroundScope.launch { WidgetRefreshWatcher(taste, watched, updater, saver).run() }
        runCurrent()
    }

    @Test
    fun `an un-like made while the episodes of the liked show are still loading is redrawn at once`() = runTest {
        startWatching()
        taste.toggleLike(show) // starts the slow episode download
        runCurrent()
        val before = updater.updates

        taste.toggleLike(show) // un-like before the download finished
        runCurrent()

        assertTrue("the un-like was not drawn while the download was stuck", updater.updates > before)
    }

    @Test
    fun `a watched mark removed while an episode download is stuck is redrawn at once`() = runTest {
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        watched.mark("tt1", com.tvguide.app.domain.model.EpisodeRef(1, 1))
        runCurrent()
        val before = updater.updates

        watched.unmark("tt1")
        runCurrent()

        assertTrue("the removed mark was not drawn while the download was stuck", updater.updates > before)
    }

    @Test
    fun `un-like then like again while a save is running keeps the watcher alive and ends with the show saved and drawn`() = runTest {
        startWatching()
        taste.toggleLike(show)
        runCurrent()
        taste.toggleLike(show) // un-like
        runCurrent()
        taste.toggleLike(show) // like again: a second save starts while the first one is still stuck
        runCurrent()
        val before = updater.updates

        slowNetwork.complete(listOf(Episode(1, 1, java.time.LocalDate.of(2026, 11, 12))))
        runCurrent()

        assertTrue("the episodes were saved after the downloads finished", detailsStore.load("tt1") != null)
        assertTrue("the show was drawn once its episodes were saved", updater.updates > before)
        taste.toggleLike(show) // the watcher still reacts afterwards
        runCurrent()
        assertTrue(updater.updates > before + 1)
    }
}
