package com.tvguide.app.domain.widget

import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Redraws every placed widget (implemented with Glance). */
interface WidgetUpdater {
    suspend fun updateAll()
}

/**
 * Redraws the widget whenever the Liked set or the watched marks change (never at start-up). A show that was just
 * liked first gets its episodes saved ([LikedEpisodesSaver.refresh] for that ONE show), so it shows up at once.
 * A problem in saving or drawing is ignored, so one failure never stops the watching.
 */
class WidgetRefreshWatcher(
    private val taste: TasteRepository,
    private val watched: WatchedEpisodes,
    private val updater: WidgetUpdater,
    private val saver: LikedEpisodesSaver,
) {
    /** Collects until cancelled. */
    suspend fun run() = supervisorScope {
        // Why a separate coroutine for saving: a slow download must never delay the redraw of a later un-like or un-mark.
        // Why supervisorScope: a save that fails in an unexpected way must not cancel its parent and kill the watcher.
        val saving = this
        var previousLikedIds: Set<String>? = null
        combine(taste.observeIds(Taste.LIKED), watched.watched) { likedIds, marks -> likedIds to marks }
            .distinctUntilChanged()
            .collect { (likedIds, _) ->
                val before = previousLikedIds
                previousLikedIds = likedIds
                if (before == null) return@collect // the first value is just the state at start-up, nothing changed yet
                val newlyLiked = likedIds - before
                if (newlyLiked.isEmpty()) redraw() else saving.launch { saveEpisodesOf(newlyLiked); redraw() }
            }
    }

    private suspend fun saveEpisodesOf(ids: Set<String>) {
        try {
            taste.observe(TitleKind.TV, Taste.LIKED).first().filter { it.id in ids }.forEach { saver.refresh(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // The show just appears after the next scan or daily check instead.
        }
    }

    private suspend fun redraw() {
        try {
            updater.updateAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // The widget keeps its old content until the next change.
        }
    }
}

/** When the daily refresh runs: at the next local midnight, because upcoming turns into NEW on a new date. */
object WidgetRefreshSchedule {
    /** Time from [now] to the next midnight in [zone]; exactly at midnight it is a full day (never zero). */
    fun delayUntilNextRefresh(now: Instant, zone: ZoneId): Duration {
        val local = now.atZone(zone)
        val nextMidnight = local.toLocalDate().plusDays(1).atStartOfDay(zone)
        return Duration.between(local, nextMidnight)
    }
}
