package com.tvguide.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.episodes.CardBadge
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.BackToTopButton
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.FilterButton
import com.tvguide.app.ui.components.FilterPanel
import com.tvguide.app.ui.components.HeroBanner
import com.tvguide.app.ui.components.CarouselSkeleton
import com.tvguide.app.ui.components.HeroSkeleton
import com.tvguide.app.ui.components.OfflineIndicator
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.RevealRow
import com.tvguide.app.ui.components.rememberReducedMotion
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.domain.suggest.ForYou
import com.tvguide.app.domain.suggest.RefreshOutcome
import com.tvguide.app.ui.components.ScanStatusPill
import com.tvguide.app.ui.components.SearchField
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.domain.search.SearchState
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchContent
import com.tvguide.app.ui.search.SearchUiState
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Everything the user can do on Home, as plain functions so screens stay easy to preview and test. */
data class HomeActions(
    val onSelectKind: (TitleKind) -> Unit,
    val onSearchChange: (String) -> Unit,
    val onToggleFilterPanel: () -> Unit,
    val onToggleService: (Service) -> Unit,
    val onToggleGenre: (String) -> Unit,
    val onClearFilters: () -> Unit,
    val onToggleLike: (Title) -> Unit,
    val onToggleDislike: (Title) -> Unit,
    val onToggleShowDisliked: () -> Unit,
    val onTitleClick: (Title) -> Unit,
    val onSeeAll: (SeeAllList) -> Unit,
    /** "See all" of the Because row of this liked title. */
    val onSeeAllBecause: (Title) -> Unit,
    /** The user closed the one-time "Like a title" hint. */
    val onDismissLikeHint: () -> Unit = {},
    /** The refresh icons: each answers with what happened, so the row can show the feedback. */
    val onRefreshTop: () -> RefreshOutcome = { RefreshOutcome.NoOtherSuggestions },
    val onRefreshForYou: () -> RefreshOutcome = { RefreshOutcome.NoOtherSuggestions },
    val onRefreshBecause: (Title) -> RefreshOutcome = { RefreshOutcome.NoOtherSuggestions },
)

/** Lets a carousel reuse the layout of a scrolled-away poster card for the next one. */
internal const val POSTER_CONTENT_TYPE = "poster"

/** Which list a "See all" screen shows. */
enum class SeeAllList { LIKED, TOP, FOR_YOU }

/** Words used in row titles: "shows" or "movies". */
internal fun TitleKind.plural(): String = if (this == TitleKind.TV) "shows" else "movies"

/** Second caption line of a poster: service and first genre. */
internal fun Title.caption(): String = listOfNotNull(service?.displayName, genres.firstOrNull()).joinToString(" · ")

/**
 * Remembers how far (in dp) the user scrolled down, for the back-to-top arrow.
 * Created by the caller (saved across rotation, kept while other screens are open) and passed in.
 */
class ScrollDistanceState(initialDp: Float = 0f) {
    var distanceDp by mutableFloatStateOf(initialDp)

    companion object {
        val Saver = androidx.compose.runtime.saveable.Saver<ScrollDistanceState, Float>(
            save = { it.distanceDp },
            restore = { ScrollDistanceState(it) },
        )
    }
}

@Composable
fun rememberScrollDistanceState(): ScrollDistanceState =
    androidx.compose.runtime.saveable.rememberSaveable(saver = ScrollDistanceState.Saver) { ScrollDistanceState() }

internal class ScrollDistanceConnection(
    private val state: ScrollDistanceState,
    private val density: Float,
    private val gridState: LazyGridState,
) : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        state.distanceDp = ScrollDistance.next(state.distanceDp, consumed.y, density, gridState.canScrollBackward)
        return Offset.Zero
    }
}

/** The Home screen: top bar, filters, hero, carousels, search results and the back-to-top arrow. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    search: SearchUiState,
    actions: HomeActions,
    searchActions: SearchActions,
    gridState: LazyGridState,
    scrollDistance: ScrollDistanceState,
    modifier: Modifier = Modifier,
    /** True when animations are off: rows and the hint change instantly. A parameter so tests can set it. */
    reducedMotion: Boolean = rememberReducedMotion(),
    /** Shows a short message (snackbar), for example "No other suggestions right now". */
    onShowMessage: (String) -> Unit = {},
) {
    val layout = LocalLayoutSpec.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val connection = remember(density, gridState, scrollDistance) { ScrollDistanceConnection(scrollDistance, density, gridState) }
    // At the very top the distance is exactly 0, which fixes any drift from fling rounding.
    LaunchedEffect(gridState.canScrollBackward) { if (!gridState.canScrollBackward) scrollDistance.distanceDp = 0f }
    val showBackToTop by remember { derivedStateOf { BackToTopPolicy.shouldShow(scrollDistance.distanceDp) } }

    val likedIds = remember(state.liked) { state.liked.map { it.title.id }.toSet() }
    val badges = remember(state.liked) {
        state.liked.mapNotNull { item ->
            EpisodeInfoFormatter.cardBadge(item.episodeInfo, item.newEpisodeWatched)?.let { item.title.id to it }
        }.toMap()
    }
    val rows = rememberHomeRows(state, reducedMotion)
    val activeFilterCount = state.filters.forKind(state.kind).activeCount
    val isSearching = search.state != SearchState.Idle

    Column(modifier.fillMaxSize()) {
        TopBar(state, search.query, actions, activeFilterCount)
        FilterPanel(
            visible = state.filtersExpanded,
            kind = state.kind,
            filters = state.filters,
            onToggleService = actions.onToggleService,
            onToggleGenre = actions.onToggleGenre,
            onToggleShowDisliked = actions.onToggleShowDisliked,
            onClear = actions.onClearFilters,
        )
        if (state.isOffline) OfflineIndicator()
        if (state.isScanning) ScanStatusPill(scanLabel(state))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (isSearching) {
                SearchContent(search, searchActions)
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(layout.posterWidth - 8.dp),
                    // Every row already carries a Lg gap below it, so only the rest of the old bottom space is added.
                    contentPadding = PaddingValues(bottom = Spacing.Xl - Spacing.Lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                    // No vertical spacing here: every row carries its own bottom gap, so a row that is animating in or
                    // out brings its gap with it and nothing jumps.
                    modifier = Modifier.fillMaxSize().nestedScroll(connection),
                ) {
                    homeRows(state, rows, likedIds, badges, actions, onShowMessage) { gridState.isScrollInProgress }
                }
            }
            BackToTopOverlay(
                visible = showBackToTop,
                // Jump instantly (no scroll animation) as the design says.
                onClick = { scope.launch { gridState.scrollToItem(0) } },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = Spacing.Sm, end = Spacing.Md),
            )
        }
    }
}

private fun scanLabel(state: HomeUiState): String {
    val services = state.filters.forKind(state.kind).services
    val what = if (services.isEmpty()) state.kind.plural() else services.joinToString(", ") { it.displayName }
    return "Scanning $what…"
}

/** Adds one item that spans the full grid width, followed by the gap to the next row. */
private fun LazyGridScope.fullWidth(
    key: String,
    content: @Composable () -> Unit,
) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { Box(Modifier.padding(bottom = Spacing.Lg)) { content() } }
}

/** Like [fullWidth], but the row grows / fades in and collapses out as [reveal] says. */
private fun LazyGridScope.revealRow(
    key: String,
    reveal: RowReveal,
    delayMillis: Int,
    reducedMotion: Boolean,
    content: @Composable () -> Unit,
) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) {
        RevealRow(visible = reveal.visible, delayMillis = delayMillis, reducedMotion = reducedMotion, onHidden = reveal.onHidden) {
            Box(Modifier.padding(bottom = Spacing.Lg)) { content() }
        }
    }
}

/**
 * The animation state of the two rows that appear with the first like: "Your picks" and the first "Because you liked"
 * row, plus the content they keep drawing while they collapse.
 */
private class HomeRows(
    val likedReveal: RowReveal,
    val shownLiked: List<FavouriteItem>,
    val becauseReveal: RowReveal,
    val shownFirstBecause: BecauseRow?,
    val reducedMotion: Boolean,
)

@Composable
private fun rememberHomeRows(state: HomeUiState, reducedMotion: Boolean): HomeRows {
    // While the rows of a new section are loading (rowsLoaded is false) the rows keep their state: no collapse flicker.
    val likedWanted = rememberSettled(state.likedPreview.isNotEmpty(), settled = state.rowsLoaded)
    val firstBecause = state.becauseRowsPreview.firstOrNull()
    val becauseWanted = rememberSettled(firstBecause != null, settled = state.rowsLoaded)
    // Values from before the change: only a change after the rows were loaded animates (not app start, not a section switch).
    val rowsLoadedBefore = rememberPrevious(state.rowsLoaded)
    val likedWantedBefore = rememberPrevious(likedWanted)
    return HomeRows(
        likedReveal = rememberRowReveal(likedWanted, animateIn = rowsLoadedBefore),
        shownLiked = rememberLastNonEmpty(state.likedPreview),
        // The Because row animates only together with "Your picks" (the first like); later on it just appears.
        becauseReveal = rememberRowReveal(becauseWanted, animateIn = rowsLoadedBefore && !likedWantedBefore),
        shownFirstBecause = rememberLastNonEmpty(listOfNotNull(firstBecause)).firstOrNull(),
        reducedMotion = reducedMotion,
    )
}

private fun LazyGridScope.homeRows(
    state: HomeUiState,
    rows: HomeRows,
    likedIds: Set<String>,
    badges: Map<String, CardBadge>,
    actions: HomeActions,
    onShowMessage: (String) -> Unit,
    isListScrolling: () -> Boolean,
) {
    val word = state.kind.plural()
    fullWidth("hero") {
        if (state.showSkeletons) HeroSkeleton() else HeroBanner(
            items = state.hero,
            isLiked = { it in likedIds },
            onToggleLike = { actions.onToggleLike(it.title) },
            isDisliked = { it in state.dislikedIds },
            onToggleDislike = { actions.onToggleDislike(it.title) },
            onClick = { actions.onTitleClick(it.title) },
            isListScrolling = isListScrolling,
            reducedMotion = rows.reducedMotion,
            likeHint = state.showLikeHint,
            onDismissLikeHint = actions.onDismissLikeHint,
        )
    }
    // "Your picks" exists only while something is liked (it grows in with the first like).
    if (rows.likedReveal.inList) {
        revealRow("liked", rows.likedReveal, delayMillis = 0, reducedMotion = rows.reducedMotion) {
            TitleCarousel(
                title = "Your picks",
                subtitle = "Your saved $word",
                onSeeAll = { actions.onSeeAll(SeeAllList.LIKED) },
                isEmpty = false,
                emptyText = "",
            ) {
                items(rows.shownLiked, key = { it.title.id }, contentType = { POSTER_CONTENT_TYPE }) { item ->
                    CarouselCard(item.title, likedIds, state.dislikedIds, badges, item.title.caption(), false, actions)
                }
            }
        }
    }
    if (state.showSkeletons) {
        fullWidth("because-skeleton") { CarouselSkeleton() }
    } else {
        val firstRow = rows.shownFirstBecause
        if (rows.becauseReveal.inList && firstRow != null) {
            revealRow("because-${firstRow.becauseOf.id}", rows.becauseReveal, Motion.ROW_REVEAL_STAGGER_MS, rows.reducedMotion) {
                BecauseCarousel(state, firstRow, likedIds, badges, actions, onShowMessage, rows.reducedMotion)
            }
        }
        state.becauseRowsPreview.drop(1).forEach { row ->
            fullWidth("because-${row.becauseOf.id}") { BecauseCarousel(state, row, likedIds, badges, actions, onShowMessage, rows.reducedMotion) }
        }
    }
    if (!state.showSkeletons && state.forYou.isNotEmpty()) {
        val likedGenres = state.liked.flatMap { it.title.genres }.map { it.lowercase() }.toSet()
        fullWidth("for-you") {
            TitleCarousel(
                title = ForYou.TITLE,
                subtitle = ForYou.SUBTITLE,
                onSeeAll = { actions.onSeeAll(SeeAllList.FOR_YOU) },
                isEmpty = false,
                emptyText = "",
                refresh = RefreshSpec(actions.onRefreshForYou, onShowMessage, rows.reducedMotion),
            ) {
                itemsIndexed(state.forYouPreview, key = { _, it -> it.id }, contentType = { _, _ -> POSTER_CONTENT_TYPE }) { index, title ->
                    CarouselCard(title, likedIds, state.dislikedIds, badges, genresIn(title, likedGenres), true, actions, index, rows.reducedMotion)
                }
            }
        }
    }
    fullWidth("top") {
        if (state.showSkeletons) CarouselSkeleton() else TitleCarousel(
            title = "Top $word",
            subtitle = "Most popular right now",
            onSeeAll = { actions.onSeeAll(SeeAllList.TOP) },
            isEmpty = state.topPreview.isEmpty(),
            emptyText = "No $word match your filters.",
            refresh = RefreshSpec(actions.onRefreshTop, onShowMessage, rows.reducedMotion),
        ) {
            itemsIndexed(state.topPreview, key = { _, it -> it.id }, contentType = { _, _ -> POSTER_CONTENT_TYPE }) { index, title ->
                CarouselCard(title, likedIds, state.dislikedIds, badges, title.caption(), false, actions, index, rows.reducedMotion)
            }
        }
    }
}

/** One "Because you liked <Title>" row. */
@Composable
private fun BecauseCarousel(
    state: HomeUiState,
    row: BecauseRow,
    likedIds: Set<String>,
    badges: Map<String, CardBadge>,
    actions: HomeActions,
    onMessage: (String) -> Unit,
    reducedMotion: Boolean,
) {
    // The reason lives in the row header, so the cards only show the genres they share with the liked title.
    // The subtitle counts ALL titles of the row; the preview row is capped for the carousel.
    val fullRow = state.becauseRow(row.becauseOf.id) ?: row
    TitleCarousel(
        titleContent = { BecauseTitle(row.becauseOf.name) },
        subtitle = fullRow.subtitle(state.kind),
        onSeeAll = { actions.onSeeAllBecause(row.becauseOf) },
        isEmpty = false,
        emptyText = "",
        refresh = RefreshSpec({ actions.onRefreshBecause(row.becauseOf) }, onMessage, reducedMotion),
    ) {
        itemsIndexed(row.titles, key = { _, it -> it.id }, contentType = { _, _ -> POSTER_CONTENT_TYPE }) { index, title ->
            CarouselCard(title, likedIds, state.dislikedIds, badges, sharedGenres(title, row.becauseOf), true, actions, index, reducedMotion)
        }
    }
}

@Composable
private fun CarouselCard(
    title: Title,
    likedIds: Set<String>,
    dislikedIds: Set<String>,
    badges: Map<String, CardBadge>,
    caption: String,
    captionIsReason: Boolean,
    actions: HomeActions,
    index: Int = 0,
    reducedMotion: Boolean = false,
) {
    PosterCard(
        title = title,
        isLiked = title.id in likedIds,
        isDisliked = title.id in dislikedIds,
        badge = badges[title.id],
        caption = caption,
        captionIsReason = captionIsReason,
        onClick = { actions.onTitleClick(title) },
        onToggleLike = { actions.onToggleLike(title) },
        modifier = Modifier.width(LocalLayoutSpec.current.posterWidth).refreshReveal(title.id, index, reducedMotion),
    )
}

/** Header of a "Because you liked" row: the fixed prefix never shrinks, only the liked title is cut with an ellipsis. */
@Composable
private fun BecauseTitle(likedName: String) {
    Row {
        Text("Because you liked ", style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        Text(
            likedName, style = MaterialTheme.typography.titleMedium, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** How many shared genres a Because card caption names. */
private const val MAX_SHARED_GENRES = 2

/** The genres [title] shares with [liked] (at most [MAX_SHARED_GENRES]), shown as the card caption in a Because row. */
internal fun sharedGenres(title: Title, liked: Title): String {
    val likedGenres = liked.genres.map { it.lowercase() }.toSet()
    return title.genres.filter { it.lowercase() in likedGenres }.take(MAX_SHARED_GENRES).joinToString(", ")
}

/** The genres of [title] that appear in [likedGenres] (lower case), at most [MAX_SHARED_GENRES]: the caption in the For you row. */
internal fun genresIn(title: Title, likedGenres: Set<String>): String =
    title.genres.filter { it.lowercase() in likedGenres }.take(MAX_SHARED_GENRES).joinToString(", ")

/** What a row needs to offer the refresh icon. */
class RefreshSpec(
    /** Called when the icon is pressed; answers what happened. */
    val onRefresh: () -> RefreshOutcome,
    /** Shows a short message (snackbar) when nothing differs. */
    val onMessage: (String) -> Unit,
    /** Animations are off: no spin, no rise. */
    val reducedMotion: Boolean,
)

/** Row title, subtitle, "See all" and a horizontally scrolling list of posters. */
@Composable
private fun TitleCarousel(
    title: String,
    subtitle: String,
    onSeeAll: (() -> Unit)?,
    isEmpty: Boolean,
    emptyText: String,
    refresh: RefreshSpec? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) = TitleCarousel(
    titleContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
    subtitle = subtitle, onSeeAll = onSeeAll, isEmpty = isEmpty, emptyText = emptyText, refresh = refresh, content = content,
)

/** Same as above with a custom title (used by the Because rows). [onSeeAll] null hides the button. */
@Composable
private fun TitleCarousel(
    titleContent: @Composable () -> Unit,
    subtitle: String,
    onSeeAll: (() -> Unit)?,
    isEmpty: Boolean,
    emptyText: String,
    refresh: RefreshSpec? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val layout = LocalLayoutSpec.current
    val refreshState = rememberRefreshRowState()
    val listState = rememberLazyListState()
    // After a refresh the new cards start at the left again.
    LaunchedEffect(refreshState.tick) { if (refreshState.tick > 0) listState.scrollToItem(0) }
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                titleContent()
                val updated = refreshState.feedback
                Text(
                    updated ?: subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (updated != null) AppColors.AccentSecondary else AppColors.OnMuted,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (refresh != null && !isEmpty) {
                    RefreshIconButton(
                        spinKey = refreshState.tick,
                        reducedMotion = refresh.reducedMotion,
                        onClick = { refreshState.onOutcome(refresh.onRefresh(), refresh.onMessage) },
                    )
                }
                if (onSeeAll != null) TextButton(onClick = onSeeAll) {
                    Text("See all", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
                }
            }
        }
        if (isEmpty) {
            EmptyMessage(emptyText)
        } else {
            ProvideRefreshRow(refreshState) {
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = layout.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun TopBar(state: HomeUiState, searchQuery: String, actions: HomeActions, activeFilterCount: Int) {
    val layout = LocalLayoutSpec.current
    val brand: @Composable () -> Unit = {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("TV")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = AppColors.Accent))
                append("Guide")
                pop()
            },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
        )
    }
    if (layout.useNavRail) {
        // Medium and wide windows: everything on one line.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = layout.gutter, vertical = if (layout.isShort) Spacing.Sm else Spacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        ) {
            brand()
            SegmentedToggle(state.kind, actions.onSelectKind)
            SearchField(searchQuery, actions.onSearchChange, Modifier.weight(1f))
            FilterButton(activeFilterCount, state.filtersExpanded, actions.onToggleFilterPanel)
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Md, bottom = Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                brand()
                SegmentedToggle(state.kind, actions.onSelectKind)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                SearchField(searchQuery, actions.onSearchChange, Modifier.weight(1f))
                FilterButton(activeFilterCount, state.filtersExpanded, actions.onToggleFilterPanel)
            }
        }
    }
}

/** The back-to-top arrow with its fade/scale animation (220ms). */
@Composable
internal fun BackToTopOverlay(visible: Boolean, onClick: () -> Unit, modifier: Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(Motion.STATE_CHANGE)) + scaleIn(tween(Motion.STATE_CHANGE), initialScale = 0.6f),
        exit = fadeOut(tween(Motion.STATE_CHANGE)) + scaleOut(tween(Motion.STATE_CHANGE), targetScale = 0.6f),
        modifier = modifier,
    ) {
        BackToTopButton(onClick = onClick)
    }
}
