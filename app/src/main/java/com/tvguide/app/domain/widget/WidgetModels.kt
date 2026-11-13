package com.tvguide.app.domain.widget

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Why a title is on the widget: an episode aired in the last 7 days (NEW) or a dated future episode (UPCOMING). */
enum class WidgetItemKind { NEW, UPCOMING }

/**
 * One widget row: poster, title and ONE chip. [chip] is "NEW" or the short English date of the upcoming episode,
 * e.g. "Fri 21 Nov". [watched] is true when the NEW episode is marked watched (drawn dimmer, sorted last among NEW).
 */
data class WidgetItem(
    val titleId: String,
    val titleName: String,
    val posterUrl: String?,
    val kind: WidgetItemKind,
    val chip: String,
    val watched: Boolean = false,
)

/** What the widget draws: at most [MAX_ITEMS] [items] plus the real number of qualifying titles in [totalCount]. */
data class WidgetContent(val items: List<WidgetItem>, val totalCount: Int = items.size) {
    /** True when the list must scroll: only with more than one item (one item is just shown). */
    val scrolls: Boolean get() = false // stub: red-first

    /** How many qualifying titles do not fit; the widget shows "+N more" (which opens the app) when above 0. */
    val moreCount: Int get() = totalCount - items.size

    companion object {
        const val MAX_ITEMS = 10
    }
}

/** Chip text of an UPCOMING row. Widget only: no year (the detail screen's `EpisodeDateText` keeps the year). */
object WidgetDateText {
    /** "Fri 21 Nov": always English, whatever language the device uses. */
    fun chip(date: LocalDate): String = FORMAT.format(date)

    // Locale.ENGLISH on purpose: the whole app is English, whatever the device language is.
    private val FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
}
