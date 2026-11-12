package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.ranking.TitleRelevance
import com.tvguide.app.domain.scan.PagerStatus
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.scan.TopPager
import com.tvguide.app.domain.scan.WifiMonitor
import com.tvguide.app.domain.taste.DislikeRules
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** What the See all (Top) list shows. [titles] is the FULL list: saved scan titles first, then lazily loaded ones. */
data class SeeAllTopUiState(
    val titles: List<Title> = emptyList(),
    /** A page is being fetched: the screen shows the skeleton row. */
    val isLoading: Boolean = false,
    /** False once the catalog ended or the page cap was reached. */
    val hasMore: Boolean = true,
    /** The last page failed: the screen shows an inline error with Retry. */
    val failed: Boolean = false,
    /** Not on Wi-Fi, so nothing is loaded: the screen shows a small note. */
    val offWifi: Boolean = false,
    /** Ids of disliked titles, so cards can be marked when "Show disliked" is on. */
    val dislikedIds: Set<String> = emptySet(),
    /**
     * The titles saved by the scan have been read. Until then an empty list does NOT mean "nothing here", so the
     * screen must not ask for more (that made the list load everything the moment it opened).
     */
    val savedTitlesLoaded: Boolean = true, // true by default so plain states in tests and previews can load; the ViewModel starts it false
)

/**
 * Lazy loading for See all (Top). The screen calls [onNearBottom]; this class decides whether to load.
 * The next page number is kept in [SavedStateHandle] so it survives rotation and process death.
 * A filter or section change starts over (cancels a running load, clears extras, back to the first lazy page).
 */
@HiltViewModel
class SeeAllTopViewModel @Inject constructor(
    private val preferences: UserPreferencesStore,
    private val pager: TopPager,
    private val cache: TitleCache,
    taste: TasteRepository,
    network: WifiMonitor,
    private val savedState: SavedStateHandle,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    /** Everything that changes while the list is open. */
    private data class Session(
        val kind: TitleKind = TitleKind.TV,
        val filters: Filters = Filters.NONE,
        val scanTitles: List<Title> = emptyList(),
        val loadedTitles: List<Title> = emptyList(),
        val isLoading: Boolean = false,
        val failed: Boolean = false,
        val endReached: Boolean = false,
        /** The saved scan titles were read from the cache for this section and these filters. */
        val savedTitlesLoaded: Boolean = false,
    )

    private val session = MutableStateFlow(Session())
    private var loadJob: Job? = null

    /** Completed once the first section/filters are known, so an early scroll waits for them. */
    private val ready = CompletableDeferred<Unit>()

    /** Everything the screen draws. */
    val uiState: StateFlow<SeeAllTopUiState> = combine(
        session,
        network.wifiChanges,
        preferences.preferences.map { it.filters.showDisliked }.distinctUntilChanged(),
        taste.observeIds(Taste.DISLIKED),
    ) { state, onWifi, showDisliked, dislikedIds ->
        // Same rule as the Top row on Home: disliked titles are hidden unless "Show disliked" is on.
        val all = (state.scanTitles + state.loadedTitles).distinctBy { it.id }
        val visible = DislikeRules.hideDisliked(all, dislikedIds, Filters(showDisliked = showDisliked))
        val hasMore = hasMore(state, visibleCount = visible.size)
        SeeAllTopUiState(
            titles = SeeAllLimit.cap(visible),
            dislikedIds = dislikedIds,
            isLoading = state.isLoading,
            hasMore = hasMore,
            failed = state.failed,
            offWifi = !onWifi && hasMore,
            savedTitlesLoaded = state.savedTitlesLoaded,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SeeAllTopUiState(savedTitlesLoaded = false))

    init {
        viewModelScope.launch {
            var first = true
            preferences.preferences
                .map { it.kind to it.filters.forScan(it.kind) } // "Show disliked" only changes the display, not the loading
                .distinctUntilChanged()
                .collect { (kind, filters) ->
                    startOver(kind, filters, isFirst = first)
                    first = false
                    ready.complete(Unit)
                }
        }
    }

    /** Called by the screen when the end of the list is near. Does nothing while loading, after a failure, or at the end. */
    fun onNearBottom() {
        val state = session.value
        if (loadJob?.isActive == true || state.isLoading || state.failed || !uiState.value.hasMore) return
        load()
    }

    /** The "Retry" button: tries the failed page again. */
    fun retry() {
        if (!session.value.failed) return
        session.value = session.value.copy(failed = false)
        load()
    }

    /** More can be loaded unless the catalog ended, the page cap is reached or [SeeAllLimit.MAX_TITLES] titles are shown ([visibleCount] counts the same list as the screen). */
    private fun hasMore(state: Session, visibleCount: Int) =
        !state.endReached && nextPage() < TopPager.MAX_PAGES && visibleCount < SeeAllLimit.MAX_TITLES

    private fun nextPage(): Int = savedState[KEY_NEXT_PAGE] ?: FIRST_LAZY_PAGE

    private suspend fun startOver(kind: TitleKind, filters: Filters, isFirst: Boolean) {
        // The very first call is the start of the screen: keep a load that was already asked for and the saved page
        // number (the saved titles in the cache already include earlier loads).
        if (!isFirst) {
            loadJob?.cancel()
            savedState[KEY_NEXT_PAGE] = FIRST_LAZY_PAGE
        }
        // Publish the NEW section and filters first: the cache read below suspends, and a scroll in that gap must
        // not start a load for the old ones.
        val keepLoading = isFirst && loadJob?.isActive == true
        session.value = Session(kind, filters, isLoading = keepLoading)
        val saved = visibleSavedTitles(kind, filters)
        session.value = session.value.copy(scanTitles = saved, savedTitlesLoaded = true)
    }

    /** The titles the scan saved, with the same rules as the Top row. */
    private suspend fun visibleSavedTitles(kind: TitleKind, filters: Filters): List<Title> {
        val today = LocalDate.now(clock)
        val relevant = cache.load(kind).filter { kind == TitleKind.MOVIE || TitleRelevance.isRelevant(it, today) }
        return relevant.filter { filters.matches(it) }
    }

    private fun load() {
        loadJob = viewModelScope.launch {
            ready.await()
            val start = session.value.copy(isLoading = true)
            val knownIds = (start.scanTitles + start.loadedTitles).map { it.id }.toSet()
            session.value = start
            val result = pager.loadMore(start.kind, start.filters, nextPage(), knownIds)
            val current = session.value
            if (current.kind != start.kind || current.filters != start.filters) return@launch // a newer list took over
            savedState[KEY_NEXT_PAGE] = result.nextPage
            session.value = session.value.let { now ->
                now.copy(
                    loadedTitles = now.loadedTitles + result.newTitles,
                    isLoading = false,
                    failed = result.status == PagerStatus.FAILED,
                    endReached = now.endReached || result.status == PagerStatus.END_OF_CATALOG,
                )
            }
        }
    }

    private companion object {
        const val KEY_NEXT_PAGE = "top_next_page"

        /** The scan already loaded the first pages, so lazy loading continues right after them. */
        val FIRST_LAZY_PAGE = CinemetaTopSource.MAX_PAGES
    }
}
