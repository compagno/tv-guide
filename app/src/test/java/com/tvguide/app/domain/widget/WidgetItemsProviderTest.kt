package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Which titles the widget shows, in what order, with which labels. "Today" is 2026-11-13. */
class WidgetItemsProviderTest {
    private val today = LocalDate.of(2026, 11, 13)
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val detailsStore = InMemoryTitleDetailsStore()
    private val watched = InMemoryWatchedEpisodes()
    private val provider = WidgetItemsProvider(taste, detailsStore, watched, clock)

    /** Saves [episodes] as the show's offline details and, unless [liked] is false, likes the show. */
    private suspend fun addShow(
        id: String,
        episodes: List<Episode>,
        liked: Boolean = true,
        kind: TitleKind = TitleKind.TV,
        imageUrl: String? = null,
    ): Title {
        val show = title(id, name = id, kind = kind, imageUrl = imageUrl)
        detailsStore.save(SavedTitleDetails(TitleDetails(show, null, null, episodes), clock.instant()))
        if (liked) taste.toggleLike(show)
        return show
    }

    private fun aired(daysAgo: Long, season: Int = 1, number: Int = 1) = Episode(season, number, today.minusDays(daysAgo))
    private fun upcoming(inDays: Long, season: Int = 1, number: Int = 1) = Episode(season, number, today.plusDays(inDays))

    private suspend fun ids() = provider.load().items.map { it.titleId }

    @Test
    fun `no liked titles gives an empty widget`() = runTest {
        assertEquals(WidgetContent(emptyList()), provider.load())
    }

    @Test
    fun `a liked show with nothing new or upcoming is left out`() = runTest {
        addShow("old", listOf(aired(daysAgo = 90)))
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `a liked show without saved episodes is left out`() = runTest {
        taste.toggleLike(title("never-opened"))
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `a show that is not liked is left out even with a new episode`() = runTest {
        addShow("neutral", listOf(aired(1)), liked = false)
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `a disliked show is left out`() = runTest {
        val show = addShow("disliked", listOf(aired(1)), liked = false)
        taste.toggleDislike(show)
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `liking a disliked show brings it back`() = runTest {
        val show = addShow("flip", listOf(aired(1)), liked = false)
        taste.toggleDislike(show)
        taste.toggleLike(show)
        assertEquals(listOf("flip"), ids())
    }

    @Test
    fun `a liked movie is left out`() = runTest {
        addShow("movie", listOf(aired(1)), kind = TitleKind.MOVIE)
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `an episode aired exactly 7 days ago is NEW`() = runTest {
        addShow("edge7", listOf(aired(7)))
        assertEquals(WidgetItemKind.NEW, provider.load().items.single().kind)
    }

    @Test
    fun `an episode aired 8 days ago is not on the widget`() = runTest {
        addShow("edge8", listOf(aired(8)))
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `an episode that aired today is NEW`() = runTest {
        addShow("today", listOf(aired(0)))
        assertEquals(WidgetItemKind.NEW, provider.load().items.single().kind)
    }

    @Test
    fun `an episode tomorrow is UPCOMING`() = runTest {
        addShow("tomorrow", listOf(upcoming(1)))
        assertEquals(WidgetItemKind.UPCOMING, provider.load().items.single().kind)
    }

    @Test
    fun `an upcoming episode without a date never qualifies`() = runTest {
        addShow("tba", listOf(Episode(2, 1, airdate = null)))
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `an undated episode does not hide a dated upcoming one`() = runTest {
        addShow("mixed", listOf(Episode(2, 1, null), upcoming(5, season = 2, number = 2)))
        assertEquals("Wed 18 Nov", provider.load().items.single().chip)
    }

    @Test
    fun `a NEW row has the NEW chip and the title data`() = runTest {
        addShow("silo", listOf(aired(2, season = 3, number = 4)), imageUrl = "https://img/silo.jpg")
        assertEquals(
            WidgetItem(
                titleId = "silo", titleName = "silo", posterUrl = "https://img/silo.jpg",
                kind = WidgetItemKind.NEW, chip = "NEW",
            ),
            provider.load().items.single(),
        )
    }

    @Test
    fun `an UPCOMING row has the short date chip without a year`() = runTest {
        addShow("andor", listOf(upcoming(8, season = 3, number = 5)))
        val item = provider.load().items.single()
        assertEquals("Sat 21 Nov", item.chip)
        assertNull(item.posterUrl)
    }

    @Test
    fun `a show with a new and a later episode appears once as NEW`() = runTest {
        addShow("both", listOf(aired(1, season = 1, number = 1), upcoming(6, season = 1, number = 2)))
        val item = provider.load().items.single()
        assertEquals(WidgetItemKind.NEW, item.kind)
        assertEquals("NEW", item.chip)
    }

    @Test
    fun `a show with several future episodes shows the soonest date`() = runTest {
        addShow("many", listOf(upcoming(30, number = 3), upcoming(9, number = 1), upcoming(16, number = 2)))
        assertEquals("Sun 22 Nov", provider.load().items.single().chip)
    }

    @Test
    fun `when two episodes aired the same day the higher number decides the watched flag`() = runTest {
        addShow("double", listOf(aired(1, number = 1), aired(1, number = 2), aired(1, number = 2)))
        watched.mark("double", EpisodeRef(1, 1))
        assertEquals(false, provider.load().items.single().watched)
        watched.mark("double", EpisodeRef(1, 2))
        assertEquals(true, provider.load().items.single().watched)
    }

    @Test
    fun `NEW comes first most recent first, then UPCOMING soonest first`() = runTest {
        addShow("up-late", listOf(upcoming(20)))
        addShow("new-old", listOf(aired(6)))
        addShow("up-soon", listOf(upcoming(2)))
        addShow("new-recent", listOf(aired(1)))
        assertEquals(listOf("new-recent", "new-old", "up-soon", "up-late"), ids())
    }

    @Test
    fun `ties on the same date are ordered by name so the widget does not jump around`() = runTest {
        addShow("zeta", listOf(aired(3)))
        addShow("alpha", listOf(aired(3)))
        addShow("later-b", listOf(upcoming(4)))
        addShow("later-a", listOf(upcoming(4)))
        assertEquals(listOf("alpha", "zeta", "later-a", "later-b"), ids())
    }

    @Test
    fun `more than 10 qualifying titles are capped at 10`() = runTest {
        repeat(12) { index -> addShow("show%02d".format(index), listOf(upcoming(1L + index))) }
        val content = provider.load()
        assertEquals(10, content.items.size)
        assertEquals((0 until 10).map { "show%02d".format(it) }, content.items.map { it.titleId })
    }

    @Test
    fun `the cap drops UPCOMING before NEW`() = runTest {
        repeat(10) { index -> addShow("up%02d".format(index), listOf(upcoming(1L + index))) }
        addShow("fresh", listOf(aired(0)))
        val content = provider.load()
        assertEquals("fresh", content.items.first().titleId)
        assertEquals(10, content.items.size)
        assertEquals(false, content.items.any { it.titleId == "up09" }) // the latest upcoming one is the one cut
    }

    @Test
    fun `exactly 10 titles are all kept`() = runTest {
        repeat(10) { index -> addShow("s%02d".format(index), listOf(aired(index.toLong() % 7))) }
        val content = provider.load()
        assertEquals(10, content.items.size)
    }

    @Test
    fun `a NEW episode marked watched is flagged and goes last among NEW`() = runTest {
        addShow("watched-recent", listOf(aired(0, number = 5)))
        addShow("unwatched-old", listOf(aired(6)))
        addShow("upcoming", listOf(upcoming(1)))
        watched.mark("watched-recent", EpisodeRef(1, 5))

        val items = provider.load().items

        assertEquals(listOf("unwatched-old", "watched-recent", "upcoming"), items.map { it.titleId })
        assertEquals(listOf(false, true, false), items.map { it.watched })
    }

    @Test
    fun `a mark for an older episode is ignored`() = runTest {
        addShow("show", listOf(aired(0, number = 6)))
        watched.mark("show", EpisodeRef(1, 5))
        assertEquals(false, provider.load().items.single().watched)
    }

    @Test
    fun `a mark does not make an upcoming episode watched`() = runTest {
        addShow("show", listOf(upcoming(3, number = 2)))
        watched.mark("show", EpisodeRef(1, 2))
        assertEquals(false, provider.load().items.single().watched)
    }

    @Test
    fun `an old aired episode plus a future one is UPCOMING with the future date`() = runTest {
        addShow("gap", listOf(aired(40, number = 1), upcoming(8, number = 2)))
        val item = provider.load().items.single()
        assertEquals(WidgetItemKind.UPCOMING, item.kind)
        assertEquals("Sat 21 Nov", item.chip)
    }

    @Test
    fun `two aired episodes inside the window sort by the newest one`() = runTest {
        addShow("two", listOf(aired(5, number = 1), aired(2, number = 2)))
        addShow("middle", listOf(aired(3)))
        assertEquals(listOf("two", "middle"), ids())
    }

    @Test
    fun `the watched flag follows the newest of two aired episodes`() = runTest {
        addShow("two", listOf(aired(5, number = 1), aired(2, number = 2)))
        watched.mark("two", EpisodeRef(1, 1))
        assertEquals(false, provider.load().items.single().watched)
        watched.mark("two", EpisodeRef(1, 2))
        assertEquals(true, provider.load().items.single().watched)
    }

    @Test
    fun `the result follows the clock, so an upcoming episode turns NEW on its day and later drops off`() = runTest {
        addShow("turns", listOf(upcoming(1)))
        assertEquals(WidgetItemKind.UPCOMING, provider.load().items.single().kind)
        clock.advance(Duration.ofDays(1))
        assertEquals(WidgetItemKind.NEW, provider.load().items.single().kind)
        clock.advance(Duration.ofDays(8))
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun `every qualifying title up to the cap is in the content so the widget can scroll through them`() = runTest {
        repeat(7) { index -> addShow("show%02d".format(index), listOf(upcoming(1L + index))) }
        assertEquals((0 until 7).map { "show%02d".format(it) }, ids())
    }
}
