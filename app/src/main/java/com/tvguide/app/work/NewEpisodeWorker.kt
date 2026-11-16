package com.tvguide.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tvguide.app.MainActivity
import com.tvguide.app.R
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.notify.NewEpisodeAlert
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NewEpisodeJobResult
import com.tvguide.app.domain.notify.NewEpisodeNotificationText
import com.tvguide.app.domain.widget.LikedEpisodesSaver
import com.tvguide.app.domain.widget.WidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Background check (always on): once a day, on Wi-Fi (or on any connection when the Settings mobile-data switch is on),
 * looks for new episodes of liked shows and HOLDS them; [AlertDeliveryWorker] posts them at the owner's notification time. Users can switch notifications off in Android settings.
 */
@HiltWorker
class NewEpisodeWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val job: NewEpisodeJob,
    private val likedEpisodesSaver: LikedEpisodesSaver,
    private val widgetUpdater: WidgetUpdater,
    private val preferences: UserPreferencesStore,
    private val rescheduler: AlertRescheduler,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            // Not on Wi-Fi: the job does nothing and we report success (no retry; the next daily run tries again).
            // New episodes are only HELD here; AlertDeliveryWorker posts them at the notification time.
            val result = job.collect()
            // The widget reads saved data only: after a real check (not a skipped one) save the episodes and redraw it.
            if (result == NewEpisodeJobResult.DONE) refreshWidget()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled // WorkManager stopped us: do not turn that into a retry
        } catch (problem: Exception) {
            Result.retry()
        } finally {
            ensureAlertIsPlanned()
        }
    }

    /** Daily safety net: if the alert-time run was ever lost, it is planned again here (KEEP leaves an existing plan alone). */
    private suspend fun ensureAlertIsPlanned() {
        try {
            rescheduler.ensurePlanned(preferences.preferences.first().notificationTime)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // Nothing to do: the next daily run or the next app start tries again.
        }
    }

    /** A widget problem never fails the check: the widget just shows older data until the next run. */
    private suspend fun refreshWidget() {
        try {
            likedEpisodesSaver.refresh()
            widgetUpdater.updateAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // ignored on purpose, see above
        }
    }
}

/** Creates the notification channel and posts the grouped new-episode notification. */
object NewEpisodeNotifier {
    private const val CHANNEL_ID = "new_episodes"

    /** Creates the channel (Android 8+); safe to call on every app start. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "New episodes", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Tells you when a liked show has a new episode"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Posts ONE notification for all [alerts]; returns false (and shows nothing) when the notification permission is missing. */
    fun show(context: Context, alerts: List<NewEpisodeAlert>): Boolean {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return false
        val open = android.app.PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = NewEpisodeNotificationText.of(alerts)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return true
    }

    /** One grouped notification: a new one replaces the older one instead of piling up. */
    private const val NOTIFICATION_ID = 1001
}

/** Schedules the daily check. Safe to call on every app start; UPDATE makes older installs pick up the CONNECTED constraint. */
object NewEpisodeScheduler {
    private const val WORK_NAME = "new_episode_check"

    fun schedule(context: Context) {
        // Any connection may start the job, because the mobile-data setting can allow mobile data. The job itself checks
        // strict Wi-Fi or the setting and skips quietly (reporting success) when loading is not allowed.
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(1, TimeUnit.DAYS).setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
