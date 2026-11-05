package com.tvguide.app.domain.ranking

import com.tvguide.app.domain.model.Title
import java.time.LocalDate

/** The one rule for "what is on top now", used by the Home screen. The ORDER is always the one Cinemeta gave. */
object TitleRelevance {
    /**
     * True if the show belongs in Top, Hero and Suggested: ended shows, shows that have not premiered yet and
     * shows without a premiere date are left out. (ISO dates compare correctly as text.)
     */
    fun isRelevant(title: Title, today: LocalDate): Boolean {
        val premiered = title.premiered ?: return false
        return !title.isEnded && premiered <= today.toString()
    }
}
