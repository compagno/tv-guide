package com.tvguide.app.domain.ranking

import com.tvguide.app.domain.model.Title
import java.time.LocalDate

/** The one rule for "what is on top now", shared by the TV source and the Home screen. */
object TopRanking {
    /** Most popular first, then best rated, then newest premiere; missing values go last at every level. */
    val comparator: Comparator<Title> =
        compareByDescending<Title, Int?>(nullsFirst()) { it.popularity }
            .thenByDescending(nullsFirst()) { it.rating }
            .thenByDescending(nullsFirst()) { it.premiered }

    /**
     * True if the show belongs in Top: Top is what is relevant now, so ended shows, shows that have not
     * premiered yet and shows without a premiere date are left out. (ISO dates compare correctly as text.)
     */
    fun isRelevant(title: Title, today: LocalDate): Boolean {
        val premiered = title.premiered ?: return false
        return !title.isEnded && premiered <= today.toString()
    }

    /** Relevant titles in top order (the sort is stable, so equal titles keep their order). */
    fun rank(titles: List<Title>, today: LocalDate): List<Title> = titles.filter { isRelevant(it, today) }.sortedWith(comparator)
}
