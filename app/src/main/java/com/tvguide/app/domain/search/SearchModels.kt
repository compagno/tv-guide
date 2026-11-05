package com.tvguide.app.domain.search

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow

/** Candidates for a query from one online source (Cinemeta or TVmaze); genres may be missing. */
interface SearchCandidateSource {
    suspend fun search(kind: TitleKind, query: String): List<Title>
}

/** Full details of one title (Cinemeta /meta); null when unknown. */
interface TitleDetailsSource {
    suspend fun details(kind: TitleKind, imdbId: String): Title?
}

/** Wikidata original languages per IMDb id (batched). An id missing from the map = no Wikidata entry. */
interface MovieLanguageSource {
    suspend fun originalLanguages(imdbIds: List<String>): Map<String, Set<String>>
}

/** What the UI shows during a search. */
sealed interface SearchState {
    /** Query too short (under 2 characters): show nothing. */
    data object Idle : SearchState

    /** Online search running; [shown] = what is already known. */
    data class Loading(val shown: List<Title>) : SearchState

    /** [offersMobileData]: off Wi-Fi with saved matches only; the screen then offers "Search online with mobile data". */
    data class Results(val titles: List<Title>, val offersMobileData: Boolean = false) : SearchState

    /** Nothing found; [hiddenByFilters] = something exists but the current filters hide it. */
    data class NoResults(val hiddenByFilters: Boolean) : SearchState

    /** Not on Wi-Fi and nothing saved matched: ask before using mobile data for this one search. */
    data object NeedsMobileDataConsent : SearchState

    /** Online search failed or timed out; [shown] = saved matches (may be empty). */
    data class Failed(val shown: List<Title>) : SearchState
}

/** One search. [loaded] = titles already in the app (saved/scanned) of any section; [allowMobileData] covers this search only. */
data class SearchRequest(
    val query: String,
    val kind: TitleKind,
    val filters: Filters,
    val loaded: List<Title>,
    val allowMobileData: Boolean = false,
)

/** What the ViewModel needs from the search; lets ViewModel tests use a fake. */
interface TitleSearcher {
    fun search(request: SearchRequest): Flow<SearchState>
}
