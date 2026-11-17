package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Filters
import java.time.LocalDate
import java.time.YearMonth

/** "What to add" in the Add to calendar sheet. */
enum class ExportScope {
    /** Only Liked titles; filters are ignored. */
    LIKED_ONLY,

    /** Also "More to watch", with the filters applied. */
    EVERYTHING_SHOWN;

    companion object {
        val DEFAULT = LIKED_ONLY
    }
}

/** "Period" in the Add to calendar sheet. */
enum class ExportPeriod {
    /** The whole month on screen. */
    SHOWN_MONTH,

    /** From today up to, not including, the same day three months later. */
    NEXT_THREE_MONTHS;

    companion object {
        val DEFAULT = SHOWN_MONTH
    }
}

/** Chooses which releases go into the calendar file. */
object CalendarExport {
    private const val MONTHS_AHEAD = 3L

    /** The releases for the chosen [scope] and [period], sorted by date. [releases] are all releases of the section, unfiltered. */
    fun select(
        releases: List<Release>,
        scope: ExportScope,
        period: ExportPeriod,
        shownMonth: YearMonth,
        today: LocalDate,
        filters: Filters,
    ): List<Release> {
        val byScope = if (scope == ExportScope.LIKED_ONLY) releases.filter { it.isLiked } else ReleaseCalendar.visible(releases, filters)
        val inPeriod = when (period) {
            ExportPeriod.SHOWN_MONTH -> byScope.filter { YearMonth.from(it.date) == shownMonth }
            ExportPeriod.NEXT_THREE_MONTHS -> byScope.filter { !it.date.isBefore(today) && it.date.isBefore(today.plusMonths(MONTHS_AHEAD)) }
        }
        return inPeriod.sortedBy { it.date }
    }

    /** How many events [select] gives (shown live in the sheet). */
    fun count(
        releases: List<Release>,
        scope: ExportScope,
        period: ExportPeriod,
        shownMonth: YearMonth,
        today: LocalDate,
        filters: Filters,
    ): Int = select(releases, scope, period, shownMonth, today, filters).size
}
