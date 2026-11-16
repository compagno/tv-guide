package com.tvguide.app.domain.notify

import java.time.LocalTime

/** Plans the background run that posts the held notification at the owner's time (implemented with WorkManager). */
interface AlertRescheduler {
    /** Plans the next alert for [time]; replaces any earlier plan. Used when the owner changes the time. */
    fun reschedule(time: LocalTime)

    /** Plans the next alert for [time] only if none is planned yet (app start, daily safety net); never moves a plan. */
    fun ensurePlanned(time: LocalTime)
}
