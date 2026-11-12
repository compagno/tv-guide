package com.tvguide.app.domain.cast

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.language.EnglishOnlyRule
import com.tvguide.app.domain.scan.NetworkStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock

/** Saved first, then refreshed; Wi-Fi only; English titles only. */
class CastCreditsRepository(
    private val source: PersonCreditsSource,
    private val store: CreditsStore,
    private val network: NetworkStatus,
    private val clock: Clock,
) {
    /**
     * The states of one load, in order. [allowMobileData] covers this one load only.
     * - Wi-Fi (or allowed): Loading(saved) then Loaded(fresh) or Failed(saved). Fresh credits are saved unless both lists are empty.
     * - Not on Wi-Fi with a saved copy: only Loaded(saved, offlineSavedAt); no network call.
     * - Not on Wi-Fi without a saved copy: only NeedsMobileData; no network call.
     */
    fun load(person: PersonRef, origin: TitleRef, allowMobileData: Boolean = false): Flow<CreditsState> = flow {
        val saved = savedCopyOrNull(person.key)
        if (!allowMobileData && !network.isOnWifi()) {
            emit(if (saved != null) CreditsState.Loaded(saved.credits, offlineSavedAt = saved.savedAt) else CreditsState.NeedsMobileData)
            return@flow
        }
        emit(CreditsState.Loading(saved))
        val fresh = fetchOrNull(person, origin)?.let(::englishOnly)
        if (fresh == null) {
            emit(CreditsState.Failed(saved))
        } else {
            // Nothing to keep when there are no titles: offline, the prompt is shown again instead of an empty page.
            if (fresh.tv.isNotEmpty() || fresh.movies.isNotEmpty()) saveQuietly(person.key, SavedCredits(fresh, clock.instant()))
            emit(CreditsState.Loaded(fresh))
        }
    }

    /** The owner's English-only rule always applies on this page; the other filters do not. */
    private fun englishOnly(credits: PersonCredits) = credits.copy(
        tv = credits.tv.filter { EnglishOnlyRule.keepSeries(it.title.language, it.title.country) },
        movies = credits.movies.filter { EnglishOnlyRule.keepMovie(it.originalLanguages, it.title.country) },
    )

    /** A damaged or unreadable saved copy is treated as "not saved". */
    private suspend fun savedCopyOrNull(key: String): SavedCredits? = try {
        store.load(key)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        null
    }

    /** Failing to save must not hide credits we already have; the next load simply saves again. */
    private suspend fun saveQuietly(key: String, copy: SavedCredits) {
        try {
            store.save(key, copy)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            // ignored on purpose: see the comment above
        }
    }

    /** A network problem means "no fresh credits"; the screen then offers Retry. Cancellation is never swallowed. */
    private suspend fun fetchOrNull(person: PersonRef, origin: TitleRef): PersonCredits? = try {
        source.fetch(person, origin)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        null
    }
}
