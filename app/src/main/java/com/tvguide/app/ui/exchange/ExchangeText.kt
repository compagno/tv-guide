package com.tvguide.app.ui.exchange

import com.tvguide.app.domain.exchange.LastExport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Wording of dates on the Export and import page. Always English, like the other dates in the app. */
object ExchangeText {
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** "Last export: today 14:32 - 17 titles" (or "yesterday ...", or the date). [now] and [zone] decide what "today" is. */
    fun lastExport(last: LastExport, now: Instant, zone: ZoneId): String {
        val moment = last.at.atZone(zone)
        val today = LocalDate.ofInstant(now, zone)
        val day = when (moment.toLocalDate()) {
            today -> "today"
            today.minusDays(1) -> "yesterday"
            else -> moment.format(dayFormat)
        }
        return "Last export: $day ${moment.format(timeFormat)} - ${titlesText(last.titleCount)}"
    }

    /** "Exported 6 Nov 2026 - 10 titles" on the Import sheet; just the count when the file has no date. */
    fun fileDetails(exportedAt: Instant?, titleCount: Int, zone: ZoneId): String =
        if (exportedAt == null) titlesText(titleCount)
        else "Exported ${exportedAt.atZone(zone).format(dayFormat)} - ${titlesText(titleCount)}"

    /** "3 lists and 2 collections selected": a part with zero is left out. */
    fun selectionSummary(lists: Int, collections: Int): String {
        val parts = listOfNotNull(
            if (lists > 0) "$lists ${if (lists == 1) "list" else "lists"}" else null,
            if (collections > 0) "$collections ${if (collections == 1) "collection" else "collections"}" else null,
        )
        return parts.joinToString(" and ") + " selected"
    }

    /** Subtitle of the "Collections" parent row: "All 4 collections" or "2 of 4 selected". */
    fun collectionsParentSubtitle(selected: Int, total: Int): String =
        if (selected == total) "All $total ${if (total == 1) "collection" else "collections"}" else "$selected of $total selected"
}
