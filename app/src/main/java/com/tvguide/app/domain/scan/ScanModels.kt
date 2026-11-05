package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import java.time.Instant

/** One unit of network work. Smaller than a whole section so filters can skip parts. */
sealed interface ScanRequest {
    /** Top TV shows of one streaming service. */
    data class TvService(val service: Service) : ScanRequest

    /** Top movies of one genre. */
    data class MovieGenre(val genre: String) : ScanRequest

    /** Top movies overall (used when no genre filter is set). */
    data object MovieTop : ScanRequest
}

/** Why saved data was shown instead of a fresh scan. */
enum class SavedDataReason { SCANNED_RECENTLY, NOT_ON_WIFI, SCAN_FAILED }

/** Result of asking [ScanPolicy] what to do. */
sealed interface ScanDecision {
    /** Fetch exactly these requests. */
    data class Fetch(val requests: List<ScanRequest>) : ScanDecision

    /** Do not touch the network; show saved data. */
    data class UseSavedData(val reason: SavedDataReason) : ScanDecision
}

/** What the scan did, for the status pill / offline indicator. */
sealed interface ScanStatus {
    data object Fresh : ScanStatus
    data class UsedSavedData(val reason: SavedDataReason) : ScanStatus
}

/** All saved titles of the section (unfiltered) plus how they were obtained. */
data class ScanOutcome(val titles: List<Title>, val status: ScanStatus)

/** Fetches titles for one request. Implementations: TVmaze, Cinemeta. */
interface CatalogSource {
    suspend fun fetch(request: ScanRequest): List<Title>
}

/** Saved titles per section (Room later). */
interface TitleCache {
    suspend fun load(kind: TitleKind): List<Title>
    suspend fun replaceAll(kind: TitleKind, titles: List<Title>)
}

/** When each request was last fetched successfully (Room later). */
interface ScanLog {
    suspend fun lastScans(kind: TitleKind): Map<ScanRequest, Instant>
    suspend fun record(kind: TitleKind, requests: Set<ScanRequest>, at: Instant)
}

/** Tells whether the device is on an unmetered Wi-Fi connection. */
interface NetworkStatus {
    fun isOnWifi(): Boolean
}

/** What the Home screen asks for. [ScanTitles] is the real implementation. */
interface TitleScanner {
    suspend fun scan(kind: TitleKind, filters: Filters): ScanOutcome
}
