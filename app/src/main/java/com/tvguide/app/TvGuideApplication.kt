package com.tvguide.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tvguide.app.work.NewEpisodeNotifier
import com.tvguide.app.work.NewEpisodeScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** Application class: starts Hilt and schedules the always-on new-episode check. */
@HiltAndroidApp
class TvGuideApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NewEpisodeNotifier.createChannel(this)
        NewEpisodeScheduler.schedule(this)
    }
}
