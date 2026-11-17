package com.tvguide.app.domain.model

import java.time.LocalDate

/** The two separate sections of the app. */
enum class TitleKind { TV, MOVIE }

/** The streaming services the filters offer. Order is the display order in the filter panel. */
enum class Service(val displayName: String) {
    NETFLIX("Netflix"),
    HBO("HBO"),
    APPLE_TV_PLUS("Apple TV+"),
    PRIME_VIDEO("Prime Video"),
    DISNEY_PLUS("Disney+"),
    HULU("Hulu"),
}

/**
 * A show or movie as the UI needs it.
 * [id] is unique across kinds: "tv<TVmaze id>" for shows, the IMDb id ("tt...") for movies.
 * [service] is null when the data source does not say where it streams.
 */
data class Title(
    val id: String,
    val kind: TitleKind,
    val name: String,
    val service: Service?,
    val genres: List<String>,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    /** TVmaze popularity "weight" (0-100); null for movies and when unknown. */
    val popularity: Int? = null,
    /** First air date as ISO text ("2024-03-20"); ISO dates sort correctly as plain text. */
    val premiered: String? = null,
    /** True for shows that have ended (they are not part of "Top"). */
    val isEnded: Boolean = false,
    /** Production country as text, e.g. "United States" (Cinemeta); null when unknown. Used by the English-only rule. */
    val country: String? = null,
    /** Spoken language as text, e.g. "English" (TVmaze); null when unknown. Used by the English-only rule. */
    val language: String? = null,
    /** Film length, or the average episode length of a show, in minutes; null until it has been fetched. */
    val runtimeMinutes: Int? = null,
)

/** One episode of a show. [airdate] is null when the date is not known yet; [name] when TVmaze has none. */
data class Episode(val season: Int, val number: Int, val airdate: LocalDate?, val name: String? = null)

/** Points at one episode, e.g. Season 3, Episode 4. */
data class EpisodeRef(val season: Int, val number: Int)

/** An episode that has not aired yet but has a known date. */
data class UpcomingEpisode(val ref: EpisodeRef, val date: LocalDate)

/**
 * What we know about new, recent and coming episodes of one show.
 * [newEpisode]: aired in the last 7 days. [recentEpisode]: latest aired 8-30 days ago (only set when
 * there is no new episode). [upcoming]: next episode with a known date.
 */
data class EpisodeInfo(
    val newEpisode: EpisodeRef?,
    val upcoming: UpcomingEpisode?,
    val recentEpisode: EpisodeRef? = null,
    /** Date of the latest episode that has already aired (any age); null when none is known. */
    val latestAiredDate: LocalDate? = null,
) {
    companion object {
        /** Nothing new, nothing upcoming (also used for every movie). */
        val NONE = EpisodeInfo(newEpisode = null, upcoming = null)
    }
}
