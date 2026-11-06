package com.tvguide.app.domain

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** New-episode alerts are only for Liked shows: not Disliked, not Watch later, and a changed mind stops the alerts. */
class LikedOnlyAlertsTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val liked = title("tt1", "Liked show")
    private val disliked = title("tt2", "Disliked show")
    private val later = title("tt3", "Later show")
    private val newEpisode = listOf(Episode(1, 1, LocalDate.of(2026, 11, 3)))
    private val episodes = FakeEpisodeSource(mapOf("tt1" to newEpisode, "tt2" to newEpisode, "tt3" to newEpisode))

    private class NothingNotifiedYet : NotifiedEpisodes {
        private val keys = mutableSetOf<String>()
        override suspend fun contains(key: String) = key in keys
        override suspend fun add(key: String) {
            keys += key
        }
    }

    private fun checker() = NewEpisodeChecker(taste, episodes, NothingNotifiedYet(), clock)

    @Test
    fun `a liked show with a new episode gives an alert`() = runTest {
        taste.toggleLike(liked)
        assertEquals(listOf("tt1"), checker().findNewAlerts().map { it.title.id })
    }

    @Test
    fun `a disliked show gives no alert and is not even looked up`() = runTest {
        taste.toggleDislike(disliked)
        assertTrue(checker().findNewAlerts().isEmpty())
        assertFalse("tt2" in episodes.asked)
    }

    @Test
    fun `a Watch later show gives no alert`() = runTest {
        watchLater.toggle(later)
        assertTrue(checker().findNewAlerts().isEmpty())
    }

    @Test
    fun `only the liked show is alerted when all three kinds exist`() = runTest {
        taste.toggleLike(liked)
        taste.toggleDislike(disliked)
        watchLater.toggle(later)
        assertEquals(listOf("tt1"), checker().findNewAlerts().map { it.title.id })
        assertEquals("only liked shows are looked up", listOf("tt1"), episodes.asked)
    }

    @Test
    fun `a show that was liked and then disliked no longer alerts`() = runTest {
        taste.toggleLike(liked)
        taste.toggleDislike(liked)
        assertTrue(checker().findNewAlerts().isEmpty())
    }

    @Test
    fun `a show that is liked and also on Watch later is alerted once`() = runTest {
        taste.toggleLike(liked)
        watchLater.toggle(liked)
        assertEquals(1, checker().findNewAlerts().size)
    }
}
