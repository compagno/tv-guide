package com.tvguide.app.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import java.time.Clock

/**
 * Entry point Android uses for the widget. Besides normal updates it reacts to a changed date, clock or time zone
 * (the daily refresh is also planned with WorkManager; this covers the user changing the clock).
 */
class TvGuideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TvGuideWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in CLOCK_ACTIONS) WidgetRefreshScheduler.refreshNow(context)
    }

    /** The first widget was placed: start the daily refresh. */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.scheduleAtMidnight(context, Clock.systemDefaultZone())
    }

    private companion object {
        val CLOCK_ACTIONS = setOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
    }
}
