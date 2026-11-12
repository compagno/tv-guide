package com.tvguide.app.domain

import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.favourites.MyListSorter
import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MyListSorterTest {
    private val today = LocalDate.of(2026, 11, 5)

    private fun daysAgo(days: Long) = today.minusDays(days)

    /** A show whose latest episode aired on [aired] and whose next one (if any) airs on [next]. */
    private fun show(
        name: String,
        aired: LocalDate? = null,
        next: LocalDate? = null,
        ended: Boolean = false,
        premiered: String? = "2020-01-01",
        id: String = name,
    ): FavouriteItem {
        // The real resolver decides what is new or upcoming, so the test never repeats its rules.
        val episodes = listOfNotNull(
            aired?.let { Episode(1, 1, it) },
            next?.let { Episode(1, 2, it) },
        )
        val info = EpisodeInfoResolver.resolve(episodes, today)
        return FavouriteItem(title(id, name, premiered = premiered, isEnded = ended), info)
    }

    private fun movie(name: String, released: String? = null, year: Int? = null, id: String = name) =
        FavouriteItem(title(id, name, kind = TitleKind.MOVIE, premiered = released, year = year), EpisodeInfo.NONE)

    private fun sortedNames(vararg items: FavouriteItem) =
        MyListSorter.sort(items.toList(), today).map { it.title.name }

    @Test
    fun `empty list stays empty`() {
        assertTrue(MyListSorter.sort(emptyList(), today).isEmpty())
    }

    @Test
    fun `a single item is returned unchanged`() {
        assertEquals(listOf("A"), sortedNames(show("A")))
    }

    @Test
    fun `new episodes come first, then upcoming, then everything else`() {
        val names = sortedNames(
            show("Other", aired = daysAgo(90)),
            show("Soon", aired = daysAgo(40), next = today.plusDays(3)),
            show("Fresh", aired = daysAgo(2)),
        )
        assertEquals(listOf("Fresh", "Soon", "Other"), names)
    }

    @Test
    fun `group 1 is newest aired first`() {
        val names = sortedNames(
            show("SixDays", aired = daysAgo(6)),
            show("Today", aired = today),
            show("Yesterday", aired = daysAgo(1)),
        )
        assertEquals(listOf("Today", "Yesterday", "SixDays"), names)
    }

    @Test
    fun `group 2 is soonest first`() {
        val names = sortedNames(
            show("Later", aired = daysAgo(50), next = today.plusDays(20)),
            show("Tomorrow", aired = daysAgo(50), next = today.plusDays(1)),
            show("NextWeek", aired = daysAgo(50), next = today.plusDays(7)),
        )
        assertEquals(listOf("Tomorrow", "NextWeek", "Later"), names)
    }

    @Test
    fun `group 3 is most recent release first, using the latest aired episode`() {
        val names = sortedNames(
            show("Old", aired = daysAgo(400)),
            show("Recent", aired = daysAgo(20)),
            show("Middle", aired = daysAgo(100)),
        )
        assertEquals(listOf("Recent", "Middle", "Old"), names)
    }

    @Test
    fun `a show with no episode dates falls back to its premiere date`() {
        val names = sortedNames(
            show("Older", premiered = "2018-05-01"),
            show("Newer", premiered = "2024-05-01"),
        )
        assertEquals(listOf("Newer", "Older"), names)
    }

    @Test
    fun `a new show that also has an upcoming episode stays in group 1`() {
        val names = sortedNames(
            show("OnlyUpcoming", aired = daysAgo(40), next = today.plusDays(1)),
            show("NewAndUpcoming", aired = daysAgo(3), next = today.plusDays(10)),
        )
        assertEquals(listOf("NewAndUpcoming", "OnlyUpcoming"), names)
    }

    @Test
    fun `an ended show is never upcoming`() {
        val names = sortedNames(
            show("EndedWithDate", aired = daysAgo(300), next = today.plusDays(1), ended = true),
            show("Running", aired = daysAgo(60), next = today.plusDays(30)),
        )
        assertEquals(listOf("Running", "EndedWithDate"), names)
    }

    @Test
    fun `a movie released 29 or 30 days ago is new but 31 days ago is not`() {
        val names = sortedNames(
            movie("Day32", released = daysAgo(32).toString()),
            movie("Day31", released = daysAgo(31).toString()),
            movie("Day30", released = daysAgo(30).toString()),
            movie("Day29", released = daysAgo(29).toString()),
            show("Soon", aired = daysAgo(50), next = today.plusDays(1)),
        )
        // Movies at 29/30 days are group 1 (above the upcoming show); 31/32 days are group 3 (below it).
        assertEquals(listOf("Day29", "Day30", "Soon", "Day31", "Day32"), names)
    }

    @Test
    fun `a year-only movie is never new even in January`() {
        val january = LocalDate.of(2026, 1, 10)
        val items = listOf(
            movie("YearOnly", year = 2026),
            movie("Dated", released = "2025-12-20"),
        )
        // Counted as 1 Jan 2026 (9 days ago) it would be new and rank first; the rule says it is never new.
        val soon = show("Soon", aired = LocalDate.of(2025, 10, 1), next = january.plusDays(2))
        val names = MyListSorter.sort(items + soon, january).map { it.title.name }
        assertEquals(listOf("Dated", "Soon", "YearOnly"), names)
    }

    @Test
    fun `a year-only date counts as 1 January when ordering group 3`() {
        val names = sortedNames(
            movie("Y2019", year = 2019),
            movie("Dec2019", released = "2019-12-01"),
            movie("Y2021", year = 2021),
        )
        assertEquals(listOf("Y2021", "Dec2019", "Y2019"), names)
    }

    @Test
    fun `a year-only premiere text is also treated as 1 January`() {
        val names = sortedNames(
            movie("Y2019", released = "2019"),
            movie("Mar2019", released = "2019-03-01"),
        )
        assertEquals(listOf("Mar2019", "Y2019"), names)
    }

    @Test
    fun `titles without any date go last and are alphabetical`() {
        val names = sortedNames(
            movie("Zeta"),
            show("Beta", premiered = null),
            movie("Dated", released = "2010-01-01"),
            show("Alpha", premiered = null),
        )
        assertEquals(listOf("Dated", "Alpha", "Beta", "Zeta"), names)
    }

    @Test
    fun `equal dates are ordered alphabetically, ignoring case`() {
        val names = sortedNames(
            show("banana", aired = daysAgo(2)),
            show("Cherry", aired = daysAgo(2)),
            show("Apple", aired = daysAgo(2)),
        )
        assertEquals(listOf("Apple", "banana", "Cherry"), names)
    }

    @Test
    fun `the result does not depend on the input order`() {
        val items = listOf(
            show("A", aired = daysAgo(2)),
            show("B", aired = daysAgo(40), next = today.plusDays(2)),
            show("C", aired = daysAgo(200)),
            movie("D", released = daysAgo(10).toString()),
        )
        val expected = listOf("A", "D", "B", "C")
        assertEquals(expected, MyListSorter.sort(items, today).map { it.title.name })
        assertEquals(expected, MyListSorter.sort(items.reversed(), today).map { it.title.name })
    }

    @Test
    fun `a movie dated in the future is not new`() {
        val names = sortedNames(
            movie("Old", released = "2015-01-01"),
            movie("NextWeek", released = today.plusDays(7).toString()),
            show("Soon", aired = daysAgo(50), next = today.plusDays(1)),
        )
        // Group 2 first, then group 3 with the newest date first.
        assertEquals(listOf("Soon", "NextWeek", "Old"), names)
    }

    @Test
    fun `an episode aired 7 days ago is group 1 but 8 days ago is group 3`() {
        val names = sortedNames(
            show("EightDays", aired = daysAgo(8)),
            show("Upcoming", aired = daysAgo(50), next = today.plusDays(2)),
            show("SevenDays", aired = daysAgo(7)),
        )
        assertEquals(listOf("SevenDays", "Upcoming", "EightDays"), names)
    }

    @Test
    fun `a show with only an upcoming episode and no aired one is group 2`() {
        val names = sortedNames(
            show("Old", aired = daysAgo(100)),
            show("Premiere", next = today.plusDays(7)),
        )
        assertEquals(listOf("Premiere", "Old"), names)
    }

    @Test
    fun `group 3 mixes latest aired date, premiere date and year in one chronological order`() {
        val names = sortedNames(
            movie("Unknown"),
            movie("YearOnly2020", year = 2020), // 1 Jan 2020
            show("PremiereOnly2023", premiered = "2023-06-01"),
            show("Aired2022", aired = LocalDate.of(2022, 3, 1), premiered = "2010-01-01"),
            show("Aired2024", aired = LocalDate.of(2024, 3, 1), premiered = "2010-01-01"),
        )
        assertEquals(listOf("Aired2024", "PremiereOnly2023", "Aired2022", "YearOnly2020", "Unknown"), names)
    }

    @Test
    fun `equal next episode dates in group 2 are ordered alphabetically`() {
        val names = sortedNames(
            show("Beta", aired = daysAgo(50), next = today.plusDays(3)),
            show("Alpha", aired = daysAgo(50), next = today.plusDays(3)),
        )
        assertEquals(listOf("Alpha", "Beta"), names)
    }

    // ---- a watched new episode moves to the end of the new-episode group ----

    private fun FavouriteItem.watched() = copy(newEpisodeWatched = true)

    @Test
    fun `a show whose new episode is watched comes after unwatched new shows even when it aired later`() {
        val names = sortedNames(
            show("WatchedToday", aired = today).watched(),
            show("UnwatchedSixDaysAgo", aired = daysAgo(6)),
            show("UnwatchedYesterday", aired = daysAgo(1)),
        )
        assertEquals(listOf("UnwatchedYesterday", "UnwatchedSixDaysAgo", "WatchedToday"), names)
    }

    @Test
    fun `watched new shows keep newest first among themselves`() {
        val names = sortedNames(
            show("WatchedOld", aired = daysAgo(5)).watched(),
            show("WatchedNew", aired = daysAgo(1)).watched(),
        )
        assertEquals(listOf("WatchedNew", "WatchedOld"), names)
    }

    @Test
    fun `a watched new show still stays ahead of upcoming and other shows`() {
        val names = sortedNames(
            show("Other", aired = daysAgo(90)),
            show("Soon", aired = daysAgo(40), next = today.plusDays(3)),
            show("WatchedNew", aired = daysAgo(1)).watched(),
        )
        assertEquals(listOf("WatchedNew", "Soon", "Other"), names)
    }

    @Test
    fun `the watched mark is ignored when the episode is no longer new`() {
        // Aired 10 days ago = RECENT, not NEW: the stale mark must not change the order.
        val names = sortedNames(
            show("RecentMarked", aired = daysAgo(10)).watched(),
            show("RecentOther", aired = daysAgo(12)),
        )
        assertEquals(listOf("RecentMarked", "RecentOther"), names)
    }

    @Test
    fun `a stale mark on a show with an upcoming episode does not push it out of its group`() {
        val names = sortedNames(
            show("Later", aired = daysAgo(50), next = today.plusDays(9)).watched(),
            show("Tomorrow", aired = daysAgo(50), next = today.plusDays(1)),
        )
        assertEquals(listOf("Tomorrow", "Later"), names)
    }

    @Test
    fun `a movie flagged as watched is not affected`() {
        val names = sortedNames(
            movie("Fresher movie", released = "2026-10-20").watched(), // 16 days ago: a new release; the flag must be ignored
            movie("Staler movie", released = "2026-10-10"),
        )
        assertEquals(listOf("Fresher movie", "Staler movie"), names)
    }
}
