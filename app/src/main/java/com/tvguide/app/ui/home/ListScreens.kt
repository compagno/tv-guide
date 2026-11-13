package com.tvguide.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.episodes.EpisodeLine
import com.tvguide.app.domain.episodes.EpisodeLineKind
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.suggest.ForYou
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Top bar of the secondary screens: back arrow, title and a small subtitle. */
@Composable
internal fun ScreenBar(title: String, subtitle: String, onBack: () -> Unit) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter, vertical = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp).clip(CircleShape).background(AppColors.SurfaceVariant)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
}

/** "See all" for one "Because you liked" row: a back-navigable adaptive poster grid. (Top has its own screen.) */
@Composable
fun SeeAllScreen(
    state: HomeUiState,
    likedId: String,
    actions: HomeActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = state.becauseRow(likedId)
    val title = "Because you liked ${row?.becauseOf?.name ?: ""}".trim()
    val titles = SeeAllLimit.cap(row?.titles.orEmpty())
    val captions = row?.let { r -> titles.associate { it.id to sharedGenres(it, r.becauseOf) } }.orEmpty()
    val likedIds = state.liked.map { it.title.id }.toSet()
    val filters = state.filters.forKind(state.kind)
    val filterNames = filters.services.map { it.displayName } + filters.genres

    Column(modifier.fillMaxSize()) {
        ScreenBar(title, row?.subtitle(state.kind) ?: "0 similar ${state.kind.plural()}", onBack)
        FilterSummary(filterNames)
        if (titles.isEmpty()) {
            EmptyMessage("Nothing here yet.")
        } else {
            SeeAllPosterGrid(titles, likedIds, state.dislikedIds, { captions[it.id].orEmpty() }, actions)
        }
    }
}

/** "See all" of the For you row: same look as Top (bar with count, filter line, poster grid). */
@Composable
fun SeeAllForYouScreen(
    state: HomeUiState,
    actions: HomeActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titles = SeeAllLimit.cap(state.forYou)
    val likedIds = state.liked.map { it.title.id }.toSet()
    val likedGenres = state.liked.flatMap { it.title.genres }.map { it.lowercase() }.toSet()
    val filters = state.filters.forKind(state.kind)
    val filterNames = filters.services.map { it.displayName } + filters.genres

    Column(modifier.fillMaxSize()) {
        ScreenBar(ForYou.TITLE, "${titles.size} ${state.kind.plural()}", onBack)
        FilterSummary(filterNames)
        if (titles.isEmpty()) {
            EmptyMessage("Nothing here yet.")
        } else {
            SeeAllPosterGrid(titles, likedIds, state.dislikedIds, { genresIn(it, likedGenres) }, actions)
        }
    }
}

/** Adaptive poster grid of a See all screen with the back-to-top arrow. [titles] must already be capped. */
@Composable
private fun SeeAllPosterGrid(
    titles: List<Title>,
    likedIds: Set<String>,
    dislikedIds: Set<String>,
    caption: (Title) -> String,
    actions: HomeActions,
) {
    val layout = LocalLayoutSpec.current
    val gridState = rememberLazyGridState()
    WithBackToTop(gridState) { gridModifier ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(layout.seeAllMinCell),
            state = gridState,
            contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier = gridModifier.fillMaxSize(),
        ) {
            items(titles, key = { it.id }, contentType = { POSTER_CONTENT_TYPE }) { item ->
                PosterCard(
                    item, item.id in likedIds, item.id in dislikedIds, null, caption(item), true,
                    onClick = { actions.onTitleClick(item) },
                    onToggleLike = { actions.onToggleLike(item) },
                )
            }
        }
    }
}

/**
 * Wraps a See all grid: tracks how far it was scrolled and shows the same back-to-top arrow as Home (top right,
 * after more than `BackToTopPolicy.THRESHOLD_DP`). The grid must use the modifier it is given.
 */
@Composable
internal fun WithBackToTop(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    grid: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val scrollDistance = rememberScrollDistanceState()
    val connection = remember(density, gridState, scrollDistance) { ScrollDistanceConnection(scrollDistance, density, gridState) }
    // At the very top the distance is exactly 0, which fixes any drift from fling rounding.
    LaunchedEffect(gridState.canScrollBackward) { if (!gridState.canScrollBackward) scrollDistance.distanceDp = 0f }
    val showBackToTop by remember { derivedStateOf { BackToTopPolicy.shouldShow(scrollDistance.distanceDp) } }
    Box(modifier.fillMaxSize()) {
        grid(Modifier.nestedScroll(connection))
        BackToTopOverlay(
            visible = showBackToTop,
            onClick = { scope.launch { gridState.scrollToItem(0) } },
            modifier = Modifier.align(Alignment.TopEnd).padding(top = Spacing.Sm, end = Spacing.Md),
        )
    }
}

/** "Filtered by: ..." line under the bar of the See all screens; nothing is shown when no filter is applied. */
@Composable
internal fun FilterSummary(filterNames: List<String>) {
    if (filterNames.isEmpty()) return
    val layout = LocalLayoutSpec.current
    Text(
        "Filtered by: " + filterNames.joinToString(", "),
        style = MaterialTheme.typography.bodySmall,
        color = AppColors.OnMuted,
        modifier = Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Md),
    )
}

internal fun metaLine(title: Title): String =
    listOfNotNull(title.service?.displayName, title.genres.take(2).joinToString(", ").ifEmpty { null }, title.year?.toString())
        .joinToString(" · ")

@Composable
internal fun EpisodeLineRow(line: EpisodeLine) {
    val color = when (line.kind) {
        EpisodeLineKind.NEW -> if (line.watched) AppColors.NewEpisodeWatched else AppColors.NewEpisode
        EpisodeLineKind.UPCOMING -> AppColors.AccentSecondary
        EpisodeLineKind.RECENT, EpisodeLineKind.NONE -> AppColors.OnMuted
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.Top) {
        if (line.kind != EpisodeLineKind.NONE) {
            Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(color))
        }
        Text(
            line.text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = if (line.kind == EpisodeLineKind.NEW) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
        )
    }
}
