package com.tvguide.app.ui.cast

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.domain.cast.CastCreditsRepository
import com.tvguide.app.domain.cast.Credit
import com.tvguide.app.domain.cast.CreditsLists
import com.tvguide.app.domain.cast.CreditsState
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Test tag of the poster grid of the Cast page. */
const val CAST_GRID_TAG = "cast_grid"

/** Test tag of the two-pane layout used in landscape and wide windows. */
const val TWO_PANES_TAG = "cast_two_panes"

/** The small marker on a poster of the Cast page: what the owner already tracks. One marker per title, Disliked first. */
enum class CreditMarker { LIKED, WATCH_LATER, DISLIKED }

/** One poster of the Cast page. */
data class CreditEntry(val credit: Credit, val marker: CreditMarker?)

/**
 * Everything the Cast page draws. [kind] is the chosen section of the toggle. [entries] are the credits of that
 * section, newest first. [otherSectionCount] = credits in the other section (for the "Show Movies (n)" button).
 * [countLine] is null while nothing is known yet.
 */
data class CastUiState(
    val person: PersonRef,
    val kind: TitleKind,
    val load: CreditsState = CreditsState.Loading(null),
    val entries: List<CreditEntry> = emptyList(),
    val otherSectionCount: Int = 0,
    val countLine: String? = null,
)

/** What the Cast page can do. */
data class CastActions(
    val onBack: () -> Unit = {},
    val onSelectKind: (TitleKind) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadWithMobileData: () -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
)

/**
 * State holder of the Cast page. The person, the origin title and the chosen section live in the [SavedStateHandle]
 * (so they survive rotation and process death). The mobile data permission is kept in memory only: every new page asks again.
 * The section toggle is local to this page; it never changes the app's section.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CastViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    credits: CastCreditsRepository,
    taste: TasteRepository,
    watchLater: WatchLaterRepository,
) : ViewModel() {

    /** One load: the number makes a Retry different from the previous request; [allowMobileData] covers this load only. */
    private data class LoadRequest(val attempt: Int = 0, val allowMobileData: Boolean = false)

    private val person = PersonRef(
        name = requireNotNull(savedState.get<String>(KEY_NAME)) { "person name missing" },
        tvMazeId = savedState.get<Long>(KEY_TV_MAZE_ID),
        photoUrl = savedState.get<String>(KEY_PHOTO),
    )
    private val origin = TitleRef(
        id = requireNotNull(savedState.get<String>(KEY_ORIGIN_ID)) { "origin id missing" },
        kind = TitleKind.valueOf(requireNotNull(savedState.get<String>(KEY_ORIGIN_KIND)) { "origin kind missing" }),
    )
    private val request = MutableStateFlow(LoadRequest())

    /** The section shown; starts as the section of the title the owner came from. */
    private val section = savedState.getStateFlow(KEY_SECTION, origin.kind.name)

    private val loadState = request.flatMapLatest { credits.load(person, origin, it.allowMobileData) }

    private data class Markers(val liked: Set<String>, val disliked: Set<String>, val watchLater: Set<String>)

    private val markers = combine(taste.observeIds(Taste.LIKED), taste.observeIds(Taste.DISLIKED), watchLater.observeIds()) { liked, disliked, later ->
        Markers(liked, disliked, later)
    }

    /** Everything the page draws. */
    val uiState: StateFlow<CastUiState> = combine(loadState, markers, section) { load, markers, sectionName ->
        build(load, markers, TitleKind.valueOf(sectionName))
    }.stateIn(
        viewModelScope,
        // Stops listening shortly after the page is closed; 5 seconds survive a rotation.
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        CastUiState(person, TitleKind.valueOf(section.value)),
    )

    private fun build(load: CreditsState, markers: Markers, kind: TitleKind): CastUiState {
        val shown = creditsOf(load)
        val inSection = shown?.let { sectionOf(it, kind) }.orEmpty()
        val other = shown?.let { sectionOf(it, otherKind(kind)) }.orEmpty()
        return CastUiState(
            person = person,
            kind = kind,
            load = load,
            entries = CreditsLists.newestFirst(inSection).map { CreditEntry(it, markerOf(it.title, markers)) },
            otherSectionCount = other.size,
            countLine = shown?.let(CreditsLists::countLine),
        )
    }

    /** The credits to draw: fresh ones, or the saved copy while loading / after a failure. */
    private fun creditsOf(load: CreditsState): PersonCredits? = when (load) {
        is CreditsState.Loaded -> load.credits
        is CreditsState.Loading -> load.saved?.credits
        is CreditsState.Failed -> load.saved?.credits
        CreditsState.NeedsMobileData -> null
    }

    private fun sectionOf(credits: PersonCredits, kind: TitleKind) = if (kind == TitleKind.TV) credits.tv else credits.movies

    private fun otherKind(kind: TitleKind) = if (kind == TitleKind.TV) TitleKind.MOVIE else TitleKind.TV

    private fun markerOf(title: Title, markers: Markers): CreditMarker? = when {
        title.id in markers.disliked -> CreditMarker.DISLIKED
        title.id in markers.liked -> CreditMarker.LIKED
        title.id in markers.watchLater -> CreditMarker.WATCH_LATER
        else -> null
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Shows another section. Only this page changes: not the app's section, no scan, no new load. Kept across rotation. */
    fun selectKind(kind: TitleKind) {
        savedState[KEY_SECTION] = kind.name
    }

    /** Loads again after a failure. */
    fun retry() {
        // Keep the mobile data permission given on this page: a retry after a failed mobile data load must not ask again.
        request.value = request.value.copy(attempt = request.value.attempt + 1)
    }

    /** Loads now over mobile data, for this one load only. */
    fun loadWithMobileData() {
        request.value = LoadRequest(request.value.attempt + 1, allowMobileData = true)
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_NAME = "person_name"
        const val KEY_TV_MAZE_ID = "person_tvmaze_id"
        const val KEY_PHOTO = "person_photo"
        const val KEY_ORIGIN_ID = "origin_id"
        const val KEY_ORIGIN_KIND = "origin_kind"
        const val KEY_SECTION = "section"
    }
}
