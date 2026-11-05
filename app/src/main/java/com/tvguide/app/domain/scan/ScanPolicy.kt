package com.tvguide.app.domain.scan

import java.time.Duration
import java.time.Instant

/** The rules for when a scan may touch the network. */
object ScanPolicy {
    /** A request fetched less than this long ago is not fetched again. */
    val MIN_INTERVAL: Duration = Duration.ofHours(24)

    /**
     * Decides what to do for the planned [requests].
     * Not on Wi-Fi always wins (saved data only). Otherwise only requests that were never fetched,
     * or fetched [MIN_INTERVAL] or longer ago, are returned in [ScanDecision.Fetch].
     * When nothing is stale the answer is saved data with reason SCANNED_RECENTLY.
     */
    fun decide(
        requests: List<ScanRequest>,
        lastScans: Map<ScanRequest, Instant>,
        now: Instant,
        onWifi: Boolean,
    ): ScanDecision {
        if (!onWifi) return ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI)
        val stale = requests.filter { isStale(lastScans[it], now) }
        return if (stale.isEmpty()) ScanDecision.UseSavedData(SavedDataReason.SCANNED_RECENTLY)
        else ScanDecision.Fetch(stale)
    }

    private fun isStale(lastScan: Instant?, now: Instant): Boolean =
        lastScan == null || Duration.between(lastScan, now) >= MIN_INTERVAL
}
