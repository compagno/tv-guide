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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import com.tvguide.app.ui.components.HomeSkeleton
import com.tvguide.app.ui.components.OfflineIndicator
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.ScanStatusPill
import com.tvguide.app.ui.components.SearchField
import com.tvguide.app.ui.components.SegmentedToggle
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
    val onToggleFavourite: (Title) -> Unit,
    val onTitleClick: (Title) -> Unit,
    val onSeeAll: (SeeAllList) -> Unit,
)

/** Which list a "See all" screen shows. */
enum class SeeAllList { FAVOURITES, SUGGESTED, TOP }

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

private class ScrollDistanceConnection(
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
    actions: HomeActions,
    gridState: LazyGridState,
    scrollDistance: ScrollDistanceState,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val connection = remember(density, gridState, scrollDistance) { ScrollDistanceConnection(scrollDistance, density, gridState) }
    // At the very top the distance is exactly 0, which fixes any drift from fling rounding.
    LaunchedEffect(gridState.canScrollBackward) { if (!gridState.canScrollBackward) scrollDistance.distanceDp = 0f }
    val showBackToTop by remember { derivedStateOf { BackToTopPolicy.shouldShow(scrollDistance.distanceDp) } }

    val favouriteIds = remember(state.favourites) { state.favourites.map { it.title.id }.toSet() }
    val badges = remember(state.favourites) {
        state.favourites.mapNotNull { item ->
            EpisodeInfoFormatter.cardBadge(item.episodeInfo)?.let { item.title.id to it }
        }.toMap()
    }
    val activeFilterCount = state.filters.forKind(state.kind).activeCount

    Column(modifier.fillMaxSize()) {
        TopBar(state, actions, activeFilterCount)
        FilterPanel(
            visible = state.filtersExpanded,
            kind = state.kind,
            filters = state.filters,
            onToggleService = actions.onToggleService,
            onToggleGenre = actions.onToggleGenre,
            onClear = actions.onClearFilters,
        )
        if (state.isOffline) OfflineIndicator()
        if (state.isScanning) ScanStatusPill(scanLabel(state))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(layout.posterWidth - 8.dp),
                // Search results are plain poster cells, so the grid itself provides the side gutters.
                contentPadding = PaddingValues(
                    start = if (state.searchResults != null) layout.gutter else 0.dp,
                    end = if (state.searchResults != null) layout.gutter else 0.dp,
                    bottom = Spacing.Xl,
                ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                modifier = Modifier.fillMaxSize().nestedScroll(connection),
            ) {
                val results = state.searchResults
                when {
                    results != null -> searchResultItems(state, results, favouriteIds, actions, layout.gutter)
                    state.isScanning && state.top.isEmpty() && state.favourites.isEmpty() ->
                        fullWidth("skeleton") { HomeSkeleton() }
                    else -> homeRows(state, favouriteIds, badges, actions)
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

/** Adds one item that spans the full grid width. */
private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullWidth(
    key: String,
    content: @Composable () -> Unit,
) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.homeRows(
    state: HomeUiState,
    favouriteIds: Set<String>,
    badges: Map<String, CardBadge>,
    actions: HomeActions,
) {
    val word = state.kind.plural()
    fullWidth("hero") {
        HeroBanner(
            items = state.hero,
            isFavourite = { it in favouriteIds },
            onToggleFavourite = { actions.onToggleFavourite(it.title) },
            onClick = { actions.onTitleClick(it.title) },
        )
    }
    fullWidth("favourites") {
        TitleCarousel(
            title = "Favourites",
            subtitle = "Your saved $word",
            onSeeAll = { actions.onSeeAll(SeeAllList.FAVOURITES) },
            isEmpty = state.favouritesPreview.isEmpty(),
            emptyText = "Tap the heart on any title to add it here.",
        ) {
            items(state.favouritesPreview, key = { it.title.id }) { item ->
                CarouselCard(item.title, favouriteIds, badges, item.title.caption(), false, actions)
            }
        }
    }
    fullWidth("suggested") {
        TitleCarousel(
            title = "Suggested for you",
            subtitle = "Based on your favourites",
            onSeeAll = { actions.onSeeAll(SeeAllList.SUGGESTED) },
            isEmpty = state.suggestedPreview.isEmpty(),
            emptyText = if (state.favourites.isEmpty()) "Add favourites to get suggestions." else "No $word match your filters.",
        ) {
            items(state.suggestedPreview, key = { it.title.id }) { suggestion ->
                CarouselCard(suggestion.title, favouriteIds, badges, "Because you like ${suggestion.becauseOf.name}", true, actions)
            }
        }
    }
    fullWidth("top") {
        TitleCarousel(
            title = "Top $word",
            subtitle = "Most popular right now",
            onSeeAll = { actions.onSeeAll(SeeAllList.TOP) },
            isEmpty = state.topPreview.isEmpty(),
            emptyText = "No $word match your filters.",
        ) {
            items(state.topPreview, key = { it.id }) { title ->
                CarouselCard(title, favouriteIds, badges, title.caption(), false, actions)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.searchResultItems(
    state: HomeUiState,
    results: List<Title>,
    favouriteIds: Set<String>,
    actions: HomeActions,
    gutter: Dp,
) {
    fullWidth("results-header") {
        Column {
            Text("Results for \"${state.searchQuery.trim()}\"", style = MaterialTheme.typography.titleMedium)
            Text("${results.size} ${state.kind.plural()} found", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
    if (results.isEmpty()) {
        fullWidth("results-empty") { EmptyMessage("Nothing found. Try another title or clear the filters.", withGutter = false) }
    } else {
        items(results, key = { it.id }) { title ->
            PosterCard(
                title, title.id in favouriteIds, null, title.caption(), false,
                onClick = { actions.onTitleClick(title) },
                onToggleFavourite = { actions.onToggleFavourite(title) },
            )
        }
    }
}

@Composable
private fun CarouselCard(
    title: Title,
    favouriteIds: Set<String>,
    badges: Map<String, CardBadge>,
    caption: String,
    captionIsReason: Boolean,
    actions: HomeActions,
) {
    PosterCard(
        title = title,
        isFavourite = title.id in favouriteIds,
        badge = badges[title.id],
        caption = caption,
        captionIsReason = captionIsReason,
        onClick = { actions.onTitleClick(title) },
        onToggleFavourite = { actions.onToggleFavourite(title) },
        modifier = Modifier.width(LocalLayoutSpec.current.posterWidth),
    )
}

/** Row title, subtitle, "See all" and a horizontally scrolling list of posters. */
@Composable
private fun TitleCarousel(
    title: String,
    subtitle: String,
    onSeeAll: () -> Unit,
    isEmpty: Boolean,
    emptyText: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val layout = LocalLayoutSpec.current
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(top = Spacing.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            }
            TextButton(onClick = onSeeAll) {
                Text("See all", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
            }
        }
        if (isEmpty) {
            EmptyMessage(emptyText)
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = layout.gutter),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                content = content,
            )
        }
    }
}

@Composable
private fun TopBar(state: HomeUiState, actions: HomeActions, activeFilterCount: Int) {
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
            SearchField(state.searchQuery, actions.onSearchChange, Modifier.weight(1f))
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
                SearchField(state.searchQuery, actions.onSearchChange, Modifier.weight(1f))
                FilterButton(activeFilterCount, state.filtersExpanded, actions.onToggleFilterPanel)
            }
        }
    }
}

/** The back-to-top arrow with its fade/scale animation (220ms). */
@Composable
private fun BackToTopOverlay(visible: Boolean, onClick: () -> Unit, modifier: Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(Motion.STATE_CHANGE)) + scaleIn(tween(Motion.STATE_CHANGE), initialScale = 0.6f),
        exit = fadeOut(tween(Motion.STATE_CHANGE)) + scaleOut(tween(Motion.STATE_CHANGE), targetScale = 0.6f),
        modifier = modifier,
    ) {
        BackToTopButton(onClick = onClick)
    }
}
