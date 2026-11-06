package com.tvguide.app.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.EpisodeTiles
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.scan.WifiMonitor
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock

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
    val favouriteIds: Set<String> = emptySet(),
    val watchLaterIds: Set<String> = emptySet(),
    val overviewExpanded: Boolean = false,
    val lastChange: TrackingChange? = null,
    /** Live: true while the device is on Wi-Fi. Drives the trailer button (it is disabled whenever this is false). */
    val onWifi: Boolean = true,
) {
    /** The trailer opens YouTube, which needs Wi-Fi: the button is shown but disabled otherwise. */
    val trailerEnabled: Boolean get() = onWifi

    val isFavourite: Boolean get() = ref.id in favouriteIds
    val isWatchLater: Boolean get() = ref.id in watchLaterIds
}

/** What the detail screen can do. Defaults do nothing so tests only set what they check. */
data class TitleDetailActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadWithMobileData: () -> Unit = {},
    val onToggleOverview: () -> Unit = {},
    val onToggleFavourite: (Title) -> Unit = {},
    val onToggleWatchLater: (Title) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    /** Opens the YouTube link outside the app. */
    val onOpenTrailer: (String) -> Unit = {},
)

/**
 * State holder of the detail screen. The title is in [SavedStateHandle] under [KEY_ID] / [KEY_KIND]
 * (so it survives process death); "overview expanded" is saved there too. The one-time mobile data
 * consent is kept in memory only. STUB: written test-first.
 */
class TitleDetailViewModel(
    savedState: SavedStateHandle,
    details: TitleDetailsRepository,
    favourites: FavouritesRepository,
    watchLater: WatchLaterRepository,
    titleCache: TitleCache,
    clock: Clock,
    wifi: WifiMonitor,
) : ViewModel() {
    val uiState: StateFlow<TitleDetailUiState> get() = TODO("Title detail feature")

    /** Loads again after a failure. */
    fun retry(): Unit = TODO("Title detail feature")

    /** Loads now over mobile data, for this one load only. */
    fun loadWithMobileData(): Unit = TODO("Title detail feature")

    fun toggleOverview(): Unit = TODO("Title detail feature")

    /** Works for the shown title and for the hearts on similar cards. */
    fun toggleFavourite(title: Title): Unit = TODO("Title detail feature")

    fun toggleWatchLater(title: Title): Unit = TODO("Title detail feature")

    /** Toggles Favourite for the title on screen. Does nothing while the title is still unknown (buttons are disabled). */
    fun toggleShownFavourite(): Unit = TODO("Title detail feature")

    /** Toggles Watch later for the title on screen. Does nothing while the title is still unknown. */
    fun toggleShownWatchLater(): Unit = TODO("Title detail feature")

    fun undoLastChange(): Unit = TODO("Title detail feature")

    fun dismissChange(): Unit = TODO("Title detail feature")

    companion object {
        const val KEY_ID = "title_id"
        const val KEY_KIND = "title_kind"
    }
}

/** The detail screen body (no ViewModel), so it can be tested on its own. STUB: written test-first. */
@Composable
fun TitleDetailContent(state: TitleDetailUiState, actions: TitleDetailActions, modifier: Modifier = Modifier): Unit =
    TODO("Title detail feature")
