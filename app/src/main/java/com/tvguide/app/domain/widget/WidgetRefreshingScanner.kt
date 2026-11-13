package com.tvguide.app.domain.widget

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.scan.TitleScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Wraps the real scanner: after a TV scan that really fetched fresh data (so the network was allowed; a movie scan does not touch
 * episodes) the episodes of Liked shows are saved for the widget and the widget is redrawn. This runs in [scope], not inside the scan, so Home
 * is never kept waiting; a failure here never fails the scan.
 */
class WidgetRefreshingScanner(
    private val delegate: TitleScanner,
    private val saver: LikedEpisodesSaver,
    private val updater: WidgetUpdater,
    private val scope: CoroutineScope,
) : TitleScanner by delegate {
    override suspend fun scan(kind: TitleKind, filters: Filters): ScanOutcome {
        val outcome = delegate.scan(kind, filters)
        if (kind == TitleKind.TV && outcome.status == ScanStatus.Fresh) scope.launch { refreshWidget() }
        return outcome
    }

    private suspend fun refreshWidget() {
        try {
            saver.refresh()
            updater.updateAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // The widget keeps its previous content; the next scan or daily check tries again.
        }
    }
}
