package com.tvguide.app.widget

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tvguide.app.domain.widget.WidgetRefreshSchedule
import com.tvguide.app.domain.widget.WidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Clock
import java.time.Duration
import java.util.concurrent.TimeUnit

/**
 * Redraws the widget and plans the next run for the next local midnight, because an UPCOMING episode turns NEW (and an
 * old NEW one drops off) when the date changes. No network: the widget reads saved data only.
 */
@HiltWorker
class WidgetRefreshWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val updater: WidgetUpdater,
    private val clock: Clock,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        updater.updateAll()
        // APPEND: this worker is running now, so a plain replace would cancel it; the next run just follows it.
        WidgetRefreshScheduler.scheduleAtMidnight(context, clock, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

/** Plans [WidgetRefreshWorker]. One unique job, so planning again just replaces the old plan. */
object WidgetRefreshScheduler {
    private const val WORK_NAME = "widget_daily_refresh"

    /** Runs the refresh at the next local midnight. Safe to call on every app start. */
    fun scheduleAtMidnight(context: Context, clock: Clock, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val delay = WidgetRefreshSchedule.delayUntilNextRefresh(clock.instant(), clock.zone)
        enqueue(context, delay, policy)
    }

    /** Runs the refresh now (date or time zone changed); the worker then plans the next midnight. */
    fun refreshNow(context: Context) = enqueue(context, Duration.ZERO, ExistingWorkPolicy.REPLACE)

    private fun enqueue(context: Context, delay: Duration, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }
}
