package com.tvguide.app.domain.notify

/**
 * New episodes that were found by a check but are held until the notification time. Survives app restarts, because the
 * check and the notification are separate background runs.
 */
interface PendingAlerts {
    /** Adds [alerts]; an alert that is already pending (same show and episode) is not added twice. */
    suspend fun add(alerts: List<NewEpisodeAlert>)

    /** Everything held, oldest first. */
    suspend fun all(): List<NewEpisodeAlert>

    /** Forgets [alerts] (they were shown, or are no longer wanted). */
    suspend fun remove(alerts: List<NewEpisodeAlert>)
}
