package com.tvguide.app.domain.favourites

import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * A favourite with its episode information (movies always have none). [newEpisodeWatched] is true when the user marked
 * the show's CURRENT new episode as watched; it only matters while the episode is still new.
 */
data class FavouriteItem(val title: Title, val episodeInfo: EpisodeInfo, val newEpisodeWatched: Boolean = false)

/**
 * Puts the Liked and Watch later pages in "most current first" order (one section at a time):
 * 1. a new episode (see [EpisodeInfo.newEpisode]) or a movie released in the last 30 days, newest first; shows whose
 *    new episode is marked watched come after the unwatched ones (newest first inside each part);
 * 2. an upcoming episode of a show that has not ended, soonest first;
 * 3. everything else, most recent release first.
 * No date goes last; ties are broken by name so the order is stable.
 */
object MyListSorter {
    /** A release date; [yearOnly] is true when only the year was known (the date is then 1 January). */
    private data class Release(val date: LocalDate, val yearOnly: Boolean)

    private enum class Group { NEW, UPCOMING, OTHER }

    /** Returns [items] in list-page order. [today] is passed in so tests do not depend on the real clock. */
    fun sort(items: List<FavouriteItem>, today: LocalDate): List<FavouriteItem> {
        return items.sortedWith(
            compareBy<FavouriteItem> { groupOf(it, today).ordinal }
                .thenBy { if (isWatchedNewEpisode(it)) 1 else 0 }
                .thenComparator { a, b -> compareInGroup(a, b, today) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.name }
                .thenBy { it.title.id },
        )
    }

    private fun groupOf(item: FavouriteItem, today: LocalDate): Group = when {
        isNew(item, today) -> Group.NEW
        upcomingDate(item) != null -> Group.UPCOMING
        else -> Group.OTHER
    }

    /** Only a show with a NEW episode can have it watched; the flag of any other item is ignored. */
    private fun isWatchedNewEpisode(item: FavouriteItem): Boolean =
        item.newEpisodeWatched && item.title.kind == TitleKind.TV && item.episodeInfo.newEpisode != null

    /** Shows use the episode rules; movies count as new for 30 days after a full release date. */
    private fun isNew(item: FavouriteItem, today: LocalDate): Boolean {
        if (item.title.kind == TitleKind.TV) return item.episodeInfo.newEpisode != null
        val release = release(item.title) ?: return false
        if (release.yearOnly) return false
        val age = ChronoUnit.DAYS.between(release.date, today)
        return age in 0..EpisodeInfoResolver.RECENT_WINDOW_DAYS
    }

    /** Next episode date; ended shows cannot be upcoming. */
    private fun upcomingDate(item: FavouriteItem): LocalDate? =
        if (item.title.isEnded) null else item.episodeInfo.upcoming?.date

    /** When it came out: latest aired episode, else premiere date, else the year as 1 January. */
    private fun releaseDate(item: FavouriteItem): LocalDate? =
        item.episodeInfo.latestAiredDate ?: release(item.title)?.date

    private fun compareInGroup(a: FavouriteItem, b: FavouriteItem, today: LocalDate): Int {
        if (groupOf(a, today) == Group.UPCOMING) return compareDates(upcomingDate(a), upcomingDate(b), soonestFirst = true)
        return compareDates(releaseDate(a), releaseDate(b), soonestFirst = false)
    }

    /** Orders two dates; a missing date is always last. */
    private fun compareDates(a: LocalDate?, b: LocalDate?, soonestFirst: Boolean): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        soonestFirst -> a.compareTo(b)
        else -> b.compareTo(a)
    }

    private fun release(title: Title): Release? {
        parseFullDate(title.premiered)?.let { return Release(it, yearOnly = false) }
        val year = title.premiered?.take(YEAR_LENGTH)?.toIntOrNull() ?: title.year ?: return null
        return Release(LocalDate.of(year, 1, 1), yearOnly = true)
    }

    private fun parseFullDate(text: String?): LocalDate? =
        try {
            text?.let { LocalDate.parse(it) }
        } catch (notADate: DateTimeParseException) {
            null
        }

    private const val YEAR_LENGTH = 4
}
