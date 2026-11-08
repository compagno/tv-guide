package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Title

/** What a press on a refresh icon did. */
sealed interface RefreshOutcome {
    /** The row now shows [newCount] titles it did not show before. */
    data class Updated(val newCount: Int) : RefreshOutcome {
        /** Shown for a moment as the row subtitle. */
        val subtitle: String get() = "Updated - $newCount new suggestion" + if (newCount == 1) "" else "s"
    }

    /** Nothing else to show (small pool); the row stays as it is. */
    data object NoOtherSuggestions : RefreshOutcome {
        /** Shown in a snackbar. */
        const val MESSAGE = "No other suggestions right now"
    }
}

/** Refresh for the Because rows and the For you row: they page through their whole ranked pool. */
object RowRefresh {
    /**
     * The next [pageSize] titles of [pool]: it continues right after the last of [shown] and wraps around to the
     * start. Starts at the best title when [shown] is empty or no longer in the pool. Null when the pool fits in one set.
     */
    fun next(pool: List<Title>, shown: List<Title>, pageSize: Int): List<Title>? {
        val titles = pool.distinctBy { it.id }
        if (titles.size <= pageSize) return null
        val lastShown = shown.lastOrNull { shownTitle -> titles.any { it.id == shownTitle.id } }
        val start = if (lastShown == null) 0 else titles.indexOfFirst { it.id == lastShown.id } + 1
        return (0 until pageSize).map { titles[(start + it) % titles.size] }
    }
}
