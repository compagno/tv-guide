package com.tvguide.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.EpisodeFreshness
import com.tvguide.app.domain.detail.EpisodeTiles
import com.tvguide.app.domain.detail.MovieRelease
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.scan.WifiMonitor
import com.tvguide.app.domain.similar.SimilarTitles
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** The badge next to the title. */
enum class DetailBadge { NEW_EPISODE, RECENT_EPISODE, NEW_RELEASE }

/** Everything the detail screen draws. */
data class TitleDetailUiState(
    val ref: TitleRef,
    /** Best known title: fresh or saved details, else the scan cache; null if nothing is known yet. */
    val title: Title? = null,
    val load: DetailsState = DetailsState.Loading(null),
    /** Details to draw (fresh, or the saved copy while loading / after a failure); null if none. */
    val details: TitleDetails? = null,
    /** TV only, and only when episodes are known. */
    val episodeTiles: EpisodeTiles? = null,
    val badge: DetailBadge? = null,
    /** "Similar shows" / "Similar movies"; empty = row hidden. */
    val similar: List<Title> = emptyList(),
    val likedIds: Set<String> = emptySet(),
    val dislikedIds: Set<String> = emptySet(),
    val watchLaterIds: Set<String> = emptySet(),
    val overviewExpanded: Boolean = false,
    val lastChange: TrackingChange? = null,
    /** Live: true while the device is on Wi-Fi. Drives the trailer button (it is disabled whenever this is false). */
    val onWifi: Boolean = true,
    /** The NEW last aired episode is marked as watched. Always false when the episode is not new. */
    val lastAiredWatched: Boolean = false,
) {
    /** The trailer opens YouTube, which needs Wi-Fi: the button is shown but disabled otherwise. */
    val trailerEnabled: Boolean get() = onWifi

    val isLiked: Boolean get() = ref.id in likedIds
    val isDisliked: Boolean get() = ref.id in dislikedIds
    val isWatchLater: Boolean get() = ref.id in watchLaterIds
}

/** What the detail screen can do. Defaults do nothing so tests only set what they check. */
data class TitleDetailActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadWithMobileData: () -> Unit = {},
    val onToggleOverview: () -> Unit = {},
    val onToggleLike: (Title) -> Unit = {},
    val onToggleDislike: (Title) -> Unit = {},
    val onToggleWatchLater: (Title) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    /** Opens the Cast page of a person from the Cast row. */
    val onOpenCast: (PersonRef) -> Unit = {},
    /** Opens the YouTube link outside the app. */
    val onOpenTrailer: (String) -> Unit = {},
    /** Marks the NEW last aired episode as watched, or removes the mark. */
    val onToggleLastAiredWatched: () -> Unit = {},
)

/**
 * State holder of the detail screen. The title is in [SavedStateHandle] under [KEY_ID] / [KEY_KIND]
 * (so it survives process death); "overview expanded" is saved there too. The one-time mobile data
 * consent is kept in memory only, so a new screen always asks again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TitleDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val details: TitleDetailsRepository,
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val titleCache: TitleCache,
    private val clock: Clock,
    wifi: WifiMonitor,
    private val watchedEpisodes: WatchedEpisodes,
) : ViewModel() {

    /** One load: the number makes a Retry different from the previous request; [allowMobileData] covers this load only. */
    private data class LoadRequest(val attempt: Int = 0, val allowMobileData: Boolean = false)

    private val ref = TitleRef(
        id = requireNotNull(savedState.get<String>(KEY_ID)) { "title id missing" },
        kind = TitleKind.valueOf(requireNotNull(savedState.get<String>(KEY_KIND)) { "title kind missing" }),
    )
    private val request = MutableStateFlow(LoadRequest())
    private val lastChange = MutableStateFlow<TrackingChange?>(null)
    private var pendingUndo: (suspend () -> Unit)? = null
    private val expanded = savedState.getStateFlow(KEY_OVERVIEW_EXPANDED, false)

    private val loadState = request.flatMapLatest { details.load(ref, it.allowMobileData) }

    /** The saved scan list of this section: the first source of a title to show, and the pool for "Similar". */
    private val cachedTitles = flow { emit(titleCache.load(ref.kind)) }

    private data class Lists(val likedIds: Set<String>, val dislikedIds: Set<String>, val watchLaterIds: Set<String>, val onWifi: Boolean, val watched: Map<String, EpisodeRef>)

    private val tasteIds = combine(taste.observeIds(Taste.LIKED), taste.observeIds(Taste.DISLIKED)) { liked, disliked -> liked to disliked }

    private val lists = combine(tasteIds, watchLater.observeIds(), wifi.wifiChanges, watchedEpisodes.watched) { (liked, disliked), w, onWifi, watched ->
        Lists(liked, disliked, w, onWifi, watched)
    }

    /** Everything the screen draws. */
    val uiState: StateFlow<TitleDetailUiState> = combine(
        loadState, cachedTitles, lists, expanded, lastChange,
    ) { load, cached, lists, isExpanded, change ->
        build(load, cached, lists, isExpanded, change)
    }.stateIn(
        viewModelScope,
        // Stops listening (Wi-Fi, lists) shortly after the screen is closed; 5 seconds survive a rotation.
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        TitleDetailUiState(ref, overviewExpanded = expanded.value),
    )

    private fun build(load: DetailsState, cached: List<Title>, lists: Lists, isExpanded: Boolean, change: TrackingChange?): TitleDetailUiState {
        val shownDetails = detailsOf(load)
        val title = shownDetails?.title ?: cached.firstOrNull { it.id == ref.id }
        val today = LocalDate.now(clock)
        val tiles = shownDetails?.takeIf { ref.kind == TitleKind.TV && it.episodes.isNotEmpty() }
            ?.let { EpisodeTiles.from(it.episodes, today) }
        return TitleDetailUiState(
            ref = ref,
            title = title,
            load = load,
            details = shownDetails,
            episodeTiles = tiles,
            badge = badgeOf(title, tiles, today),
            similar = title?.let { SimilarTitles.pick(it, cached, today) }.orEmpty(),
            likedIds = lists.likedIds,
            dislikedIds = lists.dislikedIds,
            watchLaterIds = lists.watchLaterIds,
            overviewExpanded = isExpanded,
            lastChange = change,
            onWifi = lists.onWifi,
            lastAiredWatched = tiles?.lastAired.let { it != null && it.freshness == EpisodeFreshness.NEW && lists.watched[ref.id] == it.ref },
        )
    }

    /** The details to draw: fresh ones, or the saved copy while loading / after a failure. */
    private fun detailsOf(load: DetailsState): TitleDetails? = when (load) {
        is DetailsState.Loaded -> load.details
        is DetailsState.Loading -> load.saved?.details
        is DetailsState.Failed -> load.saved?.details
        DetailsState.NeedsMobileData -> null
    }

    private fun badgeOf(title: Title?, tiles: EpisodeTiles?, today: LocalDate): DetailBadge? {
        if (title == null) return null
        if (title.kind == TitleKind.MOVIE) return if (MovieRelease.isNew(title.premiered, today)) DetailBadge.NEW_RELEASE else null
        return when (tiles?.lastAired?.freshness) {
            EpisodeFreshness.NEW -> DetailBadge.NEW_EPISODE
            EpisodeFreshness.RECENT -> DetailBadge.RECENT_EPISODE
            else -> null
        }
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Loads again after a failure. */
    fun retry() {
        request.value = LoadRequest(request.value.attempt + 1)
    }

    /** Loads now over mobile data, for this one load only. */
    fun loadWithMobileData() {
        request.value = LoadRequest(request.value.attempt + 1, allowMobileData = true)
    }

    /** Expands or collapses the long overview text; kept across rotation. */
    fun toggleOverview() {
        savedState[KEY_OVERVIEW_EXPANDED] = !expanded.value
    }

    /** Likes (or un-likes) the shown title or a Similar card. Liking a disliked title clears the dislike. */
    fun toggleLike(title: Title) {
        viewModelScope.launch {
            val result = taste.toggleLike(title)
            lastChange.value = TrackingChange(TrackingList.FAVOURITES, result.title, added = result.now == Taste.LIKED)
            pendingUndo = { taste.undo(result) }
        }
    }

    /** Dislikes (or removes the dislike of) the shown title or a Similar card. Disliking a liked title clears the like. */
    fun toggleDislike(title: Title) {
        viewModelScope.launch {
            val result = taste.toggleDislike(title)
            lastChange.value = TrackingChange(TrackingList.FAVOURITES, result.title, added = result.now == Taste.DISLIKED, disliked = true)
            pendingUndo = { taste.undo(result) }
        }
    }

    /** Adds or removes [title] from Watch later (the shown title, or a Similar card). */
    fun toggleWatchLater(title: Title) {
        viewModelScope.launch {
            val result = watchLater.toggle(title)
            lastChange.value = TrackingChange(TrackingList.WATCH_LATER, result.title, result.added)
            pendingUndo = { watchLater.undo(result) }
        }
    }

    /** Toggles Like for the title on screen. Does nothing while the title is still unknown (buttons are disabled). */
    fun toggleShownLike() {
        uiState.value.title?.let { toggleLike(it) }
    }

    /** Toggles Dislike for the title on screen. Does nothing while the title is still unknown. */
    fun toggleShownDislike() {
        uiState.value.title?.let { toggleDislike(it) }
    }

    /** Toggles Watch later for the title on screen. Does nothing while the title is still unknown. */
    fun toggleShownWatchLater() {
        uiState.value.title?.let { toggleWatchLater(it) }
    }

    /**
     * Marks the NEW last aired episode as watched, or removes the mark. Does nothing when there is no new episode
     * (the button is only shown for one).
     */
    fun toggleLastAiredWatched() {
        val state = uiState.value
        val tile = state.episodeTiles?.lastAired?.takeIf { it.freshness == EpisodeFreshness.NEW } ?: return
        viewModelScope.launch {
            if (state.lastAiredWatched) watchedEpisodes.unmark(ref.id) else watchedEpisodes.mark(ref.id, tile.ref)
        }
    }

    /** Reverses the last Like / Dislike / Watch later change. */
    fun undoLastChange() {
        val undo = pendingUndo ?: return
        pendingUndo = null
        lastChange.value = null
        viewModelScope.launch { undo() }
    }

    /** Forgets the last change (its message is gone, so Undo is no longer possible). */
    fun dismissChange() {
        pendingUndo = null
        lastChange.value = null
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_ID = "title_id"
        const val KEY_KIND = "title_kind"
        private const val KEY_OVERVIEW_EXPANDED = "overview_expanded"
    }
}
