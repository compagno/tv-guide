package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

/** One saved title with what is known about its dates: [episodes] of a show (empty for movies). */
data class CalendarSource(val title: Title, val isLiked: Boolean, val episodes: List<Episode> = emptyList())

/** What a release is: a normal episode, the first episode of a series, or a movie. */
enum class ReleaseKind { EPISODE, NEW_SERIES, MOVIE }

/** One thing that comes out on one day: an episode or a movie. [episode] is null for movies. */
data class Release(
    val title: Title,
    val isLiked: Boolean,
    val date: LocalDate,
    val episode: EpisodeRef?,
    val episodeName: String?,
    val kind: ReleaseKind,
) {
    /** True on the release day and after it. */
    fun isOut(today: LocalDate): Boolean = !date.isAfter(today)
}

/** The releases of one day, split like the day panel: Liked titles first, then "More to watch". */
data class DayReleases(val liked: List<Release>, val moreToWatch: List<Release>) {
    val total: Int get() = liked.size + moreToWatch.size
}

/** A dot on a grid cell: accent for Liked, secondary for others; dimmed when [isOut]. */
data class MarkerDot(val isLiked: Boolean, val isOut: Boolean)

/** What a grid cell shows: at most [ReleaseCalendar.MAX_DOTS] dots and "+[extra]" for the rest. */
data class DayMarkers(val dots: List<MarkerDot>, val extra: Int)

/** The calendar rules, all on plain data so they are easy to test. */
object ReleaseCalendar {
    const val MAX_DOTS = 3

    /** How far back the owner can browse. */
    private const val MONTHS_BACK = 6L

    /** Every dated episode (TV) or release date (movies) of the titles in [section]. Sorted by date. */
    fun releases(sources: List<CalendarSource>, section: TitleKind): List<Release> =
        sources.filter { it.title.kind == section }.flatMap { releasesOf(it) }.sortedBy { it.date }

    private fun releasesOf(source: CalendarSource): List<Release> =
        if (source.title.kind == TitleKind.MOVIE) {
            listOfNotNull(movieRelease(source))
        } else {
            source.episodes.mapNotNull { episodeRelease(source, it) }
        }

    private fun movieRelease(source: CalendarSource): Release? {
        val date = parseDate(source.title.premiered) ?: return null
        return Release(source.title, source.isLiked, date, episode = null, episodeName = null, kind = ReleaseKind.MOVIE)
    }

    private fun episodeRelease(source: CalendarSource, episode: Episode): Release? {
        val date = episode.airdate ?: return null
        val kind = if (episode.season == 1 && episode.number == 1) ReleaseKind.NEW_SERIES else ReleaseKind.EPISODE
        return Release(source.title, source.isLiked, date, EpisodeRef(episode.season, episode.number), episode.name, kind)
    }

    private fun parseDate(text: String?): LocalDate? = try {
        text?.let { LocalDate.parse(it) }
    } catch (_: DateTimeParseException) {
        null
    }

    /** What the filters leave: Liked titles always stay, the others must match (movies have no service filter). */
    fun visible(releases: List<Release>, filters: Filters): List<Release> =
        releases.filter { it.isLiked || filters.forKind(it.title.kind).matches(it.title) }

    /** The releases on [date], grouped and sorted by name (case-insensitive), then by episode. */
    fun onDay(releases: List<Release>, date: LocalDate): DayReleases {
        val ofDay = releases.filter { it.date == date }.sortedWith(BY_NAME_THEN_EPISODE)
        return DayReleases(liked = ofDay.filter { it.isLiked }, moreToWatch = ofDay.filterNot { it.isLiked })
    }

    /** How many releases on [date] the [filters] hide. */
    fun hiddenCount(all: List<Release>, filters: Filters, date: LocalDate): Int =
        all.count { it.date == date } - visible(all, filters).count { it.date == date }

    /** The dots for [date]: Liked first, at most [MAX_DOTS], the rest counted in `extra`. */
    fun markers(releases: List<Release>, date: LocalDate, today: LocalDate): DayMarkers {
        val ofDay = releases.filter { it.date == date }.sortedByDescending { it.isLiked }
        val dots = ofDay.take(MAX_DOTS).map { MarkerDot(it.isLiked, it.isOut(today)) }
        return DayMarkers(dots, extra = (ofDay.size - MAX_DOTS).coerceAtLeast(0))
    }

    /** The oldest month the owner can open: six months before the current one. */
    fun earliestMonth(today: LocalDate): YearMonth = YearMonth.from(today).minusMonths(MONTHS_BACK)

    /** True when [shown] is later than [earliestMonth]. */
    fun canGoPrevious(shown: YearMonth, today: LocalDate): Boolean = shown.isAfter(earliestMonth(today))

    /** The first month after [after] that has a release, or null. */
    fun nextMonthWithReleases(releases: List<Release>, after: YearMonth): YearMonth? =
        releases.map { YearMonth.from(it.date) }.filter { it.isAfter(after) }.minOrNull()

    private val BY_NAME_THEN_EPISODE = compareBy<Release>(
        { it.title.name.lowercase() }, { it.title.id }, { it.episode?.season ?: 0 }, { it.episode?.number ?: 0 },
    )
}
