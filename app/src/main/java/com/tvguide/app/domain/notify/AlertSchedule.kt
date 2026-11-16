package com.tvguide.app.domain.notify

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Which day the next alert falls on, for the Settings subtitle "Next alert: today at 18:00". */
enum class AlertDay { TODAY, TOMORROW }

/** Works out when the held new-episode notification is posted next. All times are the phone's local time. */
object AlertSchedule {
    /** The alert time used until the owner picks one. */
    val DEFAULT_TIME: LocalTime = LocalTime.of(18, 0)

    /** Today when [now] is before [time] in [zone]; otherwise tomorrow (exactly at the time counts as passed). */
    fun nextAlertDay(now: Instant, zone: ZoneId, time: LocalTime): AlertDay {
        val local = now.atZone(zone)
        return if (local.isBefore(alertOn(local.toLocalDate(), zone, time))) AlertDay.TODAY else AlertDay.TOMORROW
    }

    /** Time from [now] until the next alert; never zero or negative. */
    fun delayUntilNextAlert(now: Instant, zone: ZoneId, time: LocalTime): Duration {
        val local = now.atZone(zone)
        val day = if (nextAlertDay(now, zone, time) == AlertDay.TODAY) local.toLocalDate() else local.toLocalDate().plusDays(1)
        return Duration.between(local, alertOn(day, zone, time))
    }

    /** The alert moment on [day]. A time that does not exist that day (clocks going forward) moves forward by the gap. */
    private fun alertOn(day: LocalDate, zone: ZoneId, time: LocalTime): ZonedDateTime = day.atTime(time).atZone(zone)
}
