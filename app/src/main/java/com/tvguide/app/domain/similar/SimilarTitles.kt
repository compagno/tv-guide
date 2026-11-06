package com.tvguide.app.domain.similar

import com.tvguide.app.domain.model.Title

/** Picks the "Similar shows" / "Similar movies" row of the detail screen. STUB: written test-first. */
object SimilarTitles {
    /** The row never has more titles than this. */
    const val MAX_ITEMS = 10

    /**
     * Titles of [candidates] of the same kind as [source] that share at least one genre with it,
     * best first (more shared genres, then higher rating, then name). Never contains [source] itself.
     * Empty when [source] has no genres (nothing to base the row on).
     * TV candidates must have premiered by [today] and not have ended (same rule as Top); movie candidates are not
     * checked. The rule applies to candidates only, never to [source]: an ended show still gets its row.
     */
    fun pick(source: Title, candidates: List<Title>, today: java.time.LocalDate): List<Title> = TODO("Similar feature")
}
