package com.tvguide.app.domain

import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryFavouritesStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Owner rule: only Favourites get new-episode alerts, Watch later never does.
 * These tests are red for now because they use the not yet written WatchLaterRepository. Once it exists they
 * guard the rule: the behaviour test below and the wiring test that the alert path only knows Favourites.
 */
class WatchLaterNoAlertsTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val favourites = FavouritesRepository(InMemoryFavouritesStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val favouriteShow = title("tt1", "Favourite show")
    private val laterShow = title("tt2", "Later show")
    private val bothShow = title("tt3", "Both")

    private val newEpisode = listOf(Episode(1, 1, LocalDate.of(2026, 11, 3)))

    private class NothingNotifiedYet : NotifiedEpisodes {
        private val keys = mutableSetOf<String>()
        override suspend fun contains(key: String) = key in keys
        override suspend fun add(key: String) {
            keys += key
        }
    }

    @Test
    fun `only favourites are alerted even when other shows are on Watch later`() = runTest {
        favourites.toggle(favouriteShow)
        favourites.toggle(bothShow)
        watchLater.toggle(laterShow)
        watchLater.toggle(bothShow)
        val episodes = FakeEpisodeSource(mapOf("tt1" to newEpisode, "tt2" to newEpisode, "tt3" to newEpisode))
        val checker = NewEpisodeChecker(favourites, episodes, NothingNotifiedYet(), clock)

        val alerted = checker.findNewAlerts().map { it.title.id }

        assertEquals(listOf("tt1", "tt3"), alerted.sorted())
        assertFalse("Watch later shows are not even looked up", "tt2" in episodes.asked)
    }

    @Test
    fun `a show only on Watch later gives no alert`() = runTest {
        watchLater.toggle(laterShow)
        val checker = NewEpisodeChecker(favourites, FakeEpisodeSource(mapOf("tt2" to newEpisode)), NothingNotifiedYet(), clock)

        assertEquals(emptyList<Any>(), checker.findNewAlerts())
        assertEquals(1, watchLater.observe(TitleKind.TV).first().size)
    }

    // ---- wiring: the notification path can only reach Favourites ----

    @Test
    fun `the checker and the job are built without any Watch later dependency`() {
        val checkerTypes = NewEpisodeChecker::class.java.declaredConstructors.flatMap { it.parameterTypes.toList() }
        val jobTypes = com.tvguide.app.domain.notify.NewEpisodeJob::class.java.declaredConstructors.flatMap { it.parameterTypes.toList() }

        assertTrue(FavouritesRepository::class.java in checkerTypes)
        assertFalse(WatchLaterRepository::class.java in checkerTypes)
        assertFalse(com.tvguide.app.domain.watchlater.WatchLaterStore::class.java in checkerTypes)
        assertFalse(WatchLaterRepository::class.java in jobTypes)
    }

    @Test
    fun `the DI provider of the background job is given the favourites repository only`() {
        val provider = com.tvguide.app.di.AppModule::class.java.declaredMethods.single { it.name == "newEpisodeJob" }

        assertTrue(FavouritesRepository::class.java in provider.parameterTypes)
        assertFalse(WatchLaterRepository::class.java in provider.parameterTypes)
    }
}
