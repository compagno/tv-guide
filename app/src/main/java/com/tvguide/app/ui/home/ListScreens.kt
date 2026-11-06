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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.episodes.EpisodeLine
import com.tvguide.app.domain.episodes.EpisodeLineKind
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.FavouriteHeart
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** Top bar of the secondary screens: back arrow, title and a small subtitle. */
@Composable
private fun ScreenBar(title: String, subtitle: String, onBack: () -> Unit) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter, vertical = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp).clip(CircleShape).background(AppColors.SurfaceVariant)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
}

/** "See all" for Suggested or Top: a back-navigable adaptive poster grid. */
@Composable
fun SeeAllScreen(
    list: SeeAllList,
    state: HomeUiState,
    actions: HomeActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val word = state.kind.plural()
    val (title, titles, captions) = when (list) {
        SeeAllList.SUGGESTED -> Triple(
            "Suggested for you",
            state.suggested.map { it.title },
            state.suggested.associate { it.title.id to "Because you like ${it.becauseOf.name}" },
        )
        else -> Triple("Top $word", state.top, emptyMap())
    }
    val favouriteIds = state.favourites.map { it.title.id }.toSet()
    val filters = state.filters.forKind(state.kind)
    val filterNames = filters.services.map { it.displayName } + filters.genres

    Column(modifier.fillMaxSize()) {
        ScreenBar(title, "${titles.size} $word", onBack)
        Text(
            if (filterNames.isEmpty()) "No filters applied" else "Filtered by: " + filterNames.joinToString(", "),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.OnMuted,
            modifier = Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Md),
        )
        if (titles.isEmpty()) {
            EmptyMessage("Nothing here yet.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(layout.seeAllMinCell),
                contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(titles, key = { it.id }) { item ->
                    PosterCard(
                        item, item.id in favouriteIds, null, captions[item.id] ?: item.caption(), item.id in captions,
                        onClick = { actions.onTitleClick(item) },
                        onToggleFavourite = { actions.onToggleFavourite(item) },
                    )
                }
            }
        }
    }
}

/** My List: all favourites (filters never apply) as cards with full episode information. */
@Composable
fun MyListScreen(
    state: HomeUiState,
    actions: HomeActions,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val word = state.kind.plural()
    Column(modifier.fillMaxSize()) {
        ScreenBar("My List", "${state.favourites.size} $word · filters not applied", onBack ?: {})
        if (state.favourites.isEmpty()) {
            EmptyMessage("Tap the heart on any title to add it here.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(layout.listCardMinWidth),
                contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.favourites, key = { it.title.id }) { item ->
                    ListCard(item, actions)
                }
            }
        }
    }
}

@Composable
private fun ListCard(item: FavouriteItem, actions: HomeActions) {
    val title = item.title
    val layout = LocalLayoutSpec.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AppColors.Surface)
            .clickable { actions.onTitleClick(title) }
            .padding(Spacing.Md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            PosterImage(
                title,
                Modifier.width(if (layout.isExpanded) 110.dp else 84.dp).aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium),
                showScrim = false,
            )
            Column(Modifier.weight(1f).padding(end = 44.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title.name, style = MaterialTheme.typography.titleMedium)
                Text(metaLine(title), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
                EpisodeInfoFormatter.lines(item.episodeInfo).forEach { EpisodeLineRow(it) }
            }
        }
        FavouriteHeart(
            title, isFavourite = true,
            onToggle = { actions.onToggleFavourite(title) },
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

private fun metaLine(title: Title): String =
    listOfNotNull(title.service?.displayName, title.genres.take(2).joinToString(", ").ifEmpty { null }, title.year?.toString())
        .joinToString(" · ")

@Composable
private fun EpisodeLineRow(line: EpisodeLine) {
    val color = when (line.kind) {
        EpisodeLineKind.NEW -> AppColors.NewEpisode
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
