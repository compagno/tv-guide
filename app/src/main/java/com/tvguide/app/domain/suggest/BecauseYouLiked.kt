package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.DislikeRules

/** One Home row: [titles] that are similar to the liked title [becauseOf]. */
data class BecauseRow(val becauseOf: Title, val titles: List<Title>) {
    /** "14 similar shows" / "1 similar movie". */
    fun subtitle(kind: TitleKind): String {
        val word = if (kind == TitleKind.TV) "show" else "movie"
        return "${titles.size} similar $word" + if (titles.size == 1) "" else "s"
    }
}

/**
 * Builds the "Because you liked <Title>" rows: one row for each of the most recent likes. A candidate title shows
 * up in only ONE row, the one of the like it shares the most genres with (on a tie the more recent like wins).
 * Rows without titles are left out; they are not replaced by an older like.
 */
object BecauseYouLiked {
    /** How many of the most recent likes get a row. */
    const val MAX_ROWS = 3

    /**
     * [liked] must be newest first. [catalog] candidates must pass [filters]; dislike rules work as in
     * [SuggestionEngine] (lifted by [Filters.showDisliked]; related titles on [watchLaterIds] stay).
     */
    fun rows(
        catalog: List<Title>,
        liked: List<Title>,
        filters: Filters,
        disliked: List<Title> = emptyList(),
        watchLaterIds: Set<String> = emptySet(),
    ): List<BecauseRow> {
        val rowLikes = liked.take(MAX_ROWS)
        val likedIds = liked.map { it.id }.toSet()
        val candidates = catalog
            .distinctBy { it.id }
            .filter { it.id !in likedIds && filters.matches(it) && !hiddenByDislike(it, filters, disliked, watchLaterIds) }
        // Each candidate goes to the row of the like it shares the most genres with.
        val best: Map<Title, Pair<Int, Int>> = candidates.mapNotNull { candidate ->
            bestLikeIndex(candidate, rowLikes)?.let { candidate to it }
        }.toMap()
        return rowLikes.mapIndexedNotNull { index, like ->
            val titles = best.filterValues { (likeIndex, _) -> likeIndex == index }
                .toList()
                .sortedWith(compareByDescending<Pair<Title, Pair<Int, Int>>> { it.second.second }
                    .thenComparator { a, b -> compareRating(a.first.rating, b.first.rating) }
                    .thenBy { it.first.name })
                .map { it.first }
            if (titles.isEmpty()) null else BecauseRow(like, titles)
        }
    }

    /** Index of the like with the most shared genres and that count; the earlier (more recent) like wins a tie. */
    private fun bestLikeIndex(candidate: Title, likes: List<Title>): Pair<Int, Int>? =
        likes.mapIndexed { index, like -> index to sharedGenreCount(candidate, like) }
            .filter { (_, shared) -> shared > 0 }
            .maxByOrNull { (_, shared) -> shared } // maxBy keeps the first one on a tie

    private fun hiddenByDislike(candidate: Title, filters: Filters, disliked: List<Title>, watchLaterIds: Set<String>): Boolean {
        if (filters.showDisliked || disliked.isEmpty()) return false
        if (disliked.any { it.id == candidate.id }) return true
        return candidate.id !in watchLaterIds && disliked.any { DislikeRules.isRelated(candidate, it) }
    }

    private fun sharedGenreCount(a: Title, b: Title): Int {
        val bGenres = b.genres.map { it.lowercase() }.toSet()
        return a.genres.map { it.lowercase() }.distinct().count { it in bGenres }
    }

    /** Higher rating first; unrated goes last. */
    private fun compareRating(a: Double?, b: Double?): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> b.compareTo(a)
    }
}
