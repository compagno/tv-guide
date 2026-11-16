package com.tvguide.app.testutil

import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.notify.NewEpisodeAlert
import com.tvguide.app.domain.notify.PendingAlerts
import java.time.LocalTime

/** In-memory [PendingAlerts]: keeps insertion order and ignores a second alert for the same show and episode. */
class InMemoryPendingAlerts : PendingAlerts {
    private val items = mutableListOf<NewEpisodeAlert>()

    private fun keyOf(alert: NewEpisodeAlert) = alert.title.id to alert.episode

    override suspend fun add(alerts: List<NewEpisodeAlert>) {
        alerts.filter { new -> items.none { keyOf(it) == keyOf(new) } }.forEach { items += it }
    }

    override suspend fun all(): List<NewEpisodeAlert> = items.toList()

    override suspend fun remove(alerts: List<NewEpisodeAlert>) {
        val gone = alerts.map(::keyOf).toSet()
        items.removeAll { keyOf(it) in gone }
    }
}

/** Remembers the times it was asked to plan. */
class FakeAlertRescheduler : AlertRescheduler {
    /** Times passed to [reschedule] (the owner changed the time). */
    val times = mutableListOf<LocalTime>()

    /** Times passed to [ensurePlanned] (app start, daily safety net). */
    val ensured = mutableListOf<LocalTime>()

    override fun reschedule(time: LocalTime) {
        times += time
    }

    override fun ensurePlanned(time: LocalTime) {
        ensured += time
    }
}
