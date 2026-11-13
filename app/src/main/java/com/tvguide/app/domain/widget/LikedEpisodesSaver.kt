package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock

/**
 * Keeps the episode lists of Liked TV shows in the saved details (Room), because the widget reads Room only.
 * Called by the new-episode check, by the scan and when a show is liked. Nothing is fetched when [network] says
 * loading is not allowed (Wi-Fi, or the Settings mobile-data switch).
 */
class LikedEpisodesSaver(
    private val taste: TasteRepository,
    private val episodes: EpisodeSource,
    private val details: TitleDetailsStore,
    private val clock: Clock,
    private val network: NetworkStatus,
) {
    /** Fetches and saves episodes of every Liked TV show; one show failing does not stop the others. */
    suspend fun refresh() {
        for (show in taste.observe(TitleKind.TV, Taste.LIKED).first()) refresh(show)
    }

    /** Fetches and saves the episodes of ONE show (for example one that was just liked). A problem keeps what is saved. */
    suspend fun refresh(show: Title) {
        if (show.kind != TitleKind.TV || !network.isOnWifi()) return
        val fresh = try {
            episodes.episodes(show)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            return // keep what is saved for this show
        }
        details.save(withEpisodes(show, fresh))
    }

    /**
     * The saved details with only the episodes replaced. A show that was never opened gets an episodes-only row
     * (see [SavedTitleDetails.isEpisodesOnly]); an existing row keeps its save time because cast etc. were not refreshed.
     */
    private suspend fun withEpisodes(show: Title, fresh: List<Episode>): SavedTitleDetails {
        val existing = details.load(show.id)
        return if (existing != null) {
            existing.copy(details = existing.details.copy(episodes = fresh))
        } else {
            val onlyEpisodes = TitleDetails(show, overview = null, runtimeMinutes = null, episodes = fresh)
            SavedTitleDetails(onlyEpisodes, SavedTitleDetails.EPISODES_ONLY_SAVED_AT)
        }
    }
}
