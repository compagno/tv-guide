package com.tvguide.app.domain.similar

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.ranking.TitleRelevance
import java.time.LocalDate

/** Picks the "Similar shows" / "Similar movies" row of the detail screen. */
object SimilarTitles {
    /** The row never has more titles than this. */
    const val MAX_ITEMS = 10

    private data class Scored(val title: Title, val sharedGenres: Int)

    /**
     * Titles of [candidates] of the same kind as [source] that share at least one genre with it,
     * best first (more shared genres, then higher rating, then name). Never contains [source] itself.
     * Empty when [source] has no genres (nothing to base the row on).
     * TV candidates must have premiered by [today] and not have ended (same rule as Top); movie candidates are not
     * checked. The rule applies to candidates only, never to [source]: an ended show still gets its row.
     */
    fun pick(source: Title, candidates: List<Title>, today: LocalDate): List<Title> {
        val sourceGenres = lowerCaseGenres(source)
        if (sourceGenres.isEmpty()) return emptyList()
        return candidates
            .distinctBy { it.id }
            .filter { it.id != source.id && it.kind == source.kind && isOnAir(it, today) }
            .map { Scored(it, lowerCaseGenres(it).count { genre -> genre in sourceGenres }) }
            .filter { it.sharedGenres > 0 }
            .sortedWith(BEST_FIRST)
            .take(MAX_ITEMS)
            .map { it.title }
    }

    private fun lowerCaseGenres(title: Title): Set<String> = title.genres.map { it.lowercase() }.toSet()

    /** Only shows are checked; a movie is always a candidate. */
    private fun isOnAir(candidate: Title, today: LocalDate): Boolean =
        candidate.kind != TitleKind.TV || TitleRelevance.isRelevant(candidate, today)

    private val BEST_FIRST = Comparator<Scored> { first, second ->
        val byGenres = second.sharedGenres.compareTo(first.sharedGenres)
        if (byGenres != 0) return@Comparator byGenres
        val ratingA = first.title.rating
        val ratingB = second.title.rating
        val byRating = when {
            ratingA == null && ratingB == null -> 0
            ratingA == null -> 1 // unrated goes last
            ratingB == null -> -1
            else -> ratingB.compareTo(ratingA)
        }
        if (byRating != 0) byRating else String.CASE_INSENSITIVE_ORDER.compare(first.title.name, second.title.name)
    }
}
