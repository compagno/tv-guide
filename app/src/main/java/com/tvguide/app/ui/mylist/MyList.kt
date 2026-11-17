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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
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
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.watchlist.GenreOption
import com.tvguide.app.domain.watchlist.RuntimeBackfill
import com.tvguide.app.domain.watchlist.WatchlistGenres
import com.tvguide.app.domain.watchlist.WatchlistSort
import com.tvguide.app.domain.watchlist.WatchlistSorter
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.components.EpisodeBadge
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.ui.home.EpisodeLineRow
import com.tvguide.app.ui.home.metaLine
import com.tvguide.app.ui.home.WithBackToTop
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
data class MyListEntry(
    val item: FavouriteItem,
    val alsoInOtherList: Boolean,
    /** The value of the sorted field for the card's meta line ("52 min"); null for smart order or when missing. */
    val sortValue: String? = null,
)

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
    /** Sort and Genre controls exist on Liked and Watch later only (not on Disliked). */
    val showTools: Boolean = false,
    val sort: WatchlistSort = WatchlistSort.SMART,
    /** Selected genres of this page and section (only genres that still exist). */
    val selectedGenres: Set<String> = emptySet(),
    /** Genre chips of the shown section, with counts from this page. */
    val genreOptions: List<GenreOption> = emptyList(),
    /** Shown entries that have no value for the sorted field (they are listed last). */
    val missingValueCount: Int = 0,
)

/** What a list page can do. */
data class MyListActions(
    val onSelectKind: (TitleKind) -> Unit = {},
    val onOpenTitle: (Title) -> Unit = {},
    /** The "Browse ..." button of the empty state: goes to Home. */
    val onBrowse: () -> Unit = {},
    /** The back arrow of the Disliked page (opened from More). Null: the page has no back arrow (Liked, Watch later). */
    val onBack: (() -> Unit)? = null,
    val onSelectSort: (WatchlistSort) -> Unit = {},
    val onToggleGenre: (String) -> Unit = {},
    /** Clears the genres of this section (panel "Clear" and the empty-result button). */
    val onClearGenres: () -> Unit = {},
    /** The toolbar "Reset": back to smart order and no genres in this section. */
    val onReset: () -> Unit = {},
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
    private val watchedEpisodes: WatchedEpisodes,
    private val runtimeBackfill: RuntimeBackfill = RuntimeBackfill.None,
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
        val dislikedShows: List<Title>,
        val dislikedMovies: List<Title>,
    ) {
        fun of(list: TrackingList, kind: TitleKind): List<Title> = when (list) {
            TrackingList.FAVOURITES -> if (kind == TitleKind.TV) favouriteShows else favouriteMovies
            TrackingList.WATCH_LATER -> if (kind == TitleKind.TV) watchLaterShows else watchLaterMovies
            TrackingList.DISLIKED -> if (kind == TitleKind.TV) dislikedShows else dislikedMovies
        }
    }

    private val saved = combine(
        taste.observe(TitleKind.TV, Taste.LIKED), taste.observe(TitleKind.MOVIE, Taste.LIKED),
        watchLater.observe(TitleKind.TV), watchLater.observe(TitleKind.MOVIE),
    ) { favShows, favMovies, laterShows, laterMovies -> Saved(favShows, favMovies, laterShows, laterMovies, emptyList(), emptyList()) }
        .combine(taste.observe(TitleKind.TV, Taste.DISLIKED)) { saved, shows -> saved.copy(dislikedShows = shows) }
        .combine(taste.observe(TitleKind.MOVIE, Taste.DISLIKED)) { saved, movies -> saved.copy(dislikedMovies = movies) }

    init {
        // Liked and Watch later fill in missing runtimes once (Wi-Fi only); the Disliked page has no sorting.
        if (list != TrackingList.DISLIKED) viewModelScope.launch { runtimeBackfill.runIfNeeded() }
    }

    /** Everything the screen draws. */
    val uiState: StateFlow<MyListUiState> = combine(preferences.preferences, saved, watchedEpisodes.watched) { prefs, saved, watched -> Triple(prefs, saved, watched) }
        .mapLatest { (prefs, saved, watched) -> build(prefs, saved, watched) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MyListUiState(list = list, kind = preferences.lastKnownKind))

    private suspend fun build(prefs: UserPreferences, saved: Saved, watched: Map<String, EpisodeRef>): MyListUiState {
        val kind = prefs.kind
        // The "Also in ..." hint only exists between Liked and Watch later; the Disliked page marks nothing.
        val otherList = when (list) {
            TrackingList.FAVOURITES -> TrackingList.WATCH_LATER
            TrackingList.WATCH_LATER -> TrackingList.FAVOURITES
            TrackingList.DISLIKED -> null
        }
        val otherIds = otherList?.let { other -> saved.of(other, kind).map { it.id }.toSet() }.orEmpty()
        val today = LocalDate.now(clock)
        val hasTools = list != TrackingList.DISLIKED
        val allTitles = saved.of(list, kind)
        val sort = if (hasTools) prefs.watchlistSort(list) else WatchlistSort.SMART
        // Genres come from this section's titles only; a stored genre no title has any more is dropped.
        val genreOptions = if (hasTools) WatchlistGenres.options(allTitles, emptySet()) else emptyList()
        val selectedGenres = prefs.watchlistGenres(list, kind).mapNotNull { stored ->
            genreOptions.firstOrNull { it.name.equals(stored, ignoreCase = true) }?.name
        }.toSet().takeIf { hasTools }.orEmpty()
        pruneStaleGenres(prefs, kind, selectedGenres, hasTools && allTitles.isNotEmpty())
        val shownTitles = WatchlistGenres.filter(allTitles, selectedGenres)
        val items = WatchlistSorter.sort(
            episodeInfoFor(shownTitles).map { (title, info) ->
                // Only the Liked page lets a watched new episode move a show down.
                val watchedMark = list == TrackingList.FAVOURITES && WatchedEpisodes.isNewEpisodeWatched(info.newEpisode, watched[title.id])
                FavouriteItem(title, info, newEpisodeWatched = watchedMark)
            },
            sort,
            today,
        )
        return MyListUiState(
            kind = kind,
            list = list,
            entries = items.map { MyListEntry(it, alsoInOtherList = it.title.id in otherIds, sortValue = WatchlistSorter.valueText(it, sort)) },
            showTools = hasTools,
            sort = sort,
            selectedGenres = selectedGenres,
            genreOptions = genreOptions,
            missingValueCount = WatchlistSorter.missingValueCount(items, sort),
            count = saved.of(list, kind).size,
            otherSectionCount = saved.of(list, if (kind == TitleKind.TV) TitleKind.MOVIE else TitleKind.TV).size,
        )
    }

    /**
     * Removes stored genres that no title has any more, so they cannot silently apply again later. Skipped while the
     * page has no titles at all (that may only mean the lists are still loading).
     */
    private fun pruneStaleGenres(prefs: UserPreferences, kind: TitleKind, kept: Set<String>, allowed: Boolean) {
        val stored = prefs.watchlistGenres(list, kind)
        if (!allowed || stored.isEmpty() || stored.size == kept.size && stored.all { it in kept }) return
        viewModelScope.launch { preferences.setWatchlistGenres(list, kind, kept) }
    }

    /** Looks up episode info for each title; a failed lookup only affects that title. */
    private suspend fun episodeInfoFor(titles: List<Title>): List<Pair<Title, EpisodeInfo>> = coroutineScope {
        titles.map { title -> async { title to episodeInfo.infoFor(title) } }.awaitAll()
    }

    // ---- user actions ------------------------------------------------------------------------------

    /** Saves the sort of this page (shared by TV and Movies). */
    fun selectSort(sort: WatchlistSort) {
        viewModelScope.launch { preferences.setWatchlistSort(list, sort) }
    }

    /** Adds or removes one genre of the shown section; any selected genre matches. */
    fun toggleGenre(genre: String) {
        viewModelScope.launch {
            // Read the stored selection (not the screen state, which can lag behind a quick second tap).
            val prefs = preferences.preferences.first()
            val current = prefs.watchlistGenres(list, prefs.kind)
            val updated = if (current.any { it.equals(genre, ignoreCase = true) }) {
                current.filterNot { it.equals(genre, ignoreCase = true) }.toSet()
            } else {
                current + genre
            }
            preferences.setWatchlistGenres(list, prefs.kind, updated)
        }
    }

    /** Clears the genres of the shown section only. */
    fun clearGenres() {
        val kind = uiState.value.kind
        viewModelScope.launch { preferences.setWatchlistGenres(list, kind, emptySet()) }
    }

    /** Smart order and no genres in the shown section. */
    fun reset() {
        val kind = uiState.value.kind
        viewModelScope.launch {
            preferences.setWatchlistSort(list, WatchlistSort.SMART)
            preferences.setWatchlistGenres(list, kind, emptySet())
        }
    }

    /** Switches between TV shows and movies (the same choice as on Home). */
    fun selectKind(kind: TitleKind) {
        viewModelScope.launch { preferences.setKind(kind) }
    }
}

// ---- screen -------------------------------------------------------------------------------------------------

private fun TrackingList.label() = when (this) {
    TrackingList.FAVOURITES -> "Liked"
    TrackingList.WATCH_LATER -> "Watch later"
    TrackingList.DISLIKED -> "Disliked"
}

/** "TV shows" / "movies" (lower case, plural) used inside sentences. */
private fun TitleKind.words() = if (this == TitleKind.TV) "TV shows" else "movies"

/**
 * Body of the Liked page and the Watch later page (no ViewModel), so it can be tested on its own. Header with the
 * section toggle, then the cards or an empty state. Cards have no thumbs up or bookmark: titles are removed from
 * Home or the detail screen.
 */
@Composable
fun MyListContent(state: MyListUiState, actions: MyListActions, modifier: Modifier = Modifier) {
    val layout = LocalLayoutSpec.current
    Column(modifier.fillMaxSize()) {
        ScreenHeader(state, actions)
        // With tools on, a genre that matches nothing still shows the toolbar (the page itself is not empty).
        val hasToolsContent = state.showTools && state.count > 0
        if (state.entries.isEmpty() && !hasToolsContent) {
            EmptyState(state, actions)
        } else {
            val gridState = rememberLazyGridState()
            var genrePanelOpen by rememberSaveable { mutableStateOf(false) }
            WithBackToTop(gridState) { gridModifier ->
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(layout.listCardMinWidth),
                    state = gridState,
                    contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                    modifier = gridModifier.fillMaxSize(),
                ) {
                    if (hasToolsContent) {
                        item(key = "tools", span = { GridItemSpan(maxLineSpan) }, contentType = "tools") {
                            Column {
                                WatchlistToolbar(state, actions, genrePanelOpen) { genrePanelOpen = !genrePanelOpen }
                                GenrePanel(genrePanelOpen, state, actions)
                                SummaryLine(state)
                            }
                        }
                    }
                    if (state.entries.isEmpty()) {
                        item(key = "no-match", span = { GridItemSpan(maxLineSpan) }, contentType = "no-match") { NoMatchState(state, actions) }
                    }
                    items(state.entries, key = { it.item.title.id }) { entry -> MyListCard(entry, state.list, state.sort, actions, Modifier.animateItem()) }
                }
            }
        }
    }
}

/** Page title on the left, the TV Shows | Movies toggle on the right. */
@Composable
private fun ScreenHeader(state: MyListUiState, actions: MyListActions) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.onBack?.let { onBack ->
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        }
        Text(state.list.label(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        SegmentedToggle(state.kind, actions.onSelectKind)
    }
}

/** Empty state of the Disliked page: explains where Dislike is; no Browse button (nothing to browse for). */
@Composable
private fun DislikedEmptyState(kind: TitleKind) {
    val isTv = kind == TitleKind.TV
    Column(
        Modifier.fillMaxSize().padding(Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.CenterVertically),
    ) {
        Icon(
            Icons.Filled.ThumbUp, contentDescription = null, tint = AppColors.Disliked,
            modifier = Modifier.size(40.dp).graphicsLayer { scaleY = -1f }, // thumb down: the core icon set has only thumb up
        )
        Text(if (isTv) "No disliked TV shows" else "No disliked movies", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            if (isTv) "TV shows you dislike are listed here. Use Dislike on a show's detail screen."
            else "Movies you dislike are listed here. Use Dislike on a movie's detail screen.",
            style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyState(state: MyListUiState, actions: MyListActions) {
    if (state.list == TrackingList.DISLIKED) return DislikedEmptyState(state.kind)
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

/** The card's meta line; while a field sort is on, the sorted value is added in the secondary accent (muted when missing). */
@Composable
private fun MetaLine(title: Title, sortValue: String?, sort: WatchlistSort) {
    val base = metaLine(title)
    val missingText = when (sort) {
        WatchlistSort.RATING_HIGHEST, WatchlistSort.RATING_LOWEST -> "No rating"
        WatchlistSort.RUNTIME_SHORTEST, WatchlistSort.RUNTIME_LONGEST -> "Runtime not saved yet"
        else -> null
    }
    val isRating = sort == WatchlistSort.RATING_HIGHEST || sort == WatchlistSort.RATING_LOWEST
    val valueText = when {
        sortValue == null -> missingText
        isRating -> "\u2605 $sortValue"
        else -> sortValue
    }
    val text = buildAnnotatedString {
        append(base)
        if (valueText != null) {
            if (base.isNotEmpty()) append(" \u00B7 ")
            val style = if (sortValue == null) SpanStyle(color = AppColors.OnMuted) else SpanStyle(color = AppColors.AccentSecondary, fontWeight = FontWeight.Bold)
            withStyle(style) { append(valueText) }
        }
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyListCard(entry: MyListEntry, list: TrackingList, sort: WatchlistSort, actions: MyListActions, modifier: Modifier = Modifier) {
    val title = entry.item.title
    val layout = LocalLayoutSpec.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AppColors.Surface)
            .clickable { actions.onOpenTitle(title) }
            .padding(Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Box(Modifier.width(if (layout.isExpanded) 110.dp else 84.dp).aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium)) {
            PosterImage(title, Modifier.fillMaxSize(), showScrim = false)
            EpisodeInfoFormatter.cardBadge(entry.item.episodeInfo, entry.item.newEpisodeWatched)?.let {
                EpisodeBadge(it, Modifier.align(Alignment.TopStart).padding(4.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title.name, style = MaterialTheme.typography.titleMedium)
            MetaLine(title, entry.sortValue, sort)
            // The "- watched" suffix is part of the New episode line; Watch later ignores marks.
            val showWatched = list == TrackingList.FAVOURITES && entry.item.newEpisodeWatched
            EpisodeInfoFormatter.lines(entry.item.episodeInfo, showWatched).forEach { EpisodeLineRow(it) }
            if (entry.alsoInOtherList) {
                Text(
                    if (list == TrackingList.FAVOURITES) "Also in Watch later" else "Also Liked",
                    style = MaterialTheme.typography.labelMedium, color = AppColors.AccentSecondary,
                )
            }
        }
    }
}
