package com.tvguide.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.tvguide.app.domain.widget.WidgetRefreshSignal
import com.tvguide.app.domain.widget.WidgetUpdater

/** Redraws every placed [TvGuideWidget]. Does nothing when no widget is placed. */
class GlanceWidgetUpdater(private val context: Context, private val signal: WidgetRefreshSignal) : WidgetUpdater {
    override suspend fun updateAll() {
        // A widget session that is still alive reloads its content from this signal (see LiveWidgetContent).
        signal.requestRefresh()
        TvGuideWidget().updateAll(context)
    }
}
