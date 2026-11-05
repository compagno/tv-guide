package com.tvguide.app.domain

import com.tvguide.app.domain.model.Title

/** The one rule for "what is on top now", shared by the TV source and the Home screen. */
object TopRanking {
    /** Most popular first, then best rated, then newest premiere; missing values go last at every level. */
    val comparator: Comparator<Title> =
        compareByDescending<Title, Int?>(nullsFirst()) { it.popularity }
            .thenByDescending(nullsFirst()) { it.rating }
            .thenByDescending(nullsFirst()) { it.premiered }

    /** True if the show belongs in Top (ended shows do not: Top is what is relevant now). */
    fun isRelevant(title: Title): Boolean = !title.isEnded

    /** Relevant titles in top order (the sort is stable, so equal titles keep their order). */
    fun rank(titles: List<Title>): List<Title> = titles.filter(::isRelevant).sortedWith(comparator)
}
