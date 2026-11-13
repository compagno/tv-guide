package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** The widget reads Room only, so the network paths must save episodes of Liked shows. "Today" is 2026-11-13. */
class LikedEpisodesSaverTest {
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val store = InMemoryTitleDetailsStore()
    private val newEpisode = listOf(Episode(3, 4, LocalDate.of(2026, 11, 12)))

    private val network = FakeNetwork(onWifi = true)

    private fun saver(source: FakeEpisodeSource) = LikedEpisodesSaver(taste, source, store, clock, network)

    @Test
    fun `episodes of a liked show are saved and then reach the widget`() = runTest {
        taste.toggleLike(title("tt1"))
        saver(FakeEpisodeSource(mapOf("tt1" to newEpisode))).refresh()

        assertEquals(newEpisode, store.load("tt1")?.details?.episodes)
        val widget = WidgetItemsProvider(taste, store, InMemoryWatchedEpisodes(), clock).load()
        assertEquals(listOf("tt1"), widget.items.map { it.titleId })
    }

    @Test
    fun `a show that is not liked is not fetched or saved`() = runTest {
        taste.toggleDislike(title("tt2"))
        val source = FakeEpisodeSource(mapOf("tt2" to newEpisode, "tt3" to newEpisode))
        saver(source).refresh()

        assertNull(store.load("tt2"))
        assertNull(store.load("tt3"))
        assertEquals(emptyList<String>(), source.asked)
    }

    @Test
    fun `a liked movie is not fetched`() = runTest {
        taste.toggleLike(title("tt9", kind = TitleKind.MOVIE))
        val source = FakeEpisodeSource()
        saver(source).refresh()
        assertEquals(emptyList<String>(), source.asked)
    }

    @Test
    fun `one show failing does not stop the others and keeps its old episodes`() = runTest {
        val broken = title("tt1")
        val fine = title("tt2")
        taste.toggleLike(broken)
        taste.toggleLike(fine)
        val oldEpisodes = listOf(Episode(1, 1, LocalDate.of(2026, 1, 1)))
        store.save(SavedTitleDetails(TitleDetails(broken, null, null, oldEpisodes), clock.instant()))

        saver(FakeEpisodeSource(mapOf("tt2" to newEpisode), failingIds = setOf("tt1"))).refresh()

        assertEquals(newEpisode, store.load("tt2")?.details?.episodes)
        assertEquals(oldEpisodes, store.load("tt1")?.details?.episodes)
    }

    @Test
    fun `existing saved details are kept and only the episodes change`() = runTest {
        val show = title("tt1")
        taste.toggleLike(show)
        val cast = listOf(CastMember("Adam Scott", "Mark", null))
        val before = TitleDetails(show, "Overview", 50, listOf(Episode(1, 1, null)), cast, "https://trailer")
        store.save(SavedTitleDetails(before, Instant.parse("2026-11-01T00:00:00Z")))

        saver(FakeEpisodeSource(mapOf("tt1" to newEpisode))).refresh()

        assertEquals(before.copy(episodes = newEpisode), store.load("tt1")?.details)
    }

    @Test
    fun `a show that was never opened gets an episodes-only row`() = runTest {
        taste.toggleLike(title("tt1"))
        saver(FakeEpisodeSource(mapOf("tt1" to newEpisode))).refresh()
        assertTrue(store.load("tt1")!!.isEpisodesOnly)
    }

    @Test
    fun `a row with a real save time stays a real copy`() = runTest {
        val show = title("tt1")
        taste.toggleLike(show)
        val realTime = Instant.parse("2026-11-01T00:00:00Z")
        store.save(SavedTitleDetails(TitleDetails(show, "Overview", 50), realTime))

        saver(FakeEpisodeSource(mapOf("tt1" to newEpisode))).refresh()

        assertEquals(false, store.load("tt1")!!.isEpisodesOnly)
        assertEquals(realTime, store.load("tt1")!!.savedAt)
    }

    @Test
    fun `off Wi-Fi nothing is fetched or saved`() = runTest {
        taste.toggleLike(title("tt1"))
        network.onWifi = false
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))

        saver(source).refresh()

        assertEquals(emptyList<String>(), source.asked)
        assertNull(store.load("tt1"))
    }

    @Test
    fun `refreshing one show fetches only that show`() = runTest {
        val first = title("tt1")
        taste.toggleLike(first)
        taste.toggleLike(title("tt2"))
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode, "tt2" to newEpisode))

        saver(source).refresh(first)

        assertEquals(listOf("tt1"), source.asked)
        assertNull(store.load("tt2"))
    }

    @Test
    fun `refreshing one show off Wi-Fi fetches nothing`() = runTest {
        val show = title("tt1")
        network.onWifi = false
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))

        saver(source).refresh(show)

        assertEquals(emptyList<String>(), source.asked)
    }

    @Test
    fun `refreshing one show that fails is ignored`() = runTest {
        val show = title("tt1")
        saver(FakeEpisodeSource(failingIds = setOf("tt1"))).refresh(show)
        assertNull(store.load("tt1"))
    }
}
