package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.favourites.MyListSorter
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.testutil.title
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * Sort options of the Watch later and Liked pages. Smart order is the existing [MyListSorter] order; the field sorts
 * (year, rating, runtime) put titles WITHOUT a value last in both directions, then by name.
 */
class WatchlistSorterTest {
    private val today = LocalDate.of(2026, 11, 17)
    private var savedLocale: Locale = Locale.getDefault()

    /** The rating text must not depend on the phone language (no comma), so the test runs under a comma locale. */
    @Before
    fun useCommaLocale() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
    }

    @After
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private fun item(id: String, year: Int? = null, rating: Double? = null, runtime: Int? = null, name: String = id) =
        FavouriteItem(title(id, name, year = year, rating = rating, runtimeMinutes = runtime), EpisodeInfo.NONE)

    private fun ids(sort: WatchlistSort, vararg items: FavouriteItem) =
        WatchlistSorter.sort(items.toList(), sort, today).map { it.title.id }

    @Test
    fun `year newest first puts the highest year first`() {
        assertEquals(listOf("b", "c", "a"), ids(WatchlistSort.YEAR_NEWEST, item("a", year = 2010), item("b", year = 2024), item("c", year = 2019)))
    }

    @Test
    fun `year oldest first puts the lowest year first`() {
        assertEquals(listOf("a", "c", "b"), ids(WatchlistSort.YEAR_OLDEST, item("a", year = 2010), item("b", year = 2024), item("c", year = 2019)))
    }

    @Test
    fun `rating highest and lowest are opposite orders`() {
        val items = arrayOf(item("a", rating = 7.1), item("b", rating = 8.9), item("c", rating = 6.0))
        assertEquals(listOf("b", "a", "c"), ids(WatchlistSort.RATING_HIGHEST, *items))
        assertEquals(listOf("c", "a", "b"), ids(WatchlistSort.RATING_LOWEST, *items))
    }

    @Test
    fun `runtime shortest and longest are opposite orders`() {
        val items = arrayOf(item("a", runtime = 50), item("b", runtime = 22), item("c", runtime = 148))
        assertEquals(listOf("b", "a", "c"), ids(WatchlistSort.RUNTIME_SHORTEST, *items))
        assertEquals(listOf("c", "a", "b"), ids(WatchlistSort.RUNTIME_LONGEST, *items))
    }

    @Test
    fun `titles without a value go last in both directions, by name`() {
        val items = arrayOf(item("z", name = "Zed"), item("a", rating = 5.0), item("m", name = "Mid"), item("b", rating = 9.0))
        assertEquals(listOf("b", "a", "m", "z"), ids(WatchlistSort.RATING_HIGHEST, *items))
        assertEquals(listOf("a", "b", "m", "z"), ids(WatchlistSort.RATING_LOWEST, *items))
    }

    @Test
    fun `a missing value is never treated as zero, in any field or direction`() {
        val withYear = arrayOf(item("none"), item("old", year = 1950), item("new", year = 2024))
        assertEquals(listOf("old", "new", "none"), ids(WatchlistSort.YEAR_OLDEST, *withYear))
        assertEquals(listOf("new", "old", "none"), ids(WatchlistSort.YEAR_NEWEST, *withYear))
        val withRuntime = arrayOf(item("none"), item("short", runtime = 5), item("long", runtime = 200))
        assertEquals(listOf("short", "long", "none"), ids(WatchlistSort.RUNTIME_SHORTEST, *withRuntime))
        assertEquals(listOf("long", "short", "none"), ids(WatchlistSort.RUNTIME_LONGEST, *withRuntime))
        val withRating = arrayOf(item("none"), item("low", rating = 0.5), item("high", rating = 9.0))
        assertEquals(listOf("low", "high", "none"), ids(WatchlistSort.RATING_LOWEST, *withRating))
    }

    @Test
    fun `equal values are ordered by name so the order is stable`() {
        assertEquals(
            listOf("a", "b"),
            ids(WatchlistSort.YEAR_NEWEST, item("b", year = 2020, name = "Beta"), item("a", year = 2020, name = "alpha")),
        )
    }

    @Test
    fun `smart order is exactly the existing list order`() {
        val withNew = FavouriteItem(title("new", year = 2000), EpisodeInfo(newEpisode = EpisodeRef(1, 2), upcoming = null))
        val items = listOf(item("old", year = 2024), withNew)
        assertEquals(MyListSorter.sort(items, today), WatchlistSorter.sort(items, WatchlistSort.SMART, today))
        assertEquals("new", WatchlistSorter.sort(items, WatchlistSort.SMART, today).first().title.id)
    }

    @Test
    fun `an empty list stays empty`() {
        assertEquals(emptyList<String>(), ids(WatchlistSort.RUNTIME_LONGEST))
    }

    @Test
    fun `the card value shows the sorted field`() {
        assertEquals("2024", WatchlistSorter.valueText(item("a", year = 2024), WatchlistSort.YEAR_NEWEST))
        assertEquals("8.7", WatchlistSorter.valueText(item("a", rating = 8.66), WatchlistSort.RATING_HIGHEST))
        assertEquals("52 min", WatchlistSorter.valueText(item("a", runtime = 52), WatchlistSort.RUNTIME_SHORTEST))
    }

    @Test
    fun `the rating is rounded half up to one decimal`() {
        assertEquals("8.7", WatchlistSorter.valueText(item("a", rating = 8.65), WatchlistSort.RATING_HIGHEST))
        assertEquals("7.1", WatchlistSorter.valueText(item("a", rating = 7.05), WatchlistSort.RATING_HIGHEST))
        assertEquals("8.0", WatchlistSorter.valueText(item("a", rating = 8.0), WatchlistSort.RATING_HIGHEST))
    }

    @Test
    fun `the card value is empty for smart order and for a missing value`() {
        assertNull(WatchlistSorter.valueText(item("a", year = 2024), WatchlistSort.SMART))
        assertNull(WatchlistSorter.valueText(item("a"), WatchlistSort.YEAR_OLDEST))
        assertNull(WatchlistSorter.valueText(item("a"), WatchlistSort.RATING_LOWEST))
        assertNull(WatchlistSorter.valueText(item("a"), WatchlistSort.RUNTIME_LONGEST))
    }

    @Test
    fun `missing value count only counts the sorted field`() {
        val items = listOf(item("a", rating = 7.0), item("b"), item("c", runtime = 40))
        assertEquals(2, WatchlistSorter.missingValueCount(items, WatchlistSort.RATING_HIGHEST))
        assertEquals(2, WatchlistSorter.missingValueCount(items, WatchlistSort.RUNTIME_SHORTEST))
        assertEquals(0, WatchlistSorter.missingValueCount(items, WatchlistSort.SMART))
    }

    @Test
    fun `labels match the design`() {
        assertEquals("Smart order", WatchlistSort.SMART.label)
        assertEquals("Year: newest first", WatchlistSort.YEAR_NEWEST.label)
        assertEquals("Rating: lowest first", WatchlistSort.RATING_LOWEST.label)
        assertEquals("Runtime: longest first", WatchlistSort.RUNTIME_LONGEST.label)
    }
}
