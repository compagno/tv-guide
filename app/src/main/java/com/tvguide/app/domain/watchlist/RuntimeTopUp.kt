package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.model.Title

/** The rules of the one-off, Wi-Fi-only top-up that fetches the runtime of saved titles that have none. */
object RuntimeTopUp {
    /**
     * Picks at most [limit] titles to fetch: tracked titles (Liked, Watch later) first, then cached ones, each id once.
     * A title whose tracked row already has a runtime is skipped even if its cached copy has none.
     */
    fun select(tracked: List<Title>, cached: List<Title>, limit: Int): List<Title> {
        val alreadyKnown = (tracked + cached).filter { it.runtimeMinutes != null }.map { it.id }.toSet()
        return (tracked + cached)
            .filter { it.runtimeMinutes == null && it.id !in alreadyKnown }
            .distinctBy { it.id }
            .take(limit.coerceAtLeast(0))
    }

    /** Runs once ever, and only when loading is allowed (Wi-Fi, or the mobile-data setting). */
    fun shouldRun(alreadyDone: Boolean, loadingAllowed: Boolean): Boolean = !alreadyDone && loadingAllowed
}
