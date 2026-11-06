package com.tvguide.app.ui.mylist

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock

/** One card of My List. [alsoInOtherList]: the title is on the other list too (shows the small hint). */
data class MyListEntry(val item: FavouriteItem, val alsoInOtherList: Boolean)

/**
 * Everything My List draws for the selected list ([mode]) and section ([kind]).
 * Counts are for the selected section. [otherSectionCount] = titles of the same list in the other section
 * (used by the "empty section, other has items" message).
 */
data class MyListUiState(
    val kind: TitleKind = TitleKind.TV,
    val mode: TrackingList = TrackingList.FAVOURITES,
    val entries: List<MyListEntry> = emptyList(),
    val favouritesCount: Int = 0,
    val watchLaterCount: Int = 0,
    val otherSectionCount: Int = 0,
    val lastChange: TrackingChange? = null,
)

/** What My List can do. */
data class MyListActions(
    val onSelectMode: (TrackingList) -> Unit = {},
    val onSelectKind: (TitleKind) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    val onRemove: (Title) -> Unit = {},
    val onBack: () -> Unit = {},
    /** "Undo" on the snackbar that follows a removal. */
    val onUndo: () -> Unit = {},
    /** The snackbar went away without Undo (after 3 seconds). */
    val onDismissChange: () -> Unit = {},
)

/**
 * State holder of My List: Favourites | Watch later, per section, sorted by `MyListSorter`, filters never apply.
 * The chosen list is stored in the preferences (DataStore). STUB: written test-first.
 */
class MyListViewModel(
    preferences: UserPreferencesStore,
    favourites: FavouritesRepository,
    watchLater: WatchLaterRepository,
    episodes: EpisodeSource,
    clock: Clock,
) : ViewModel() {
    val uiState: StateFlow<MyListUiState> get() = TODO("Watch later feature")

    fun selectMode(mode: TrackingList): Unit = TODO("Watch later feature")

    fun selectKind(kind: TitleKind): Unit = TODO("Watch later feature")

    /** Removes [title] from the list on screen (heart or bookmark on the card). */
    fun remove(title: Title): Unit = TODO("Watch later feature")

    fun undoLastChange(): Unit = TODO("Watch later feature")

    fun dismissChange(): Unit = TODO("Watch later feature")
}

/** My List body (no ViewModel), so it can be tested on its own. STUB: written test-first. */
@Composable
fun MyListContent(state: MyListUiState, actions: MyListActions, modifier: Modifier = Modifier): Unit =
    TODO("Watch later feature")
