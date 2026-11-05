package com.tvguide.app.domain.search

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.scan.NetworkStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The search flow, in the order the user sees it:
 * 1. Saved titles of the section that match the text and the filters are shown at once.
 * 2. Off Wi-Fi (and no consent) nothing goes online: with saved matches the screen offers "search with mobile data",
 *    without matches it asks.
 * 3. Otherwise [SearchState.Loading] is emitted immediately; the online call starts after a short debounce
 *    (so typing fast does not search for every letter) and gets a time limit.
 */
class TitleSearch(
    private val online: OnlineSearch,
    private val network: NetworkStatus,
) : TitleSearcher {
    override fun search(request: SearchRequest): Flow<SearchState> = flow {
        val query = request.query.trim()
        if (query.length < MIN_QUERY_LENGTH) {
            emit(SearchState.Idle)
            return@flow
        }

        val filters = request.filters.forKind(request.kind)
        val sameName = request.loaded.filter { it.kind == request.kind && it.name.contains(query, ignoreCase = true) }
        val saved = sameName.filter { filters.matches(it) }
        val savedHiddenByFilters = sameName.size > saved.size

        if (!network.isOnWifi() && !request.allowMobileData) {
            emit(if (saved.isEmpty()) SearchState.NeedsMobileDataConsent else SearchState.Results(saved, offersMobileData = true))
            return@flow
        }

        if (saved.isNotEmpty()) emit(SearchState.Results(saved))
        emit(SearchState.Loading(saved))
        delay(DEBOUNCE_MILLIS)

        val result = try {
            withTimeoutOrNull(TIMEOUT_MILLIS) { online.search(query, request.kind, filters) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            null
        }
        if (result == null) {
            emit(SearchState.Failed(saved))
            return@flow
        }

        val savedIds = saved.map { it.id }.toSet()
        val all: List<Title> = saved + result.matches.filter { it.id !in savedIds }
        emit(
            if (all.isEmpty()) SearchState.NoResults(hiddenByFilters = savedHiddenByFilters || result.filteredOut > 0)
            else SearchState.Results(all),
        )
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
        const val DEBOUNCE_MILLIS = 400L
        const val TIMEOUT_MILLIS = 10_000L
    }
}
