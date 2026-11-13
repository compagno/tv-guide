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
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.notify.NewEpisodeAlert
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NewEpisodeJobResult
import com.tvguide.app.domain.widget.LikedEpisodesSaver
import com.tvguide.app.domain.widget.WidgetUpdater
import dagger.assisted.Assisted
import kotlinx.coroutines.CancellationException
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Background check (always on): once a day, on Wi-Fi (or on any connection when the Settings mobile-data switch is on),
 * looks for new episodes of liked shows and posts one notification per new episode. Users can switch notifications off in Android settings.
 */
@HiltWorker
class NewEpisodeWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val job: NewEpisodeJob,
    private val likedEpisodesSaver: LikedEpisodesSaver,
    private val widgetUpdater: WidgetUpdater,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            // Not on Wi-Fi: the job does nothing and we report success (no retry; the next daily run tries again).
            // Only alerts that were really shown are remembered; without permission they stay pending.
            val result = job.run { alert -> NewEpisodeNotifier.show(context, alert) }
            // The widget reads saved data only: after a real check (not a skipped one) save the episodes and redraw it.
            if (result == NewEpisodeJobResult.DONE) refreshWidget()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled // WorkManager stopped us: do not turn that into a retry
        } catch (problem: Exception) {
            Result.retry()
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

/** Creates the notification channel and posts new-episode notifications. */
object NewEpisodeNotifier {
    private const val CHANNEL_ID = "new_episodes"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "New episodes", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Tells you when a liked show has a new episode"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Posts the notification; returns false (and shows nothing) when the notification permission is missing. */
    fun show(context: Context, alert: NewEpisodeAlert): Boolean {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return false
        val open = android.app.PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("New episode: ${alert.title.name}")
            .setContentText(EpisodeInfoFormatter.badge(alert.episode) + " is out now")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // One notification per episode: the id is derived from the title and episode.
        val id = (alert.title.id + alert.episode).hashCode()
        NotificationManagerCompat.from(context).notify(id, notification)
        return true
    }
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
