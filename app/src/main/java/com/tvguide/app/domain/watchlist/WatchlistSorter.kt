package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.favourites.MyListSorter
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Applies a [WatchlistSort] to the items of a list page. Titles WITHOUT the sorted value always go last (a missing
 * value is never treated as 0), then ties are ordered by name and id so the order is stable.
 */
object WatchlistSorter {
    /** Returns [items] in the order of [sort]. [today] is only used by [WatchlistSort.SMART]. */
    fun sort(items: List<FavouriteItem>, sort: WatchlistSort, today: LocalDate): List<FavouriteItem> {
        if (sort == WatchlistSort.SMART) return MyListSorter.sort(items, today)
        val withValue = items.filter { valueOf(it, sort) != null }
        val withoutValue = items.filter { valueOf(it, sort) == null }
        val byValue = if (isDescending(sort)) {
            compareByDescending<FavouriteItem> { valueOf(it, sort) }
        } else {
            compareBy { valueOf(it, sort) }
        }
        val byName = byValue.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.name }.thenBy { it.title.id }
        val nameOnly = compareBy<FavouriteItem, String>(String.CASE_INSENSITIVE_ORDER) { it.title.name }.thenBy { it.title.id }
        return withValue.sortedWith(byName) + withoutValue.sortedWith(nameOnly)
    }

    /**
     * The value shown on a card's meta line while a field sort is on: "2024", "8.7" (rounded half up, always a dot,
     * whatever the phone language) or "52 min". Null for smart order and for a missing value.
     */
    fun valueText(item: FavouriteItem, sort: WatchlistSort): String? {
        val title = item.title
        return when (sort) {
            WatchlistSort.SMART -> null
            WatchlistSort.YEAR_NEWEST, WatchlistSort.YEAR_OLDEST -> title.year?.toString()
            WatchlistSort.RATING_HIGHEST, WatchlistSort.RATING_LOWEST ->
                title.rating?.let { BigDecimal.valueOf(it).setScale(1, RoundingMode.HALF_UP).toPlainString() }
            WatchlistSort.RUNTIME_SHORTEST, WatchlistSort.RUNTIME_LONGEST -> title.runtimeMinutes?.let { "$it min" }
        }
    }

    /** How many [items] have no value for the sorted field (shown as "2 without runtime, listed last"). */
    fun missingValueCount(items: List<FavouriteItem>, sort: WatchlistSort): Int =
        if (sort == WatchlistSort.SMART) 0 else items.count { valueOf(it, sort) == null }

    private fun isDescending(sort: WatchlistSort): Boolean =
        sort == WatchlistSort.YEAR_NEWEST || sort == WatchlistSort.RATING_HIGHEST || sort == WatchlistSort.RUNTIME_LONGEST

    /** The comparable value of the sorted field, or null when the title has none. */
    private fun valueOf(item: FavouriteItem, sort: WatchlistSort): Double? = when (sort) {
        WatchlistSort.SMART -> null
        WatchlistSort.YEAR_NEWEST, WatchlistSort.YEAR_OLDEST -> item.title.year?.toDouble()
        WatchlistSort.RATING_HIGHEST, WatchlistSort.RATING_LOWEST -> item.title.rating
        WatchlistSort.RUNTIME_SHORTEST, WatchlistSort.RUNTIME_LONGEST -> item.title.runtimeMinutes?.toDouble()
    }
}
