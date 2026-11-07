package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.favourites.MyListSorter
import com.tvguide.app.domain.ranking.TitleRelevance
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.taste.DislikeRules
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteChange
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.hero.HeroSelector
import com.tvguide.app.domain.hero.NewEpisode
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.scan.TitleScanner
import com.tvguide.app.domain.suggest.BecauseYouLiked
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.onEach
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
 * - "Filter panel open" lives in [SavedStateHandle] so it survives rotation. Search has its own SearchViewModel.
 * - The 24h / Wi-Fi-only scan rule lives in `ScanTitles`; this class asks for a scan whenever the
 *   section or the filters that matter change and simply shows the outcome.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val preferences: UserPreferencesStore,
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val scanner: TitleScanner,
    private val episodeInfo: EpisodeInfoProvider,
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

    /** The first group of things the screen depends on. */
    private data class Base(
        val prefs: UserPreferences,
        val scan: ScanState,
        val liked: List<Title>,
        val watchLater: List<Title>,
        val disliked: List<Title>,
    )

    /** The second group: small bits of screen state. */
    private data class Extras(val filtersExpanded: Boolean, val lastChange: TasteChange?, val upToDate: Boolean)

    private data class Inputs(val base: Base, val extras: Extras) {
        val prefs get() = base.prefs
        val scan get() = base.scan
        val liked get() = base.liked
        val watchLater get() = base.watchLater
        val disliked get() = base.disliked
        val filtersExpanded get() = extras.filtersExpanded
        val lastChange get() = extras.lastChange
        val upToDate get() = extras.upToDate
    }

    private val scanState = MutableStateFlow(ScanState())
    private val lastTasteChange = MutableStateFlow<TasteChange?>(null)
    private val upToDate = MutableStateFlow(false)
    private val preferencesLock = Mutex()

    /** False until the first build of the rows is done: the hint must not flash in before the likes are known. */
    private val firstBuildDone = MutableStateFlow(false)

    /** True when anything (either section) is liked. Used for the one-time hint. */
    private val anyLiked = taste.observeIds(Taste.LIKED).map { it.isNotEmpty() }.distinctUntilChanged()

    /** Disliked titles of both sections; null until loaded. The app frame uses it for the More entry and the Disliked page. */
    val dislikedCount: StateFlow<Int?> = taste.observeCount(Taste.DISLIKED)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val expandedFlow = savedState.getStateFlow(KEY_FILTERS_EXPANDED, false)

    private val likedOfSection = preferences.preferences
        .map { it.kind }
        .distinctUntilChanged()
        .flatMapLatest { taste.observe(it, Taste.LIKED) }

    private val dislikedOfSection = preferences.preferences
        .map { it.kind }
        .distinctUntilChanged()
        .flatMapLatest { taste.observe(it, Taste.DISLIKED) }

    private val watchLaterOfSection = preferences.preferences
        .map { it.kind }
        .distinctUntilChanged()
        .flatMapLatest { watchLater.observe(it) }

    /** The rows of the screen. Slow (episode lookups), so it must never decide what the filter panel shows. */
    private val builtState: StateFlow<HomeUiState> = combine(
        combine(preferences.preferences, scanState, likedOfSection, watchLaterOfSection, dislikedOfSection, ::Base),
        combine(expandedFlow, lastTasteChange, upToDate, ::Extras),
        ::Inputs,
    )
        .mapLatest { build(it) }
        .onEach { firstBuildDone.value = true }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            HomeUiState(filtersExpanded = expandedFlow.value),
        )

    /**
     * Everything the screen draws. The section, the selected filters and the panel state are laid over the rows at
     * once, straight from the preferences: a tap on a chip shows its new selection immediately, even while the
     * rows are still being rebuilt (episode lookups) or a scan is running.
     */
    val uiState: StateFlow<HomeUiState> = combine(
        builtState, preferences.preferences, expandedFlow, anyLiked, firstBuildDone,
    ) { built, prefs, expanded, anyLiked, firstBuildDone ->
        // The hint is about the whole app, not one section, so it is laid over every state here.
        val showHint = firstBuildDone && !prefs.likeHintDone && !anyLiked
        if (built.kind == prefs.kind) {
            built.copy(filters = prefs.filters, filtersExpanded = expanded, showLikeHint = showHint)
        } else {
            // Section just switched: the rows still belong to the old section, so show placeholders until they catch up.
            HomeUiState(kind = prefs.kind, filters = prefs.filters, filtersExpanded = expanded, isScanning = true, showLikeHint = showHint)
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        // The saved section from the very first frame, so the TV Shows | Movies toggle does not start on TV.
        HomeUiState(kind = preferences.lastKnownKind, filtersExpanded = expandedFlow.value),
    )

    init {
        startScanningWhenSectionOrFiltersChange()
        endHintOnFirstLike()
    }

    /** The first like (made anywhere, in either section) ends the hint for good; removing it later does not bring it back. */
    private fun endHintOnFirstLike() {
        viewModelScope.launch {
            anyLiked.first { it }
            preferences.markLikeHintDone()
        }
    }

    // ---- scanning --------------------------------------------------------------------------------

    private var lastScannedKind: TitleKind? = null

    private fun startScanningWhenSectionOrFiltersChange() {
        viewModelScope.launch {
            preferences.preferences
                // "Show disliked" only changes what is displayed, never what is fetched, so it is left out of the scan.
                .map { it.kind to it.filters.forScan(it.kind) }
                .distinctUntilChanged()
                .collectLatest { (kind, filters) ->
                    // Filter changes wait a moment so quick taps collapse into ONE scan: a newer change cancels this
                    // wait (collectLatest) or the running scan. The first scan and section switches start at once.
                    val onlyFiltersChanged = lastScannedKind == kind
                    lastScannedKind = kind
                    if (onlyFiltersChanged) {
                        scanState.value = scanState.value.copy(isScanning = true)
                        delay(FILTER_DEBOUNCE_MS)
                    }
                    scan(kind, filters)
                }
        }
    }

    private suspend fun scan(kind: TitleKind, filters: Filters) {
        // Keep showing the old rows when only filters change. When the section changes, show the SAVED titles of the
        // new section at once (never the old section's): the scan then refreshes them.
        upToDate.value = false
        val previous = scanState.value
        // Say "scanning, nothing yet" for the new section BEFORE the suspending cache read below. Otherwise the screen
        // briefly sees the new section with the old (finished) scan state: empty rows and no skeletons.
        if (previous.kind != kind) scanState.value = ScanState(kind, emptyList(), isScanning = true)
        val shown = if (previous.kind == kind && previous.titles.isNotEmpty()) previous.titles else savedTitlesOrEmpty(kind)
        scanState.value = ScanState(kind, shown, isScanning = true)
        try {
            val outcome = scanner.scan(kind, filters)
            val reason = (outcome.status as? ScanStatus.UsedSavedData)?.reason
            scanState.value = ScanState(kind, outcome.titles, isScanning = false, reason = reason)
            upToDate.value = outcome.status == ScanStatus.Fresh
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            scanState.value = ScanState(kind, scanState.value.titles, isScanning = false, reason = SavedDataReason.SCAN_FAILED)
        }
    }

    /** Saved titles for instant display; a cache problem must never stop the scan itself. */
    private suspend fun savedTitlesOrEmpty(kind: TitleKind): List<Title> = try {
        scanner.savedTitles(kind)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        emptyList()
    }

    // ---- building the screen state -----------------------------------------------------------------

    private suspend fun build(inputs: Inputs): HomeUiState {
        val kind = inputs.prefs.kind
        val filters = inputs.prefs.filters.forKind(kind)
        // The liked / disliked / Watch later flows switch to the new section a moment after the preferences do, so
        // for a short time they can still hold the old section's titles: never show those.
        val liked = inputs.liked.filter { it.kind == kind }
        val watchLater = inputs.watchLater.filter { it.kind == kind }
        val disliked = inputs.disliked.filter { it.kind == kind }
        val catalog = if (inputs.scan.kind == kind) inputs.scan.titles.filter { it.kind == kind } else emptyList()

        // Top, Hero and the Because rows only show what is relevant now (TV: aired and not ended). The same rule is
        // applied in the TV source too, but the saved cache may hold older data, so we check again here.
        val today = LocalDate.now(clock)
        val relevant = if (kind == TitleKind.TV) catalog.filter { TitleRelevance.isRelevant(it, today) } else catalog
        val dislikedIds = disliked.map { it.id }.toSet()
        val top = DislikeRules.hideDisliked(relevant.filter { filters.matches(it) }, dislikedIds, filters) // Cinemeta's popularity order is kept
        val favouriteItems = MyListSorter.sort(
            episodeInfoFor(liked).map { (title, info) -> FavouriteItem(title, info) },
            today,
        )
        val watchLaterItems = episodeInfoFor(watchLater)
        val newEpisodes: Map<String, NewEpisode> = (favouriteItems.map { it.title to it.episodeInfo } + watchLaterItems)
            .mapNotNull { (title, info) -> newEpisodeOf(info)?.let { title.id to it } }
            .toMap()

        return HomeUiState(
            kind = kind,
            filters = inputs.prefs.filters,
            filtersExpanded = inputs.filtersExpanded,
            // Also "scanning" in the instant after a section switch, before the scan state caught up (no empty-rows flicker).
            isScanning = inputs.scan.isScanning || inputs.scan.kind != kind,
            savedDataReason = inputs.scan.reason,
            hero = HeroSelector.selectSlides(top, liked, watchLater, newEpisodes, filters, today, disliked),
            liked = favouriteItems,
            dislikedIds = dislikedIds,
            becauseRows = BecauseYouLiked.rows(relevant, liked, filters, disliked, watchLater.map { it.id }.toSet()),
            top = top,
            showUpToDate = inputs.upToDate,
            lastTasteChange = inputs.lastChange,
            rowsLoaded = true,
        )
    }

    /** A show has a "new episode" when the resolver found one and knows the day it aired. */
    private fun newEpisodeOf(info: EpisodeInfo): NewEpisode? {
        val episode = info.newEpisode ?: return null
        return info.latestAiredDate?.let { NewEpisode(episode, it) }
    }

    /** Looks up episode info for each title; a failed lookup only affects that title. */
    private suspend fun episodeInfoFor(titles: List<Title>): List<Pair<Title, EpisodeInfo>> = coroutineScope {
        titles.map { title -> async { title to episodeInfo.infoFor(title) } }.awaitAll()
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Switches section; also remembered for the next launch. The search text is cleared. */
    fun selectKind(kind: TitleKind) {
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

    /** The user closed the hint with its X. */
    fun dismissLikeHint() {
        viewModelScope.launch { preferences.markLikeHintDone() }
    }

    fun toggleFiltersPanel() {
        savedState[KEY_FILTERS_EXPANDED] = !expandedFlow.value
    }

    /** Switches the "Show disliked" filter; it is saved with the other filters. */
    fun toggleShowDisliked() = changeFilters { it.toggleShowDisliked() }

    /** Likes the title, or removes the like. A dislike is cleared. */
    fun toggleLike(title: Title) {
        viewModelScope.launch { lastTasteChange.value = taste.toggleLike(title) }
    }

    /** Dislikes the title, or removes the dislike. A like is cleared. */
    fun toggleDislike(title: Title) {
        viewModelScope.launch { lastTasteChange.value = taste.toggleDislike(title) }
    }

    fun undoLastTasteChange() {
        val change = lastTasteChange.value ?: return
        lastTasteChange.value = null
        viewModelScope.launch { taste.undo(change) }
    }

    /** Called by the screen after it showed the "Up to date" message. */
    fun consumeUpToDate() {
        upToDate.value = false
    }

    fun dismissTasteMessage() {
        lastTasteChange.value = null
    }

    private companion object {
        const val KEY_FILTERS_EXPANDED = "filters_expanded"

        /** Quick filter taps within this time become one scan. */
        const val FILTER_DEBOUNCE_MS = 300L
    }
}
