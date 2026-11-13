package com.tvguide.app.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** A scope that lives as long as the app process, for work that must outlive any screen (widget refreshes). */
class AppScope(val scope: CoroutineScope) {
    private val started = AtomicBoolean(false)

    /** Starts [block] in the app scope the first time this is called; later calls (new activity after rotation) do nothing. */
    fun launchOnce(block: suspend () -> Unit) {
        if (started.compareAndSet(false, true)) scope.launch { block() }
    }
}
