package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind

/** Turns the current section + filters into the smallest set of requests that covers them. */
object ScanPlanner {
    /**
     * One "top" request per wanted genre, or a single general one when no genre is selected.
     * The service filter (TV only) is not part of the plan: it is applied afterwards, title by title.
     */
    fun plan(kind: TitleKind, filters: Filters): List<ScanRequest> =
        if (filters.genres.isEmpty()) listOf(ScanRequest.Top(kind, null))
        else filters.genres.sorted().map { ScanRequest.Top(kind, it) }
}
