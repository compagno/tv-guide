package com.tvguide.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.notify.AlertSchedule
import com.tvguide.app.domain.notify.NewEpisodeJob
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Runs at the owner's notification time: one last check (Wi-Fi rule, a failure is ignored), then ONE grouped
 * notification for every new episode that was held. Tomorrow's run is always planned, whatever happened here.
 */
@HiltWorker
class AlertDeliveryWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val job: NewEpisodeJob,
    private val preferences: UserPreferencesStore,
    private val rescheduler: WorkManagerAlertRescheduler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            checkAndDeliver()
        } finally {
            // Why finally: the chain of daily runs must never break, even when the check or the delivery failed.
            planNextRun()
        }
        return Result.success()
    }

    private suspend fun checkAndDeliver() {
        try {
            job.collect()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // The check is a bonus here; what was found earlier is still delivered.
        }
        try {
            job.deliver { alerts -> NewEpisodeNotifier.show(context, alerts) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // Held alerts stay pending and come with the next alert.
        }
    }

    /** APPEND: this worker is running now, a plain replace would cancel it. An unreadable setting falls back to the default time. */
    private suspend fun planNextRun() {
        val time = try {
            preferences.preferences.first().notificationTime
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            AlertSchedule.DEFAULT_TIME
        }
        rescheduler.plan(time, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }
}

/** Plans [AlertDeliveryWorker] for the next occurrence of the chosen time (the phone's local time). */
class WorkManagerAlertRescheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : AlertRescheduler {
    override fun reschedule(time: LocalTime) = plan(time, ExistingWorkPolicy.REPLACE)

    override fun ensurePlanned(time: LocalTime) = plan(time, ExistingWorkPolicy.KEEP)

    /** Enqueues the one unique job; [policy] decides what happens to an earlier plan. */
    fun plan(time: LocalTime, policy: ExistingWorkPolicy) {
        val delay = AlertSchedule.delayUntilNextAlert(clock.instant(), clock.zone, time)
        val request = OneTimeWorkRequestBuilder<AlertDeliveryWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    private companion object {
        const val WORK_NAME = "alert_delivery"
    }
}
