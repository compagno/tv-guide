package com.tvguide.app.domain.detail

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import java.time.LocalDate

/** How fresh an aired episode is: aired up to 7 days ago = NEW, 8 to 30 days = RECENT, older = OLD. */
enum class EpisodeFreshness { NEW, RECENT, OLD }

/** The "Last aired" tile: an episode with its date. [name] is null when TVmaze has none. */
data class AiredEpisodeTile(val ref: EpisodeRef, val name: String?, val date: LocalDate, val freshness: EpisodeFreshness)

/** The "Coming soon" tile: the next episode with a known date. */
data class UpcomingEpisodeTile(val ref: EpisodeRef, val name: String?, val date: LocalDate)

/** The "Last aired" and "Coming soon" tiles. Either can be missing. STUB: written test-first. */
data class EpisodeTiles(val lastAired: AiredEpisodeTile?, val next: UpcomingEpisodeTile?) {
    companion object {
        /** Works out the tiles from a show's episode list as of [today]. */
        fun from(episodes: List<Episode>, today: LocalDate): EpisodeTiles = TODO("Title detail feature")
    }
}

/** Release rule for movies on the detail and My List screens. STUB: written test-first. */
object MovieRelease {
    /** True when [premiered] is a full date 0 to 30 days before [today]. A year alone never counts. */
    fun isNew(premiered: String?, today: LocalDate): Boolean = TODO("Title detail feature")
}
