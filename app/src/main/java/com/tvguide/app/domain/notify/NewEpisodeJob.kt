package com.tvguide.app.domain.notify

import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What a background check did. */
enum class NewEpisodeJobResult { SKIPPED_NOT_ON_WIFI, DONE }

/**
 * The new-episode work, in two separate steps because the notification is held until the owner's notification time:
 * [collect] (any time of day, Wi-Fi rule) remembers new episodes as pending, [deliver] (at the notification time)
 * shows ONE grouped notification and marks only what was really shown.
 */
class NewEpisodeJob(
    private val checker: NewEpisodeChecker,
    private val network: NetworkStatus,
    private val pending: PendingAlerts,
    private val taste: TasteRepository,
) {
    /** Looks for new episodes of liked shows and holds them as pending. Skips quietly when loading is not allowed. */
    suspend fun collect(): NewEpisodeJobResult {
        if (!network.isOnWifi()) return NewEpisodeJobResult.SKIPPED_NOT_ON_WIFI
        pending.add(checker.findNewAlerts())
        return NewEpisodeJobResult.DONE
    }

    /**
     * Calls [show] ONCE with every pending alert of a show that is still liked; [show] returns true if the notification
     * was really shown. Returns how many alerts were shown (0 when nothing was pending or [show] said no).
     *
     * When [show] says no (for example the notification permission is denied) the pending list is cleared too: the next
     * [collect] finds every episode that was not marked as notified again, so nothing is lost and the list cannot grow.
     */
    suspend fun deliver(show: (List<NewEpisodeAlert>) -> Boolean): Int {
        val held = pending.all()
        if (held.isEmpty()) return 0
        val likedIds = taste.observe(TitleKind.TV, Taste.LIKED).first().map { it.id }.toSet()
        val (wanted, dropped) = held.partition { it.title.id in likedIds }
        val shown = wanted.isNotEmpty() && show(wanted)
        // Why NonCancellable: the notification is already out, so marking it and clearing the list must finish even if
        // the work is cancelled right now; otherwise the same episodes would be announced again.
        withContext(NonCancellable) {
            if (shown) wanted.forEach { checker.markNotified(it) }
            pending.remove(dropped + wanted) // un-liked ones are forgotten; unshown ones are found again by the next collect
        }
        return if (shown) wanted.size else 0
    }
}
