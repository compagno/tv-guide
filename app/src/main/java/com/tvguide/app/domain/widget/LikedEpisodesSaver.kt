package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.taste.TasteRepository
import java.time.Clock

/**
 * Keeps the episode lists of Liked TV shows in the saved details (Room), because the widget reads Room only.
 * Called by the new-episode check and by the scan, which already talk to the network.
 */
class LikedEpisodesSaver(
    private val taste: TasteRepository,
    private val episodes: EpisodeSource,
    private val details: TitleDetailsStore,
    private val clock: Clock,
) {
    /** Fetches and saves episodes of every Liked TV show; one show failing does not stop the others. */
    suspend fun refresh() {
        // stub: red-first
    }
}
