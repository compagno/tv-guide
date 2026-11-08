package com.tvguide.app.domain.collections

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import java.util.Locale

/** The orders of the Collections page. [label] is shown in the sort chip and menu. */
enum class CollectionSort(val label: String) {
    LAST_ADDED("Last added"),
    NAME("Name A to Z"),
    MOST_TITLES("Most titles"),
}

/** Puts collections in the order the user chose. Never changes the input list. */
object CollectionSorter {
    /** [collections] in the order of [sort]. Ties go to the newest created collection. */
    fun sort(collections: List<TitleCollection>, sort: CollectionSort): List<TitleCollection> {
        val newestFirst = compareByDescending<TitleCollection> { it.createdAt }.thenByDescending { it.id }
        return when (sort) {
            CollectionSort.LAST_ADDED -> collections.sortedWith(newestFirst)
            CollectionSort.NAME -> collections.sortedWith(compareBy<TitleCollection> { it.name.lowercase(Locale.ROOT) }.then(newestFirst))
            CollectionSort.MOST_TITLES -> collections.sortedWith(compareByDescending<TitleCollection> { it.entries.size }.then(newestFirst))
        }
    }
}

/** What one card on the Collections page shows. */
data class CollectionSummary(
    val collection: TitleCollection,
    val tvCount: Int,
    val movieCount: Int,
    /** "3 TV shows - 4 movies", a zero part is left out, "Empty" when nothing is inside. */
    val countsText: String,
    /** The most common genres, at most [MAX_GENRE_CHIPS]. */
    val genreChips: List<String>,
    /** How many more genres there are than chips (the "+N" chip). */
    val moreGenres: Int,
    /** At most [MOSAIC_SIZE] titles for the poster mosaic: TV shows first, then movies, newest first in each. */
    val mosaicTitles: List<Title>,
) {
    companion object {
        /** Genre chips on a card. */
        const val MAX_GENRE_CHIPS = 3

        /** Posters in the 2x2 mosaic. */
        const val MOSAIC_SIZE = 4

        /** Builds the summary of [collection]. */
        fun of(collection: TitleCollection): CollectionSummary {
            val tv = collection.titlesOf(TitleKind.TV)
            val movies = collection.titlesOf(TitleKind.MOVIE)
            val genres = rankedGenres(collection)
            return CollectionSummary(
                collection = collection,
                tvCount = tv.size,
                movieCount = movies.size,
                countsText = countsText(tv.size, movies.size),
                genreChips = genres.take(MAX_GENRE_CHIPS),
                moreGenres = (genres.size - MAX_GENRE_CHIPS).coerceAtLeast(0),
                mosaicTitles = (tv + movies).take(MOSAIC_SIZE),
            )
        }

        /** Most common first; equally common genres keep the order in which they were found (oldest entry first, TV first). */
        private fun rankedGenres(collection: TitleCollection): List<String> {
            val oldestFirst = collection.entries.sortedBy { it.addedAt }.map { it.title }
            val ordered = oldestFirst.filter { it.kind == TitleKind.TV } + oldestFirst.filter { it.kind == TitleKind.MOVIE }
            val counts = LinkedHashMap<String, Int>()
            ordered.flatMap { it.genres }.forEach { genre -> counts[genre] = (counts[genre] ?: 0) + 1 }
            return counts.entries.sortedByDescending { it.value }.map { it.key }
        }

        private fun countsText(tv: Int, movies: Int): String {
            val parts = listOfNotNull(
                if (tv > 0) "$tv TV ${if (tv == 1) "show" else "shows"}" else null,
                if (movies > 0) "$movies ${if (movies == 1) "movie" else "movies"}" else null,
            )
            return if (parts.isEmpty()) "Empty" else parts.joinToString(" - ")
        }
    }
}

/** The text of the "Add to collection" button on the detail screen. */
object AddToCollectionLabel {
    /** [holding] are the collections that already contain the title. */
    fun of(holding: List<TitleCollection>): String = when (holding.size) {
        0 -> "Add to collection"
        1 -> "In ${holding.single().name}"
        else -> "In ${holding.size} collections"
    }
}

/** The filter chips of the Add titles picker. */
enum class PickerFilter(val label: String) {
    ALL_SAVED("All saved"),
    LIKED("Liked"),
    WATCH_LATER("Watch later"),
}

/** One row of the picker; [alreadyInside] rows are dimmed and cannot be ticked. */
data class PickerRow(val title: Title, val alreadyInside: Boolean)

/** Which saved titles the Add titles picker offers. */
object AddTitlesPicker {
    /**
     * Titles of the chosen source (liked titles first, then Watch later, each title once) whose name contains [query]
     * (ignoring case and spaces around the text). Titles in [insideIds] are marked.
     */
    fun rows(
        liked: List<Title>,
        watchLater: List<Title>,
        insideIds: Set<String>,
        filter: PickerFilter,
        query: String,
    ): List<PickerRow> {
        val source = when (filter) {
            PickerFilter.ALL_SAVED -> liked + watchLater
            PickerFilter.LIKED -> liked
            PickerFilter.WATCH_LATER -> watchLater
        }
        val text = query.trim()
        return source.distinctBy { it.id }
            .filter { text.isEmpty() || it.name.contains(text, ignoreCase = true) }
            .map { PickerRow(it, alreadyInside = it.id in insideIds) }
    }

    /** Text of the confirm button: states the number of ticked titles. */
    fun confirmLabel(tickedCount: Int): String = when (tickedCount) {
        0 -> "Select titles to add"
        1 -> "Add 1 title"
        else -> "Add $tickedCount titles"
    }
}
