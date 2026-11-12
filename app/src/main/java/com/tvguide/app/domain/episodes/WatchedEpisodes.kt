package com.tvguide.app.domain.episodes

import com.tvguide.app.domain.model.EpisodeRef
import kotlinx.coroutines.flow.Flow

/**
 * Which NEW episode the user marked as watched, one episode (season + number) per title. Because the mark names the
 * exact episode, a newer episode of the same show automatically counts as unwatched.
 */
interface WatchedEpisodes {
    /** Title id to the episode marked as watched; changes whenever a mark is added or removed. */
    val watched: Flow<Map<String, EpisodeRef>>

    /** Marks [episode] as watched. Replaces an earlier mark of the same title. */
    suspend fun mark(titleId: String, episode: EpisodeRef)

    /** Removes the mark of [titleId]; does nothing when there is none. */
    suspend fun unmark(titleId: String)

    companion object {
        /**
         * True when [mark] is for the episode that is NEW right now. A mark for any other episode (older, or
         * once the episode stopped being new) is ignored.
         */
        fun isNewEpisodeWatched(newEpisode: EpisodeRef?, mark: EpisodeRef?): Boolean =
            newEpisode != null && newEpisode == mark
    }
}
