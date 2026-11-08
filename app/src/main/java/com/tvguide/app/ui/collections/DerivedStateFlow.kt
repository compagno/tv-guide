package com.tvguide.app.ui.collections

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * A [StateFlow] whose [value] is worked out from other state holders every time it is read, so it is never behind them
 * (a typed letter or a ticked row shows at once, without waiting for a flow to be collected). [changes] must emit
 * whenever one of the sources changes (a StateFlow emits its current value when collected, which gives the first value).
 */
internal class DerivedStateFlow<T>(
    private val changes: Flow<Unit>,
    private val compute: () -> T,
) : StateFlow<T> {
    override val value: T get() = compute()

    override val replayCache: List<T> get() = listOf(value)

    override suspend fun collect(collector: FlowCollector<T>): Nothing {
        changes.map { compute() }.distinctUntilChanged().collect(collector)
        awaitCancellation()
    }
}
