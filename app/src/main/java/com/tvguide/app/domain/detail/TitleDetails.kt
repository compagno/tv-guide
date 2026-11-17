package com.tvguide.app.domain.detail

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.watchlist.RuntimeSink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Instant

/** Which title the detail screen shows. The kind is needed because an IMDb id alone does not say TV or movie. */
data class TitleRef(val id: String, val kind: TitleKind)

/**
 * One person in the Cast row. TV: photo and [tvMazeId] from TVmaze. Movies: name only (Cinemeta), so no photo,
 * no character and no id. Tapping a person opens the Cast page.
 */
data class CastMember(val name: String, val character: String?, val photoUrl: String?, val tvMazeId: Long? = null)

/** Finds the cast of a show (TVmaze). Movies and unknown shows give an empty list. Problems are thrown. */
interface TvCastSource {
    suspend fun cast(title: Title): List<CastMember>
}

/**
 * Everything the detail screen knows about one title. Every field except the title itself can be missing.
 * [episodes] is the full dated episode list (TV only); tiles are worked out from it when the screen is drawn.
 * [cast] has at most [MAX_CAST] people. [trailerUrl] is a YouTube link from Cinemeta, null when there is none.
 */
data class TitleDetails(
    val title: Title,
    val overview: String?,
    val runtimeMinutes: Int?,
    val episodes: List<Episode> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val trailerUrl: String? = null,
) {
    companion object {
        const val MAX_CAST = 12
    }
}

/** A [TitleDetails] copy kept on the device, with the moment it was saved (for the offline note). */
data class SavedTitleDetails(val details: TitleDetails, val savedAt: Instant) {
    /**
     * True for a row that only holds episodes (saved for the home widget of a show whose detail screen was never opened).
     * It is NOT a real saved copy of the screen: [TitleDetailsRepository] ignores it, so offline the screen still asks
     * about mobile data as before. It is marked by the [EPISODES_ONLY_SAVED_AT] time, so no database change is needed.
     */
    val isEpisodesOnly: Boolean get() = savedAt == EPISODES_ONLY_SAVED_AT

    companion object {
        /** The save time of an episodes-only row (the start of 1970 can never be a real save time). */
        val EPISODES_ONLY_SAVED_AT: Instant = Instant.EPOCH
    }
}

/** Fetches fresh details online. Null = the title is unknown to the source. Problems are thrown. */
interface TitleDetailsRemote {
    suspend fun fetch(ref: TitleRef): TitleDetails?
}

/** Saved detail copies (Room). */
interface TitleDetailsStore {
    suspend fun load(id: String): SavedTitleDetails?
    suspend fun save(saved: SavedTitleDetails)
}

/** What the detail screen is in. */
sealed interface DetailsState {
    /** Refresh running; [saved] is shown meanwhile (null = nothing known yet, show a skeleton). */
    data class Loading(val saved: SavedTitleDetails?) : DetailsState

    /** Details are ready. [offlineSavedAt] is set when this is a saved copy shown because we are not on Wi-Fi. */
    data class Loaded(val details: TitleDetails, val offlineSavedAt: Instant? = null) : DetailsState

    /** Not on Wi-Fi and nothing saved: offer a one-time mobile data load. */
    data object NeedsMobileData : DetailsState

    /** Refresh failed; the saved copy (if any) stays on screen and Retry is offered. */
    data class Failed(val saved: SavedTitleDetails?) : DetailsState
}

/** Cached first, then refreshed; Wi-Fi only. */
class TitleDetailsRepository(
    private val remote: TitleDetailsRemote,
    private val store: TitleDetailsStore,
    private val network: NetworkStatus,
    private val clock: Clock,
    /** Told the runtime of every freshly loaded title, so saved Liked / Watch later rows get it (sorting by runtime). */
    private val runtimeSink: RuntimeSink? = null,
) {
    /**
     * The states of one load, in order. [allowMobileData] covers this one load only.
     * - Wi-Fi (or allowed): Loading(saved) then Loaded(fresh) or Failed(saved). A fresh answer is saved.
     * - Not on Wi-Fi with a saved copy: only Loaded(saved, offlineSavedAt); no network call.
     * - Not on Wi-Fi without a saved copy: only NeedsMobileData; no network call.
     */
    fun load(ref: TitleRef, allowMobileData: Boolean = false): Flow<DetailsState> = flow {
        val saved = savedCopyOrNull(ref)
        if (!allowMobileData && !network.isOnWifi()) {
            emit(if (saved != null) DetailsState.Loaded(saved.details, offlineSavedAt = saved.savedAt) else DetailsState.NeedsMobileData)
            return@flow
        }
        emit(DetailsState.Loading(saved))
        val fresh = fetchOrNull(ref)
        if (fresh == null) {
            emit(DetailsState.Failed(saved))
        } else {
            saveQuietly(SavedTitleDetails(fresh, clock.instant()))
            fresh.runtimeMinutes?.let { fillRuntimeQuietly(ref.id, it) }
            emit(DetailsState.Loaded(fresh))
        }
    }

    /**
     * A damaged or unreadable saved copy is treated as "not saved": the screen then loads fresh details. A row that only
     * holds the widget's episodes is not a saved copy either.
     */
    private suspend fun savedCopyOrNull(ref: TitleRef): SavedTitleDetails? = try {
        store.load(ref.id)?.takeUnless { it.isEpisodesOnly }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        null
    }

    /** Failing to save must not hide details we already have; the next load simply saves again. */
    private suspend fun saveQuietly(copy: SavedTitleDetails) {
        try {
            store.save(copy)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // ignored on purpose: see the comment above
        }
    }

    /** Filling the runtime is a bonus; a failure must never affect the screen. */
    private suspend fun fillRuntimeQuietly(id: String, minutes: Int) {
        try {
            runtimeSink?.fill(id, minutes)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // ignored on purpose: see the comment above
        }
    }

    /** A network problem or an unknown title both mean "no fresh details"; the screen then offers Retry. */
    private suspend fun fetchOrNull(ref: TitleRef): TitleDetails? = try {
        remote.fetch(ref)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        null
    }
}
