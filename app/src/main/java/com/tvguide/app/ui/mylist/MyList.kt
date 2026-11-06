package com.tvguide.app.ui.mylist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.favourites.MyListSorter
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.ui.components.AppSnackbar
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.components.EpisodeBadge
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.ui.components.TrackingChangeSnackbar
import com.tvguide.app.ui.home.EpisodeLineRow
import com.tvguide.app.ui.home.metaLine
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** One card of a list page. [alsoInOtherList]: the title is on the other list too (shows the small hint). */
data class MyListEntry(val item: FavouriteItem, val alsoInOtherList: Boolean)

/**
 * Everything a list page (Liked or Watch later) draws. [list] says which page it is, [kind] is the section.
 * [count] = titles of this page in the selected section. [otherSectionCount] = titles of this page in the other
 * section (used by the "empty section, other has items" message).
 */
data class MyListUiState(
    val list: TrackingList = TrackingList.FAVOURITES,
    val kind: TitleKind = TitleKind.TV,
    val entries: List<MyListEntry> = emptyList(),
    val count: Int = 0,
    val otherSectionCount: Int = 0,
    val lastChange: TrackingChange? = null,
)

/** What a list page can do. */
data class MyListActions(
    val onSelectKind: (TitleKind) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    val onRemove: (Title) -> Unit = {},
    /** The "Browse ..." button of the empty state: goes to Home. */
    val onBrowse: () -> Unit = {},
    /** "Undo" on the snackbar that follows a removal. */
    val onUndo: () -> Unit = {},
    /** The snackbar went away without Undo (after 3 seconds). */
    val onDismissChange: () -> Unit = {},
)

/**
 * State holder of one list page, per section, sorted by `MyListSorter`, filters never apply. One class serves both
 * pages: [list] tells which one (it is given when the screen creates the ViewModel, see [Factory]).
 * The section is stored in the preferences (DataStore) and shared with Home.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = MyListViewModel.Factory::class)
class MyListViewModel @AssistedInject constructor(
    @Assisted private val list: TrackingList,
    private val preferences: UserPreferencesStore,
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val episodeInfo: EpisodeInfoProvider,
    private val clock: Clock,
) : ViewModel() {

    /** Creates the ViewModel of the Liked page or of the Watch later page. */
    @AssistedFactory
    interface Factory {
        fun create(list: TrackingList): MyListViewModel
    }

    /** All four lists (two lists, two sections) as they are right now. */
    private data class Saved(
        val favouriteShows: List<Title>,
        val favouriteMovies: List<Title>,
        val watchLaterShows: List<Title>,
        val watchLaterMovies: List<Title>,
    ) {
        fun of(list: TrackingList, kind: TitleKind): List<Title> = when (list) {
            TrackingList.FAVOURITES -> if (kind == TitleKind.TV) favouriteShows else favouriteMovies
            TrackingList.WATCH_LATER -> if (kind == TitleKind.TV) watchLaterShows else watchLaterMovies
        }
    }

    private val lastChange = MutableStateFlow<TrackingChange?>(null)
    private var pendingUndo: (suspend () -> Unit)? = null

    private val saved = combine(
        taste.observe(TitleKind.TV, Taste.LIKED), taste.observe(TitleKind.MOVIE, Taste.LIKED),
        watchLater.observe(TitleKind.TV), watchLater.observe(TitleKind.MOVIE),
    ) { favShows, favMovies, laterShows, laterMovies -> Saved(favShows, favMovies, laterShows, laterMovies) }

    /** Everything the screen draws. */
    val uiState: StateFlow<MyListUiState> = combine(preferences.preferences, saved, lastChange) { prefs, saved, change ->
        Triple(prefs, saved, change)
    }
        .mapLatest { (prefs, saved, change) -> build(prefs, saved, change) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MyListUiState(list = list))

    private suspend fun build(prefs: UserPreferences, saved: Saved, change: TrackingChange?): MyListUiState {
        val kind = prefs.kind
        val otherList = if (list == TrackingList.FAVOURITES) TrackingList.WATCH_LATER else TrackingList.FAVOURITES
        val otherIds = saved.of(otherList, kind).map { it.id }.toSet()
        val today = LocalDate.now(clock)
        val items = MyListSorter.sort(
            episodeInfoFor(saved.of(list, kind)).map { (title, info) -> FavouriteItem(title, info) },
            today,
        )
        return MyListUiState(
            kind = kind,
            list = list,
            entries = items.map { MyListEntry(it, alsoInOtherList = it.title.id in otherIds) },
            count = saved.of(list, kind).size,
            otherSectionCount = saved.of(list, if (kind == TitleKind.TV) TitleKind.MOVIE else TitleKind.TV).size,
            lastChange = change,
        )
    }

    /** Looks up episode info for each title; a failed lookup only affects that title. */
    private suspend fun episodeInfoFor(titles: List<Title>): List<Pair<Title, EpisodeInfo>> = coroutineScope {
        titles.map { title -> async { title to episodeInfo.infoFor(title) } }.awaitAll()
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Switches between TV shows and movies (the same choice as on Home). */
    fun selectKind(kind: TitleKind) {
        viewModelScope.launch { preferences.setKind(kind) }
    }

    /** Removes [title] from the list on screen (thumbs up or bookmark on the card). */
    fun remove(title: Title) {
        viewModelScope.launch {
            if (list == TrackingList.FAVOURITES) {
                val result = taste.toggleLike(title)
                pendingUndo = { taste.undo(result) }
                lastChange.value = TrackingChange(list, result.title, added = result.now == Taste.LIKED)
            } else {
                val result = watchLater.toggle(title)
                pendingUndo = { watchLater.undo(result) }
                lastChange.value = TrackingChange(list, result.title, result.added)
            }
        }
    }

    /** Puts back what the last removal took away. */
    fun undoLastChange() {
        val undo = pendingUndo ?: return
        pendingUndo = null
        lastChange.value = null
        viewModelScope.launch { undo() }
    }

    /** Forgets the last removal (its message is gone, so Undo is no longer possible). */
    fun dismissChange() {
        pendingUndo = null
        lastChange.value = null
    }
}

// ---- screen -------------------------------------------------------------------------------------------------

private fun TrackingList.label() = if (this == TrackingList.FAVOURITES) "Liked" else "Watch later"

private fun TrackingList.subtitleText() = if (this == TrackingList.FAVOURITES) "Titles you liked" else "Titles to watch later"

private fun TitleKind.sectionName() = if (this == TitleKind.TV) "TV Shows" else "Movies"

/** "TV shows" / "movies" (lower case, plural) used inside sentences. */
private fun TitleKind.words() = if (this == TitleKind.TV) "TV shows" else "movies"

/**
 * Body of the Liked page and the Watch later page (no ViewModel), so it can be tested on its own. Header with the
 * section toggle, then the cards or an empty state; removal messages with Undo appear at the bottom.
 */
@Composable
fun MyListContent(state: MyListUiState, actions: MyListActions, modifier: Modifier = Modifier) {
    val layout = LocalLayoutSpec.current
    val snackbarHost = remember { SnackbarHostState() }
    TrackingChangeSnackbar(state.lastChange, snackbarHost, actions.onUndo, actions.onDismissChange)
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(state, actions)
            if (state.entries.isEmpty()) {
                EmptyState(state, actions)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(layout.listCardMinWidth),
                    contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.entries, key = { it.item.title.id }) { entry -> MyListCard(entry, state.list, actions, Modifier.animateItem()) }
                }
            }
        }
        SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).padding(Spacing.Md)) { AppSnackbar(it) }
    }
}

/** Page title and subtitle on the left, the TV Shows | Movies toggle on the right. */
@Composable
private fun ScreenHeader(state: MyListUiState, actions: MyListActions) {
    val layout = LocalLayoutSpec.current
    val subtitle = listOfNotNull(state.list.subtitleText(), state.kind.sectionName(), state.count.takeIf { it > 0 }?.toString())
        .joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.list.label(), style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        SegmentedToggle(state.kind, actions.onSelectKind)
    }
}

@Composable
private fun EmptyState(state: MyListUiState, actions: MyListActions) {
    val isLiked = state.list == TrackingList.FAVOURITES
    val otherKind = if (state.kind == TitleKind.TV) TitleKind.MOVIE else TitleKind.TV
    val other = state.otherSectionCount
    val heading = when {
        !isLiked -> "Nothing to watch later"
        else -> "No liked ${state.kind.words()} yet"
    }
    val text = when {
        !isLiked -> "Open any title and tap Watch later to keep it here for when you have time. It does not change what we suggest."
        state.kind == TitleKind.TV -> "Tap the thumbs up on any title and it appears here. Liked shows also tell you when a new episode drops."
        else -> "Tap the thumbs up on any title and it appears here. Liked movies help us suggest more you will enjoy."
    }
    Column(
        Modifier.fillMaxSize().padding(Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.CenterVertically),
    ) {
        Icon(
            if (isLiked) Icons.Filled.ThumbUp else BookmarkFilled,
            contentDescription = null,
            tint = if (isLiked) AppColors.Liked else AppColors.Accent,
            modifier = Modifier.size(40.dp),
        )
        Text(heading, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center)
        if (other > 0) {
            val noun = if (otherKind == TitleKind.TV) (if (other == 1) "TV show" else "TV shows") else (if (other == 1) "movie" else "movies")
            Text(
                "You have $other $noun in ${state.list.label()}.",
                style = MaterialTheme.typography.bodyMedium, color = AppColors.OnBackground, textAlign = TextAlign.Center,
            )
            EmptyStateButton("Show ${otherKind.words()}", primary = true) { actions.onSelectKind(otherKind) }
        }
        EmptyStateButton("Browse ${state.kind.words()}", primary = other == 0, onClick = actions.onBrowse)
    }
}

@Composable
private fun EmptyStateButton(label: String, primary: Boolean, onClick: () -> Unit) {
    if (primary) {
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent, contentColor = AppColors.OnAccent)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(onClick = onClick) { Text(label, style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyListCard(entry: MyListEntry, list: TrackingList, actions: MyListActions, modifier: Modifier = Modifier) {
    val title = entry.item.title
    val layout = LocalLayoutSpec.current
    val isFavourites = list == TrackingList.FAVOURITES
    Box(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AppColors.Surface)
            .clickable { actions.onOpenTitle(title) }
            .padding(Spacing.Md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            Box(Modifier.width(if (layout.isExpanded) 110.dp else 84.dp).aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium)) {
                PosterImage(title, Modifier.fillMaxSize(), showScrim = false)
                EpisodeInfoFormatter.cardBadge(entry.item.episodeInfo)?.let {
                    EpisodeBadge(it, Modifier.align(Alignment.TopStart).padding(4.dp))
                }
            }
            Column(Modifier.weight(1f).padding(end = 44.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title.name, style = MaterialTheme.typography.titleMedium)
                Text(metaLine(title), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
                EpisodeInfoFormatter.lines(entry.item.episodeInfo).forEach { EpisodeLineRow(it) }
                if (entry.alsoInOtherList) {
                    Text(
                        if (isFavourites) "Also in Watch later" else "Also Liked",
                        style = MaterialTheme.typography.labelMedium, color = AppColors.AccentSecondary,
                    )
                }
            }
        }
        // Thumbs up on Liked, accent bookmark on Watch later: both remove the title from the list on screen.
        val removeDescription = "Remove ${title.name} from ${list.label()}"
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClickLabel = removeDescription) { actions.onRemove(title) }
                .semantics { contentDescription = removeDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isFavourites) Icons.Filled.ThumbUp else BookmarkFilled,
                contentDescription = null,
                tint = if (isFavourites) AppColors.Liked else AppColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
