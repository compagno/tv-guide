package com.tvguide.app.domain.hero

import com.tvguide.app.domain.detail.MovieRelease
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.suggest.SuggestionEngine
import com.tvguide.app.domain.taste.DislikeRules
import java.time.LocalDate

/** A show's newest aired episode within the new window, and the day it aired (used to order the slides). */
data class NewEpisode(val ref: EpisodeRef, val airedOn: LocalDate)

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

/** Chooses the titles of the auto-advancing hero banner. */
object HeroSelector {
    /** Most slides the hero can have. */
    const val MAX_SLIDES = 6

    /** With no favourites at all (fresh install) up to this many top titles are added after the Watch later slides. */
    const val NO_FAVOURITES_TOP_TITLES = 3

    /** A slide together with the day it became "new"; used only for ordering. */
    private data class Candidate(val item: HeroItem, val newSince: LocalDate)

    /**
     * Every list obeys [filters]. Order:
     * 1. favourites that are new (TV: in [newEpisodes]; movie: released within 30 days of [today]), newest aired (or
     *    released) first, then by name;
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
        today: LocalDate,
        disliked: List<Title> = emptyList(),
    ): List<HeroItem> {
        val dislikedIds = disliked.map { it.id }.toSet()
        val newFavourites = newOnes(favourites, HeroSource.FAVOURITE, newEpisodes, filters, today)
        val favouriteIds = newFavourites.map { it.title.id }.toSet()
        val newWatchLater = newOnes(DislikeRules.hideDisliked(watchLater, dislikedIds, filters).filter { it.id !in favouriteIds }, HeroSource.WATCH_LATER, newEpisodes, filters, today)

        val slides = (newFavourites + newWatchLater).take(MAX_SLIDES)
        val usedIds = slides.map { it.title.id }.toSet()
        val room = MAX_SLIDES - slides.size
        val trending = trendingTitles(top, favourites, watchLater, disliked, filters).filter { it.id !in usedIds }
        val limit = if (favourites.isEmpty()) minOf(room, NO_FAVOURITES_TOP_TITLES) else room
        return slides + trending.take(limit).map { HeroItem(it, newEpisode = null, source = HeroSource.TRENDING) }
    }

    /** What the owner would want from the top list: suggestions, or (fresh install) the filtered top titles. */
    private fun trendingTitles(
        top: List<Title>,
        favourites: List<Title>,
        watchLater: List<Title>,
        disliked: List<Title>,
        filters: Filters,
    ): List<Title> =
        if (favourites.isEmpty()) {
            // No taste to follow: titles related to a disliked one are fine here, only the disliked ones are hidden.
            DislikeRules.hideDisliked(top, disliked.map { it.id }.toSet(), filters).filter { filters.matches(it) }
        } else {
            SuggestionEngine.suggest(top, favourites, filters, disliked, watchLater.map { it.id }.toSet()).map { it.title }
        }

    private fun newOnes(
        titles: List<Title>,
        source: HeroSource,
        newEpisodes: Map<String, NewEpisode>,
        filters: Filters,
        today: LocalDate,
    ): List<HeroItem> = titles
        .filter { filters.matches(it) }
        .mapNotNull { candidateOf(it, source, newEpisodes, today) }
        .sortedWith(compareByDescending<Candidate> { it.newSince }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.item.title.name })
        .map { it.item }

    private fun candidateOf(title: Title, source: HeroSource, newEpisodes: Map<String, NewEpisode>, today: LocalDate): Candidate? {
        if (title.kind == TitleKind.TV) {
            val episode = newEpisodes[title.id] ?: return null
            return Candidate(HeroItem(title, episode.ref, source), episode.airedOn)
        }
        if (!MovieRelease.isNew(title.premiered, today)) return null
        // isNew() already guarantees a full, valid date.
        return Candidate(HeroItem(title, newEpisode = null, source = source, newRelease = true), LocalDate.parse(title.premiered))
    }
}

/** Hero playback rules without any UI, so they can be unit-tested. */
object HeroPlayback {
    /** After the user swipes, auto-advance waits this long. */
    const val PAUSE_AFTER_SWIPE_MS = 10_000L

    /** Page dots are drawn only when there is more than one slide. */
    fun showsDots(slideCount: Int): Boolean = slideCount > 1

    /** Auto-advance runs only with 2 or more slides and when animations are not turned off. */
    fun autoAdvances(slideCount: Int, reducedMotion: Boolean): Boolean = slideCount > 1 && !reducedMotion

    /** The page after [current]; the last page wraps to the first. With 0 or 1 slides the answer is always page 0. */
    fun nextPage(current: Int, slideCount: Int): Int = if (slideCount <= 1) 0 else (current + 1) % slideCount

    /** True while less than [PAUSE_AFTER_SWIPE_MS] have passed since the last swipe (null = never swiped). */
    fun isPaused(lastSwipeAtMillis: Long?, nowMillis: Long): Boolean =
        lastSwipeAtMillis != null && nowMillis - lastSwipeAtMillis < PAUSE_AFTER_SWIPE_MS
}
