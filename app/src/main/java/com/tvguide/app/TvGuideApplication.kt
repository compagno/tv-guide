package com.tvguide.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tvguide.app.work.NewEpisodeNotifier
import com.tvguide.app.work.NewEpisodeScheduler
import com.tvguide.app.widget.WidgetRefreshScheduler
import dagger.hilt.android.HiltAndroidApp
import java.time.Clock
import javax.inject.Inject

/** Application class: starts Hilt, schedules the always-on new-episode check and keeps the home widget up to date. */
@HiltAndroidApp
class TvGuideApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var clock: Clock

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NewEpisodeNotifier.createChannel(this)
        NewEpisodeScheduler.schedule(this)
        // Home screen widget: plan the refresh at the next midnight. (The like and watched watcher starts with the
        // activity, see MainActivity: starting database work here would also run in every Robolectric test.)
        WidgetRefreshScheduler.scheduleAtMidnight(this, clock)
    }
}
