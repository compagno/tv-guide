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
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Regression guard (owner rule): only Favourites get new-episode alerts, Watch later never does.
 * Expected to pass already; it protects the rule while Watch later is added next to Favourites.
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
        assertEquals("Watch later shows are not even looked up", false, "tt2" in episodes.asked)
    }

    @Test
    fun `a show only on Watch later gives no alert`() = runTest {
        watchLater.toggle(laterShow)
        val checker = NewEpisodeChecker(favourites, FakeEpisodeSource(mapOf("tt2" to newEpisode)), NothingNotifiedYet(), clock)

        assertEquals(emptyList<Any>(), checker.findNewAlerts())
        assertEquals(1, watchLater.observe(TitleKind.TV).first().size)
    }
}
