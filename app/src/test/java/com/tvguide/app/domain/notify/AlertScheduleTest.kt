package com.tvguide.app.domain.notify

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** When the next held notification is posted. The zone is Europe/Berlin (UTC+1 in November, clocks go forward in March). */
class AlertScheduleTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val evening = LocalTime.of(18, 0)

    /** A local Berlin time on 2026-11-16 as an instant. */
    private fun local(hour: Int, minute: Int = 0): Instant =
        ZonedDateTime.of(2026, 11, 16, hour, minute, 0, 0, berlin).toInstant()

    @Test
    fun `the default alert time is 18 00`() {
        assertEquals(LocalTime.of(18, 0), AlertSchedule.DEFAULT_TIME)
    }

    @Test
    fun `before the time the next alert is today`() {
        assertEquals(AlertDay.TODAY, AlertSchedule.nextAlertDay(local(14, 20), berlin, evening))
        assertEquals(AlertDay.TODAY, AlertSchedule.nextAlertDay(local(17, 59), berlin, evening))
    }

    @Test
    fun `exactly at the time or later the next alert is tomorrow`() {
        assertEquals(AlertDay.TOMORROW, AlertSchedule.nextAlertDay(local(18, 0), berlin, evening))
        assertEquals(AlertDay.TOMORROW, AlertSchedule.nextAlertDay(local(23, 59), berlin, evening))
    }

    @Test
    fun `just after midnight the alert of that evening is still today`() {
        assertEquals(AlertDay.TODAY, AlertSchedule.nextAlertDay(local(0, 5), berlin, evening))
    }

    @Test
    fun `the delay is the time left until today's alert`() {
        assertEquals(Duration.ofHours(3).plusMinutes(40), AlertSchedule.delayUntilNextAlert(local(14, 20), berlin, evening))
    }

    @Test
    fun `after the time the delay runs to tomorrow's alert`() {
        assertEquals(Duration.ofHours(22), AlertSchedule.delayUntilNextAlert(local(20, 0), berlin, evening))
    }

    @Test
    fun `exactly at the time the delay is a full day, never zero`() {
        assertEquals(Duration.ofDays(1), AlertSchedule.delayUntilNextAlert(local(18, 0), berlin, evening))
    }

    @Test
    fun `the delay follows the phone's local time across the clocks going forward`() {
        // 2027-03-28 01:30 Berlin: at 02:00 the clocks jump to 03:00, so the 09:00 alert is 6.5 real hours away, not 7.5.
        val before = ZonedDateTime.of(2027, 3, 28, 1, 30, 0, 0, berlin).toInstant()
        assertEquals(Duration.ofHours(6).plusMinutes(30), AlertSchedule.delayUntilNextAlert(before, berlin, LocalTime.of(9, 0)))
    }

    @Test
    fun `on the day the clocks go back the day is 25 hours long`() {
        // 2026-10-25 00:30 Berlin (still summer time) to the 09:00 alert: 8.5 wall-clock hours plus the repeated hour.
        val start = ZonedDateTime.of(2026, 10, 25, 0, 30, 0, 0, berlin).toInstant()
        assertEquals(Duration.ofHours(9).plusMinutes(30), AlertSchedule.delayUntilNextAlert(start, berlin, LocalTime.of(9, 0)))
    }

    @Test
    fun `an alert time inside the spring-forward gap is posted one hour later`() {
        // 02:30 does not exist on 2027-03-28 in Berlin; the rule is "shift forward", so the alert is at 03:30.
        val start = ZonedDateTime.of(2027, 3, 28, 0, 0, 0, 0, berlin).toInstant()
        assertEquals(Duration.ofHours(2).plusMinutes(30), AlertSchedule.delayUntilNextAlert(start, berlin, LocalTime.of(2, 30)))
    }

    @Test
    fun `another zone gives its own local answer for the same instant`() {
        val tokyo = ZoneId.of("Asia/Tokyo") // UTC+9: 14:20 Berlin is 22:20 in Tokyo, after an 18:00 alert
        val now = local(14, 20)
        assertEquals(AlertDay.TODAY, AlertSchedule.nextAlertDay(now, berlin, evening))
        assertEquals(AlertDay.TOMORROW, AlertSchedule.nextAlertDay(now, tokyo, evening))
        assertEquals(Duration.ofHours(19).plusMinutes(40), AlertSchedule.delayUntilNextAlert(now, tokyo, evening))
    }
}
