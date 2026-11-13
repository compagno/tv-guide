package com.tvguide.app.widget

import android.content.Context
import com.tvguide.app.domain.widget.WidgetItemsProvider
import com.tvguide.app.domain.widget.WidgetUpdater
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Glance widgets and receivers are not created by Hilt, so they fetch what they need through this entry point. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun itemsProvider(): WidgetItemsProvider
    fun updater(): WidgetUpdater

    companion object {
        fun from(context: Context): WidgetEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
    }
}
