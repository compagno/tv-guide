package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.taste.DislikeRules

/**
 * The "For you" row: suggestions based on ALL liked titles together. A candidate scores, for each of its genres,
 * one point per liked title that has that genre. Same filter and dislike rules as the Because rows.
 */
object ForYou {
    /** The row only exists with this many likes or more. */
    const val MIN_LIKES = 2

    /** Title of the row. */
    const val TITLE = "For you"

    /** Subtitle of the row. */
    const val SUBTITLE = "Based on everything you liked"

    /**
     * Best matches first (ties: higher rating, then name). Leaves out liked and Watch later titles and every title
     * already in one of [becauseRows]. Disliked titles follow [DislikeRules] (lifted by [Filters.showDisliked]).
     * Empty with fewer than [MIN_LIKES] likes.
     */
    fun titles(
        catalog: List<Title>,
        liked: List<Title>,
        filters: Filters,
        disliked: List<Title>,
        watchLaterIds: Set<String>,
        becauseRows: List<BecauseRow>,
    ): List<Title> {
        if (liked.size < MIN_LIKES) return emptyList()
        val excludedIds = liked.map { it.id }.toSet() + watchLaterIds + becauseRows.flatMap { row -> row.titles.map { it.id } }
        val genreWeights = liked.flatMap { like -> like.genres.map { it.lowercase() }.distinct() }
            .groupingBy { it }.eachCount()
        return catalog.distinctBy { it.id }
            .filter { it.id !in excludedIds && filters.matches(it) && !hiddenByDislike(it, filters, disliked) }
            .map { it to score(it, genreWeights) }
            .filter { (_, score) -> score > 0 }
            .sortedWith(
                compareByDescending<Pair<Title, Int>> { it.second }
                    .thenComparator { a, b -> compareRating(a.first.rating, b.first.rating) }
                    .thenBy { it.first.name },
            )
            .map { it.first }
    }

    private fun score(candidate: Title, genreWeights: Map<String, Int>): Int =
        candidate.genres.map { it.lowercase() }.distinct().sumOf { genreWeights[it] ?: 0 }

    private fun hiddenByDislike(candidate: Title, filters: Filters, disliked: List<Title>): Boolean {
        if (filters.showDisliked || disliked.isEmpty()) return false
        return disliked.any { it.id == candidate.id || DislikeRules.isRelated(candidate, it) }
    }

    /** Higher rating first; unrated goes last. */
    private fun compareRating(a: Double?, b: Double?): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> b.compareTo(a)
    }
}
