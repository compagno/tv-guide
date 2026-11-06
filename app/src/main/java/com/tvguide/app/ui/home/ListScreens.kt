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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.episodes.EpisodeLine
import com.tvguide.app.domain.episodes.EpisodeLineKind
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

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
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val layout = LocalLayoutSpec.current
    val row = state.becauseRow(likedId)
    val title = "Because you liked ${row?.becauseOf?.name ?: ""}".trim()
    val titles = row?.titles.orEmpty()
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
            LazyVerticalGrid(
                columns = GridCells.Adaptive(layout.seeAllMinCell),
                contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(titles, key = { it.id }) { item ->
                    PosterCard(
                        item, item.id in likedIds, item.id in state.dislikedIds, null, captions[item.id].orEmpty(), true,
                        onClick = { actions.onTitleClick(item) },
                        onToggleLike = { actions.onToggleLike(item) },
                    )
                }
            }
        }
    }
}

/** "Filtered by: ..." line under the bar of the See all screens. */
@Composable
internal fun FilterSummary(filterNames: List<String>) {
    val layout = LocalLayoutSpec.current
    Text(
        if (filterNames.isEmpty()) "No filters applied" else "Filtered by: " + filterNames.joinToString(", "),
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
