package com.tvguide.app.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.util.TimeZone

/** The app clock follows a time zone change of the phone while the app is running. */
class SystemZoneClockTest {
    private val original = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(original)

    @Test
    fun `the zone follows the phone's current zone each time it is asked`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))
        assertEquals(ZoneId.of("Pacific/Auckland"), SystemZoneClock.zone)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        assertEquals(ZoneId.of("America/Los_Angeles"), SystemZoneClock.zone)
    }
}
