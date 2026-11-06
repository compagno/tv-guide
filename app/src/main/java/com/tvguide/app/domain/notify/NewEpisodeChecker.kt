package com.tvguide.app.domain.notify

import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/** An episode the user has not been told about yet. */
data class NewEpisodeAlert(val title: Title, val episode: EpisodeRef)

/** Remembers which episodes we already notified about, so nobody gets the same alert twice. */
interface NotifiedEpisodes {
    suspend fun contains(key: String): Boolean
    suspend fun add(key: String)
}

/** Finds new episodes of liked shows (never disliked or Watch later ones) that were not announced yet. Used by the background worker. */
class NewEpisodeChecker(
    private val taste: TasteRepository,
    private val episodes: EpisodeSource,
    private val notified: NotifiedEpisodes,
    private val clock: Clock,
) {
    /**
     * Returns alerts for liked shows whose newest episode (aired within 7 days) was not announced yet.
     * Nothing is marked here: call [markNotified] only after the notification was really shown,
     * so a missing permission or a crash means the alert is tried again next time.
     */
    suspend fun findNewAlerts(): List<NewEpisodeAlert> {
        val today = LocalDate.now(clock)
        val alerts = mutableListOf<NewEpisodeAlert>()
        for (show in taste.observe(TitleKind.TV, Taste.LIKED).first()) {
            val episode = newEpisodeOf(show, today) ?: continue
            if (notified.contains(keyOf(show, episode))) continue
            alerts += NewEpisodeAlert(show, episode)
        }
        return alerts
    }

    /** Remembers that [alert] was shown, so it is not announced again. */
    suspend fun markNotified(alert: NewEpisodeAlert) {
        notified.add(keyOf(alert.title, alert.episode))
    }

    private fun keyOf(show: Title, episode: EpisodeRef) = "${show.id}:S${episode.season}E${episode.number}"

    private suspend fun newEpisodeOf(show: Title, today: LocalDate): EpisodeRef? = try {
        EpisodeInfoResolver.resolve(episodes.episodes(show), today).newEpisode
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        null // one show failing must not stop alerts for the others
    }
}
