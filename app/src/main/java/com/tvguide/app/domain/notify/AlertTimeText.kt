package com.tvguide.app.domain.notify

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** English texts about the alert time, in the phone's 12 or 24 hour clock format. */
object AlertTimeText {
    /** "18:00" on a 24 hour clock, "6:00 PM" on a 12 hour clock. */
    fun clock(time: LocalTime, is24Hour: Boolean): String =
        (if (is24Hour) HOUR_24 else HOUR_12).format(time)

    /** "Next alert: today at 18:00" or "Next alert: tomorrow at 6:00 PM". */
    fun nextAlert(day: AlertDay, time: LocalTime, is24Hour: Boolean): String {
        val dayText = if (day == AlertDay.TODAY) "today" else "tomorrow"
        return "Next alert: $dayText at ${clock(time, is24Hour)}"
    }

    /** The short confirmation after OK in the time picker: "Alerts will arrive at 18:00". */
    fun confirmation(time: LocalTime, is24Hour: Boolean): String = "Alerts will arrive at ${clock(time, is24Hour)}"

    private val HOUR_24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val HOUR_12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
}
