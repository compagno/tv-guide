package com.tvguide.app.domain.notify

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

/** The alert time as the phone's clock shows it: 24 hour "18:00" or 12 hour "6:00 PM" (always English). */
class AlertTimeTextTest {
    @Test
    fun `24 hour clock pads the hour`() {
        assertEquals("18:00", AlertTimeText.clock(LocalTime.of(18, 0), is24Hour = true))
        assertEquals("06:05", AlertTimeText.clock(LocalTime.of(6, 5), is24Hour = true))
        assertEquals("00:00", AlertTimeText.clock(LocalTime.MIDNIGHT, is24Hour = true))
    }

    @Test
    fun `12 hour clock has no padded hour and AM or PM`() {
        assertEquals("6:00 PM", AlertTimeText.clock(LocalTime.of(18, 0), is24Hour = false))
        assertEquals("6:05 AM", AlertTimeText.clock(LocalTime.of(6, 5), is24Hour = false))
    }

    @Test
    fun `12 hour clock shows midnight and noon as 12`() {
        assertEquals("12:00 AM", AlertTimeText.clock(LocalTime.MIDNIGHT, is24Hour = false))
        assertEquals("12:30 PM", AlertTimeText.clock(LocalTime.of(12, 30), is24Hour = false))
    }

    @Test
    fun `the Settings subtitle says today or tomorrow`() {
        assertEquals("Next alert: today at 18:00", AlertTimeText.nextAlert(AlertDay.TODAY, LocalTime.of(18, 0), true))
        assertEquals("Next alert: tomorrow at 6:00 PM", AlertTimeText.nextAlert(AlertDay.TOMORROW, LocalTime.of(18, 0), false))
    }

    @Test
    fun `the confirmation names the time in the phone's format`() {
        assertEquals("Alerts will arrive at 18:00", AlertTimeText.confirmation(LocalTime.of(18, 0), true))
        assertEquals("Alerts will arrive at 7:30 AM", AlertTimeText.confirmation(LocalTime.of(7, 30), false))
    }
}
