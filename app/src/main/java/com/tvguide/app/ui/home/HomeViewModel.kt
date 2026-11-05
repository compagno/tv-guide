package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.ranking.TopRanking
import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.favourites.FavouriteChange
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.hero.HeroSelector
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.scan.TitleScanner
import com.tvguide.app.domain.suggest.SuggestionEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * State holder of the Home screen.
 *
 * Who owns what:
 * - Section and filters live in [UserPreferencesStore] (DataStore), never in [SavedStateHandle].
 * - Search text and "filter panel open" live in [SavedStateHandle] so they survive rotation.
 * - The 24h / Wi-Fi-only scan rule lives in `ScanTitles`; this class asks for a scan whenever the
 *   section or the filters that matter change and simply shows the outcome.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val preferences: UserPreferencesStore,
    private val favourites: FavouritesRepository,
    private val scanner: TitleScanner,
    private val episodes: EpisodeSource,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** What the last scan produced for [kind]; titles are cleared when the section changes. */
    private data class ScanState(
        val kind: TitleKind? = null,
        val titles: List<Title> = emptyList(),
        val isScanning: Boolean = true,
        val reason: SavedDataReason? = null,
    )

    private data class Inputs(
        val prefs: UserPreferences,
        val scan: ScanState,
        val favourites: List<Title>,
        val query: String,
        val filtersExpanded: Boolean,
        val lastChange: FavouriteChange?,
        val upToDate: Boolean,
    )

    private val scanState = MutableStateFlow(ScanState())
    private val lastFavouriteChange = MutableStateFlow<FavouriteChange?>(null)
    private val upToDate = MutableStateFlow(false)
    private val preferencesLock = Mutex()
    /** Episode info per show and calendar day (a new day can turn "upcoming" into "new"); cleared after every scan. */
    private val episodeCache = mutableMapOf<Pair<String, LocalDate>, EpisodeInfo>()

    private val queryFlow = savedState.getStateFlow(KEY_QUERY, "")
    private val expandedFlow = savedState.getStateFlow(KEY_FILTERS_EXPANDED, false)

    private val favouritesOfSection = preferences.preferences
        .map { it.kind }
        .distinctUntilChanged()
        .flatMapLatest { favourites.observe(it) }

    /** Everything the screen draws. */
    val uiState: StateFlow<HomeUiState> = combine(
        combine(preferences.preferences, scanState, favouritesOfSection) { prefs, scan, favs -> Triple(prefs, scan, favs) },
        combine(queryFlow, expandedFlow, lastFavouriteChange, upToDate) { query, expanded, change, fresh -> listOf(query, expanded, change, fresh) },
    ) { (prefs, scan, favs), extras ->
        Inputs(prefs, scan, favs, extras[0] as String, extras[1] as Boolean, extras[2] as FavouriteChange?, extras[3] as Boolean)
    }
        .mapLatest { build(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            HomeUiState(searchQuery = queryFlow.value, filtersExpanded = expandedFlow.value),
        )

    init {
        startScanningWhenSectionOrFiltersChange()
    }

    // ---- scanning --------------------------------------------------------------------------------

    private fun startScanningWhenSectionOrFiltersChange() {
        viewModelScope.launch {
            preferences.preferences
                .map { it.kind to it.filters.forKind(it.kind) }
                .distinctUntilChanged()
                .collectLatest { (kind, filters) -> scan(kind, filters) }
        }
    }

    private suspend fun scan(kind: TitleKind, filters: Filters) {
        // Keep showing the old rows when only filters change; clear them when the section changes.
        upToDate.value = false
        val previous = scanState.value
        scanState.value = ScanState(kind, if (previous.kind == kind) previous.titles else emptyList(), isScanning = true)
        try {
            val outcome = scanner.scan(kind, filters)
            val reason = (outcome.status as? ScanStatus.UsedSavedData)?.reason
            episodeCache.clear() // a finished scan is a good moment to look at episodes again
            scanState.value = ScanState(kind, outcome.titles, isScanning = false, reason = reason)
            upToDate.value = outcome.status == ScanStatus.Fresh
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            scanState.value = ScanState(kind, scanState.value.titles, isScanning = false, reason = SavedDataReason.SCAN_FAILED)
        }
    }

    // ---- building the screen state -----------------------------------------------------------------

    private suspend fun build(inputs: Inputs): HomeUiState {
        val kind = inputs.prefs.kind
        val filters = inputs.prefs.filters.forKind(kind)
        val catalog = if (inputs.scan.kind == kind) inputs.scan.titles.filter { it.kind == kind } else emptyList()

        // Search sees everything that was scanned, including ended and unaired shows.
        val searchable = sortedForTop(kind, catalog.filter { filters.matches(it) })
        // Top, Hero and Suggested only show what is relevant now (TV: aired and not ended). The same rule is
        // applied in the TV source too, but the saved cache may hold older data, so we check again here.
        val today = LocalDate.now(clock)
        val relevant = if (kind == TitleKind.TV) catalog.filter { TopRanking.isRelevant(it, today) } else catalog
        val top = sortedForTop(kind, relevant.filter { filters.matches(it) })
        val favouriteItems = episodeInfoFor(inputs.favourites).map { (title, info) -> FavouriteItem(title, info) }
        val newEpisodes: Map<String, EpisodeRef> = favouriteItems
            .mapNotNull { item -> item.episodeInfo.newEpisode?.let { item.title.id to it } }
            .toMap()
        val query = inputs.query.trim()

        return HomeUiState(
            kind = kind,
            filters = inputs.prefs.filters,
            filtersExpanded = inputs.filtersExpanded,
            searchQuery = inputs.query,
            isScanning = inputs.scan.isScanning,
            savedDataReason = inputs.scan.reason,
            hero = HeroSelector.select(top, inputs.favourites, newEpisodes, filters),
            favourites = favouriteItems,
            suggested = SuggestionEngine.suggest(relevant, inputs.favourites, filters),
            top = top,
            searchResults = if (query.isEmpty()) null else searchable.filter { it.name.contains(query, ignoreCase = true) },
            showUpToDate = inputs.upToDate,
            lastFavouriteChange = inputs.lastChange,
        )
    }

    /** TV: [TopRanking] order. Movies: keep the popularity order Cinemeta gave (its ratings are not comparable). */
    private fun sortedForTop(kind: TitleKind, titles: List<Title>): List<Title> =
        if (kind == TitleKind.TV) titles.sortedWith(TopRanking.comparator) else titles

    /** Looks up episode info for each favourite; a failed lookup only affects that favourite. */
    private suspend fun episodeInfoFor(titles: List<Title>): List<Pair<Title, EpisodeInfo>> = coroutineScope {
        titles.map { title -> async { title to infoFor(title) } }.awaitAll()
    }

    private suspend fun infoFor(title: Title): EpisodeInfo {
        if (title.kind != TitleKind.TV) return EpisodeInfo.NONE
        val today = LocalDate.now(clock)
        episodeCache[title.id to today]?.let { return it }
        return try {
            EpisodeInfoResolver.resolve(episodes.episodes(title), today).also { episodeCache[title.id to today] = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            EpisodeInfo.NONE // not cached, so the next refresh tries again
        }
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Switches section; also remembered for the next launch. The search text is cleared. */
    fun selectKind(kind: TitleKind) {
        savedState[KEY_QUERY] = ""
        viewModelScope.launch { preferences.setKind(kind) }
    }

    fun toggleService(service: Service) = changeFilters { it.toggleService(service) }

    fun toggleGenre(genre: String) = changeFilters { it.toggleGenre(genre) }

    fun clearFilters() = changeFilters { Filters.NONE }

    private fun changeFilters(change: (Filters) -> Filters) {
        viewModelScope.launch {
            // Lock so two quick taps cannot both read the same old filters and lose one change.
            preferencesLock.withLock {
                val current = preferences.preferences.first().filters
                preferences.setFilters(change(current))
            }
        }
    }

    fun toggleFiltersPanel() {
        savedState[KEY_FILTERS_EXPANDED] = !expandedFlow.value
    }

    fun setSearchQuery(query: String) {
        savedState[KEY_QUERY] = query
    }

    fun toggleFavourite(title: Title) {
        viewModelScope.launch { lastFavouriteChange.value = favourites.toggle(title) }
    }

    fun undoLastFavouriteChange() {
        val change = lastFavouriteChange.value ?: return
        lastFavouriteChange.value = null
        viewModelScope.launch { favourites.undo(change) }
    }

    /** Called by the screen after it showed the "Up to date" message. */
    fun consumeUpToDate() {
        upToDate.value = false
    }

    fun dismissFavouriteMessage() {
        lastFavouriteChange.value = null
    }

    private companion object {
        const val KEY_QUERY = "search_query"
        const val KEY_FILTERS_EXPANDED = "filters_expanded"
    }
}
