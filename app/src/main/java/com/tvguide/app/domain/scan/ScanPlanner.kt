package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind

/** Turns the current section + filters into the smallest set of requests that covers them. */
object ScanPlanner {
    /**
     * TV: one request per wanted service (all services when none selected; genres are filtered later,
     * TVmaze cannot filter by genre). Movies: one request per wanted genre, or a single "top" request.
     */
    fun plan(kind: TitleKind, filters: Filters): List<ScanRequest> = when (kind) {
        TitleKind.TV -> {
            val wanted = if (filters.services.isEmpty()) Service.entries else Service.entries.filter { it in filters.services }
            wanted.map { ScanRequest.TvService(it) }
        }
        TitleKind.MOVIE ->
            if (filters.genres.isEmpty()) listOf(ScanRequest.MovieTop)
            else filters.genres.sorted().map { ScanRequest.MovieGenre(it) }
    }
}
