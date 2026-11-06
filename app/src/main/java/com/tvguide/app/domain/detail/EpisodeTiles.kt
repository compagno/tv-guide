package com.tvguide.app.domain.detail

import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** How fresh an aired episode is: aired up to 7 days ago = NEW, 8 to 30 days = RECENT, older = OLD. */
enum class EpisodeFreshness { NEW, RECENT, OLD }

/** The "Last aired" tile: an episode with its date. [name] is null when TVmaze has none. */
data class AiredEpisodeTile(val ref: EpisodeRef, val name: String?, val date: LocalDate, val freshness: EpisodeFreshness)

/** The "Coming soon" tile: the next episode with a known date. */
data class UpcomingEpisodeTile(val ref: EpisodeRef, val name: String?, val date: LocalDate)

/** The "Last aired" and "Coming soon" tiles. Either can be missing. */
data class EpisodeTiles(val lastAired: AiredEpisodeTile?, val next: UpcomingEpisodeTile?) {
    companion object {
        private data class Dated(val episode: Episode, val date: LocalDate)

        private val OLDEST_FIRST = compareBy<Dated>({ it.date }, { it.episode.season }, { it.episode.number })

        /**
         * Works out the tiles from a show's episode list as of [today]. Last aired = the latest episode on or before
         * today (a binge drop picks the last number); coming soon = the earliest one after today. Undated episodes
         * are ignored. Freshness uses the same windows as `EpisodeInfoResolver`.
         */
        fun from(episodes: List<Episode>, today: LocalDate): EpisodeTiles {
            val dated = episodes.mapNotNull { e -> e.airdate?.let { Dated(e, it) } }
            val last = dated.filter { !it.date.isAfter(today) }.maxWithOrNull(OLDEST_FIRST)
            val next = dated.filter { it.date.isAfter(today) }.minWithOrNull(OLDEST_FIRST)
            return EpisodeTiles(
                lastAired = last?.let {
                    AiredEpisodeTile(refOf(it.episode), it.episode.name, it.date, freshnessOf(it.date, today))
                },
                next = next?.let { UpcomingEpisodeTile(refOf(it.episode), it.episode.name, it.date) },
            )
        }

        private fun refOf(episode: Episode) = EpisodeRef(episode.season, episode.number)

        private fun freshnessOf(airedOn: LocalDate, today: LocalDate): EpisodeFreshness {
            val ageInDays = ChronoUnit.DAYS.between(airedOn, today)
            return when {
                ageInDays <= EpisodeInfoResolver.NEW_WINDOW_DAYS -> EpisodeFreshness.NEW
                ageInDays <= EpisodeInfoResolver.RECENT_WINDOW_DAYS -> EpisodeFreshness.RECENT
                else -> EpisodeFreshness.OLD
            }
        }
    }
}

/** Release rule for movies on the detail, hero and My List screens. */
object MovieRelease {
    /** True when [premiered] is a full date 0 to 30 days before [today]. A year alone never counts. */
    fun isNew(premiered: String?, today: LocalDate): Boolean {
        val releasedOn = parseFullDate(premiered) ?: return false
        val ageInDays = ChronoUnit.DAYS.between(releasedOn, today)
        return ageInDays in 0..EpisodeInfoResolver.RECENT_WINDOW_DAYS
    }

    /** Returns the date only for a full "yyyy-mm-dd" text; a bare year or junk gives null. */
    private fun parseFullDate(text: String?): LocalDate? = try {
        text?.let { LocalDate.parse(it) }
    } catch (notADate: DateTimeParseException) {
        null
    }
}
