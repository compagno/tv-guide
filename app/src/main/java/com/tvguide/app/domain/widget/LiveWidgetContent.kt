package com.tvguide.app.domain.widget

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest

/**
 * Counts redraw requests. Glance keeps a widget session alive for a while and an update inside that session does not
 * run the loading code again, so the widget watches this signal and reloads its content on every request.
 */
class WidgetRefreshSignal {
    private val count = MutableStateFlow(0)

    /** Goes up by one on every [requestRefresh]. */
    val requests: StateFlow<Int> get() = count

    /** Asks every live widget to reload what it shows. */
    fun requestRefresh() {
        count.value++
    }
}

/** The widget content as a flow: loaded once at the start and again after every refresh request. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveWidgetContent(
    private val provider: WidgetItemsProvider,
    private val signal: WidgetRefreshSignal,
) {
    /** Emits the current content now and a fresh load after every [WidgetRefreshSignal.requestRefresh]; never completes. */
    val content: Flow<WidgetContent> get() = signal.requests.mapLatest { provider.load() }
}
