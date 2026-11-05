package com.tvguide.app.domain.notify

import com.tvguide.app.domain.scan.NetworkStatus

/** What a background run did. */
enum class NewEpisodeJobResult { SKIPPED_NOT_ON_WIFI, DONE }

/**
 * One background run: checks for new episodes only on Wi-Fi (strict, same rule as scans) and marks
 * only alerts that were really shown. A skipped run is a normal "success": the next daily run tries again.
 */
class NewEpisodeJob(
    private val checker: NewEpisodeChecker,
    private val network: NetworkStatus,
) {
    /** [show] posts one notification and returns true if it was really shown. */
    suspend fun run(show: (NewEpisodeAlert) -> Boolean): NewEpisodeJobResult {
        if (!network.isOnWifi()) return NewEpisodeJobResult.SKIPPED_NOT_ON_WIFI
        for (alert in checker.findNewAlerts()) {
            if (show(alert)) checker.markNotified(alert)
        }
        return NewEpisodeJobResult.DONE
    }
}
