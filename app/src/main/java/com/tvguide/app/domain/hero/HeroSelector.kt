package com.tvguide.app.domain.hero

import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title

/** One hero banner slide; [newEpisode] is set when the slide is a favourite with a new episode. */
data class HeroItem(val title: Title, val newEpisode: EpisodeRef?)

/** Chooses the titles for the auto-advancing hero banner. */
object HeroSelector {
    const val MAX_ITEMS = 3

    /**
     * Favourites with a new episode that pass [filters] come first (in [favourites] order),
     * then the best of [top] (already filtered) that are not already included, up to [MAX_ITEMS].
     */
    fun select(
        top: List<Title>,
        favourites: List<Title>,
        newEpisodes: Map<String, EpisodeRef>,
        filters: Filters,
    ): List<HeroItem> {
        val withNewEpisode = favourites
            .filter { it.id in newEpisodes && filters.matches(it) }
            .map { HeroItem(it, newEpisodes.getValue(it.id)) }
        val includedIds = withNewEpisode.map { it.title.id }.toSet()
        val fillers = top.filter { it.id !in includedIds }.map { HeroItem(it, newEpisode = null) }
        return (withNewEpisode + fillers).take(MAX_ITEMS)
    }
}
