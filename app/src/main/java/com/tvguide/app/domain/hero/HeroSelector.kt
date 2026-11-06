package com.tvguide.app.domain.hero

import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title

/** A show's newest aired episode within the new window, and the day it aired (used to order the slides). */
data class NewEpisode(val ref: EpisodeRef, val airedOn: java.time.LocalDate)

/** Why a title is in the hero. */
enum class HeroSource { FAVOURITE, WATCH_LATER, TRENDING }

/**
 * One hero banner slide; [newEpisode] is set for a show with a new episode, [newRelease] for a movie released
 * in the last 30 days. [source] says which list (or trending) put it there.
 */
data class HeroItem(
    val title: Title,
    val newEpisode: EpisodeRef?,
    val source: HeroSource = HeroSource.TRENDING,
    val newRelease: Boolean = false,
)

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

    /** Most slides the hero can have. */
    const val MAX_SLIDES = 6

    /** With no favourites at all (fresh install) up to this many top titles are added after the Watch later slides. */
    const val NO_FAVOURITES_TOP_TITLES = 3

    /**
     * The new hero (written test-first). Every list obeys [filters]. Order:
     * 1. favourites that are new (TV: in [newEpisodes]; movie: released within 30 days of [today]), newest aired (or released) first, then by name;
     * 2. the same from [watchLater]; a title already used as a favourite is skipped;
     * 3. titles `SuggestionEngine` would suggest from [top] for [favourites] (only favourites shape taste), in its order,
     *    skipping titles already used, while there are fewer than [MAX_SLIDES] slides. Nothing else is added.
     * Exception: with no favourites at all, up to [NO_FAVOURITES_TOP_TITLES] [top] titles are added after the new
     * Watch later slides (still at most [MAX_SLIDES] in total).
     */
    fun selectSlides(
        top: List<Title>,
        favourites: List<Title>,
        watchLater: List<Title>,
        newEpisodes: Map<String, NewEpisode>,
        filters: Filters,
        today: java.time.LocalDate,
    ): List<HeroItem> = TODO("Hero feature")
}

/** Hero playback rules without any UI, so they can be unit-tested. STUB: written test-first. */
object HeroPlayback {
    /** After the user swipes, auto-advance waits this long. */
    const val PAUSE_AFTER_SWIPE_MS = 10_000L

    /** Page dots are drawn only when there is more than one slide. */
    fun showsDots(slideCount: Int): Boolean = TODO("Hero feature")

    /** Auto-advance runs only with 2 or more slides and when animations are not turned off. */
    fun autoAdvances(slideCount: Int, reducedMotion: Boolean): Boolean = TODO("Hero feature")

    /** The page after [current]; the last page wraps to the first. */
    fun nextPage(current: Int, slideCount: Int): Int = TODO("Hero feature")

    /** True while less than [PAUSE_AFTER_SWIPE_MS] have passed since the last swipe (null = never swiped). */
    fun isPaused(lastSwipeAtMillis: Long?, nowMillis: Long): Boolean = TODO("Hero feature")
}
