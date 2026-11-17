package com.tvguide.app.domain.calendar

import java.time.LocalDate

/** One all-day event as plain data. [dayAfterLast] is exclusive (an event on the 21st ends on the 22nd). */
data class CalendarEventData(
    val title: String,
    val description: String,
    val firstDay: LocalDate,
    val dayAfterLast: LocalDate,
    val isAllDay: Boolean,
) {
    companion object {
        /** The event for [release]: same wording as the .ics file. */
        fun of(release: Release) = CalendarEventData(
            title = ReleaseText.summary(release),
            description = ReleaseText.description(release),
            firstDay = release.date,
            dayAfterLast = release.date.plusDays(1),
            isAllDay = true,
        )
    }
}
