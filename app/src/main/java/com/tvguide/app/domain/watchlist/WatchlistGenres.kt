package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.model.Title

/** One genre chip of the list filter panel: the genre name and how many titles on the page have it. */
data class GenreOption(val name: String, val count: Int)

/**
 * The genre filter of the Watch later and Liked pages. A title matches when it has ANY selected genre; letter case is
 * ignored. Pass only the titles of the shown section, so the other section's genres never appear.
 */
object WatchlistGenres {
    /** Titles with any of the [selected] genres; with nothing selected, all of them. */
    fun filter(titles: List<Title>, selected: Set<String>): List<Title> {
        if (selected.isEmpty()) return titles
        val wanted = selected.map { it.lowercase() }.toSet()
        return titles.filter { title -> title.genres.any { it.lowercase() in wanted } }
    }

    /**
     * The chips: every genre of [titles] with its count, most titles first then by name. A selected genre that no
     * title has any more stays listed with count 0, so an empty result can be explained.
     */
    fun options(titles: List<Title>, selected: Set<String>): List<GenreOption> {
        val counts = LinkedHashMap<String, Pair<String, Int>>() // lower-case key -> (display name, count)
        for (title in titles) {
            for (genre in title.genres.distinctBy { it.lowercase() }) {
                val key = genre.lowercase()
                val (name, count) = counts[key] ?: (genre to 0)
                counts[key] = name to count + 1
            }
        }
        val real = counts.values.map { GenreOption(it.first, it.second) }
            .sortedWith(compareByDescending<GenreOption> { it.count }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        val missing = selected.filter { it.lowercase() !in counts }.map { GenreOption(it, 0) }
        return real + missing
    }

    /** "Showing 4 of 7 TV shows" while a genre is chosen, otherwise "7 TV shows". [sectionNoun] is e.g. "movies". */
    fun countLine(shown: Int, total: Int, genreActive: Boolean, sectionNoun: String): String =
        if (genreActive) "Showing $shown of $total $sectionNoun" else "$total $sectionNoun"
}
