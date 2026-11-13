package com.tvguide.app.domain.widget

import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.taste.TasteRepository
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Redraws every placed widget (implemented with Glance later). */
interface WidgetUpdater {
    suspend fun updateAll()
}

/** Calls [WidgetUpdater.updateAll] whenever the Liked set or the watched marks change. Never at start-up. */
class WidgetRefreshWatcher(
    private val taste: TasteRepository,
    private val watched: WatchedEpisodes,
    private val updater: WidgetUpdater,
) {
    /** Collects until cancelled. */
    suspend fun run() {
        // stub: red-first
    }
}

/** When the daily refresh runs: at the next local midnight, because upcoming turns into NEW on a new date. */
object WidgetRefreshSchedule {
    /** Time from [now] to the next midnight in [zone]; exactly at midnight it is a full day (never zero). */
    fun delayUntilNextRefresh(now: Instant, zone: ZoneId): Duration = Duration.ZERO // stub: red-first
}
