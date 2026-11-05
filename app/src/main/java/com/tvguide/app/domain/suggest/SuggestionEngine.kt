package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title

/** A suggested title and the favourite that explains it ("Because you like ..."). */
data class Suggestion(val title: Title, val becauseOf: Title)

/** Picks titles similar to the user's favourites. */
object SuggestionEngine {
    private data class Scored(val suggestion: Suggestion, val sharedGenres: Int)

    /**
     * Candidates that are not favourites, pass [filters] and share at least one genre (ignoring case)
     * with a favourite. Best first: more shared genres, then higher rating, then name.
     * The reason is the favourite sharing the most genres (earliest in [favourites] on a tie).
     */
    fun suggest(catalog: List<Title>, favourites: List<Title>, filters: Filters): List<Suggestion> {
        val favouriteIds = favourites.map { it.id }.toSet()
        return catalog
            .filter { it.id !in favouriteIds && filters.matches(it) }
            .mapNotNull { score(it, favourites) }
            .sortedWith(BEST_FIRST)
            .map { it.suggestion }
    }

    /** Finds the favourite sharing the most genres with [candidate]; null if none shares any. */
    private fun score(candidate: Title, favourites: List<Title>): Scored? {
        val best = favourites
            .map { favourite -> favourite to sharedGenreCount(candidate, favourite) }
            .filter { (_, shared) -> shared > 0 }
            .maxByOrNull { (_, shared) -> shared } // maxBy keeps the first one on a tie
            ?: return null
        return Scored(Suggestion(candidate, becauseOf = best.first), best.second)
    }

    private fun sharedGenreCount(a: Title, b: Title): Int {
        val bGenres = b.genres.map { it.lowercase() }.toSet()
        return a.genres.map { it.lowercase() }.distinct().count { it in bGenres }
    }

    private val BEST_FIRST = Comparator<Scored> { first, second ->
        val byGenres = second.sharedGenres.compareTo(first.sharedGenres)
        if (byGenres != 0) return@Comparator byGenres
        val ratingA = first.suggestion.title.rating
        val ratingB = second.suggestion.title.rating
        val byRating = when {
            ratingA == null && ratingB == null -> 0
            ratingA == null -> 1 // unrated goes last
            ratingB == null -> -1
            else -> ratingB.compareTo(ratingA)
        }
        if (byRating != 0) byRating else first.suggestion.title.name.compareTo(second.suggestion.title.name)
    }
}
