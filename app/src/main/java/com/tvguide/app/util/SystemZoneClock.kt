package com.tvguide.app.util

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The system clock that asks the phone for its time zone EVERY time (`Clock.systemDefaultZone()` remembers the zone from
 * the moment it was created). So "today" stays right after the owner travels or changes the time zone while the app lives on.
 */
object SystemZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
