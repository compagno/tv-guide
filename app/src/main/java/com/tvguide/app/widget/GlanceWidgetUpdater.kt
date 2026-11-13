package com.tvguide.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.tvguide.app.domain.widget.WidgetUpdater

/** Redraws every placed [TvGuideWidget]. Does nothing when no widget is placed. */
class GlanceWidgetUpdater(private val context: Context) : WidgetUpdater {
    override suspend fun updateAll() {
        TvGuideWidget().updateAll(context)
    }
}
