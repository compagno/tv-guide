package com.tvguide.app.domain.cast

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import java.time.Instant

/**
 * One person the owner can open from a cast row.
 * [tvMazeId] is set when TVmaze listed the person in the show's cast (the identity is then certain);
 * otherwise only the [name] is known. [photoUrl] is null when there is no photo.
 */
data class PersonRef(val name: String, val tvMazeId: Long? = null, val photoUrl: String? = null) {
    /**
     * Identifies the person: the TVmaze id when there is one, else the lower-case name.
     * Two cast rows with the same key open the same Cast page, and saved credits are stored under it.
     */
    val key: String get() = if (tvMazeId != null) "tvmaze:$tvMazeId" else "name:${name.trim().lowercase()}"
}

/**
 * One title in a person's filmography. [role] is the character (null when the source has none).
 * [originalLanguages] (movies, from Wikidata) is only needed for the English-only rule while loading; it is not saved.
 */
data class Credit(val title: Title, val role: String?, val originalLanguages: Set<String>? = null)

/**
 * A person's credits, split by section. [tvFound] is false when the person could not be identified on TVmaze
 * (name only), so [tv] is empty because it is unknown, not because there are none.
 */
data class PersonCredits(val tv: List<Credit>, val movies: List<Credit>, val tvFound: Boolean = true)

/** Credits kept on the device with the moment they were saved (for the offline note). */
data class SavedCredits(val credits: PersonCredits, val savedAt: Instant)

/** What the Cast page is in. Same idea as `DetailsState`. */
sealed interface CreditsState {
    /** Refresh running; [saved] is shown meanwhile (null = nothing known yet, show a skeleton). */
    data class Loading(val saved: SavedCredits?) : CreditsState

    /** Credits are ready. [offlineSavedAt] is set when this is a saved copy shown because we are not on Wi-Fi. */
    data class Loaded(val credits: PersonCredits, val offlineSavedAt: Instant? = null) : CreditsState

    /** Not on Wi-Fi and nothing saved: offer a one-time mobile data load (asked every time, never remembered). */
    data object NeedsMobileData : CreditsState

    /** Refresh failed; the saved copy (if any) stays on screen and Retry is offered. */
    data class Failed(val saved: SavedCredits?) : CreditsState
}

/** TV credits of a person; [found] is false when the person could not be confirmed. [tvMazeId] is the confirmed id, if any. */
data class TvCredits(val credits: List<Credit>, val found: Boolean, val tvMazeId: Long?)

/** Finds TV credits (TVmaze). Problems are thrown. */
interface TvCreditsSource {
    /** Credits of [person]; without a TVmaze id the person is looked up by name and confirmed through [origin]. */
    suspend fun tvCredits(person: PersonRef, origin: TitleRef): TvCredits
}

/** Finds movie credits (Wikidata). Problems are thrown. */
interface MovieCreditsSource {
    /**
     * Movies of [person]. [tvMazeConfirmed] = TVmaze already confirmed that this person was on [origin] (a TV show),
     * which lets a unique name match on Wikidata count as the same person.
     */
    suspend fun movieCredits(person: PersonRef, origin: TitleRef, tvMazeConfirmed: Boolean): List<Credit>
}

/** Both sections of a person's credits, as fetched online. */
interface PersonCreditsSource {
    /** Online credits of [person], opened from [origin]; problems are thrown. */
    suspend fun fetch(person: PersonRef, origin: TitleRef): PersonCredits
}

/** Saved credits per person key (Room). */
interface CreditsStore {
    /** The saved credits of the person with [PersonRef.key] [key], or null when none are saved. */
    suspend fun load(key: String): SavedCredits?

    /** Saves (replaces) the credits of the person with [key]. */
    suspend fun save(key: String, saved: SavedCredits)
}
