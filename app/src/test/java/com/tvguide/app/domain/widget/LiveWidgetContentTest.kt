package com.tvguide.app.domain.widget

import app.cash.turbine.test
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Widget bug (owner: a show that is not Liked stayed on the widget, and a NEW chip stayed dimmed after the mark was
 * removed). The data was right, but a Glance session that is still alive does not load the content again when the widget
 * is updated. So the widget now watches [WidgetRefreshSignal] and reloads on every request; these tests describe that
 * reload: after a refresh request the content always shows the CURRENT Liked set and the CURRENT watched mark.
 */
class LiveWidgetContentTest {
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 13)
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val detailsStore = InMemoryTitleDetailsStore()
    private val watched = InMemoryWatchedEpisodes()
    private val signal = WidgetRefreshSignal()
    private val live = LiveWidgetContent(WidgetItemsProvider(taste, detailsStore, watched, clock), signal)

    /** A show with a NEW episode (S1 E2, aired yesterday), saved offline and liked. */
    private suspend fun likedShowWithNewEpisode(id: String): Title {
        val show = title(id, name = id)
        detailsStore.save(SavedTitleDetails(TitleDetails(show, null, null, listOf(Episode(1, 2, today.minusDays(1)))), clock.instant()))
        taste.toggleLike(show)
        return show
    }

    @Test
    fun `the first content is loaded right away`() = runTest {
        likedShowWithNewEpisode("tt1")
        live.content.test {
            assertEquals(listOf("tt1"), awaitItem().items.map { it.titleId })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `after a refresh request a show that is no longer liked is gone`() = runTest {
        val show = likedShowWithNewEpisode("tt1")
        likedShowWithNewEpisode("tt2")
        live.content.test {
            assertEquals(listOf("tt1", "tt2"), awaitItem().items.map { it.titleId }.sorted())

            taste.toggleLike(show) // un-like
            signal.requestRefresh()

            assertEquals(listOf("tt2"), awaitItem().items.map { it.titleId })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `without a refresh request nothing is reloaded`() = runTest {
        likedShowWithNewEpisode("tt1")
        live.content.test {
            awaitItem()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a removed watched mark brings back the bright NEW chip after a refresh request`() = runTest {
        likedShowWithNewEpisode("tt1")
        watched.mark("tt1", EpisodeRef(1, 2))
        live.content.test {
            assertEquals(true, awaitItem().items.single().watched)

            watched.unmark("tt1")
            signal.requestRefresh()

            assertEquals(false, awaitItem().items.single().watched)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `every refresh request reloads, even two in a row`() = runTest {
        likedShowWithNewEpisode("tt1")
        live.content.test {
            awaitItem()
            signal.requestRefresh()
            awaitItem()
            signal.requestRefresh()
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a show liked after the first load appears after a refresh request`() = runTest {
        likedShowWithNewEpisode("tt1")
        live.content.test {
            assertEquals(listOf("tt1"), awaitItem().items.map { it.titleId })

            likedShowWithNewEpisode("tt2")
            signal.requestRefresh()

            assertEquals(listOf("tt1", "tt2"), awaitItem().items.map { it.titleId }.sorted())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
