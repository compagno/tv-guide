package com.tvguide.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.SkeletonBlock
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.flow.first

/** What the See all (Top) grid can ask for. */
data class SeeAllTopActions(
    val onNearBottom: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onTitleClick: (Title) -> Unit = {},
    val onToggleLike: (Title) -> Unit = {},
)

/** How many skeleton cards the loading row shows. */
private const val SKELETON_CARD_COUNT = 4

/** More is requested when the last visible item is within this many items of the end (about one row or two). */
private const val ITEMS_BEFORE_END_TO_LOAD = 6

/** "See all" for Top: header plus the lazily loading grid. */
@Composable
fun SeeAllTopScreen(
    home: HomeUiState,
    actions: HomeActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SeeAllTopViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val likedIds = home.liked.map { it.title.id }.toSet()
    val filters = home.filters.forKind(home.kind)
    val filterNames = filters.services.map { it.displayName } + filters.genres

    Column(modifier.fillMaxSize()) {
        ScreenBar("Top ${home.kind.plural()}", "${state.titles.size} ${home.kind.plural()}", onBack)
        FilterSummary(filterNames)
        SeeAllTopContent(
            state, likedIds,
            SeeAllTopActions(viewModel::onNearBottom, viewModel::retry, actions.onTitleClick, actions.onToggleLike),
        )
    }
}

/** Poster grid that asks for more titles near its end, with one footer: skeleton row, error with Retry, or Wi-Fi note. */
@Composable
fun SeeAllTopContent(
    state: SeeAllTopUiState,
    likedIds: Set<String>,
    actions: SeeAllTopActions,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    if (state.titles.isEmpty() && !state.isLoading && !state.hasMore) {
        EmptyMessage("Nothing here yet.")
        return
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(state.titles.size, state.isLoading, state.hasMore, state.failed, state.offWifi, state.savedTitlesLoaded) {
        // While the saved titles are still being read the list is empty only because it has not arrived yet:
        // that is not "the end of the list", so asking now would load pages the user never scrolled to.
        if (!state.savedTitlesLoaded) return@LaunchedEffect
        if (!state.hasMore || state.isLoading || state.failed || state.offWifi) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= state.titles.size - 1 - ITEMS_BEFORE_END_TO_LOAD
        }.first { isNearEnd -> isNearEnd }
        actions.onNearBottom()
    }

    WithBackToTop(gridState, modifier) { gridModifier ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(layout.seeAllMinCell),
            state = gridState,
            contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier = gridModifier.fillMaxSize(),
        ) {
            items(state.titles, key = { it.id }, contentType = { POSTER_CONTENT_TYPE }) { item ->
                PosterCard(
                    item, item.id in likedIds, item.id in state.dislikedIds, null, item.caption(), false,
                    onClick = { actions.onTitleClick(item) },
                    onToggleLike = { actions.onToggleLike(item) },
                )
            }
            // The key changes with the list size on purpose. A lazy grid keeps whatever item was first on screen in place
            // when items are added before it. With a fixed key, a list that was empty (only the footer on screen) and then
            // got its titles would keep the footer in view and jump to the bottom, which triggered loading everything.
            item(span = { GridItemSpan(maxLineSpan) }, key = "footer-${state.titles.size}") { Footer(state, actions.onRetry) }
        }
    }
}

@Composable
private fun Footer(state: SeeAllTopUiState, onRetry: () -> Unit) {
    when {
        state.isLoading -> SkeletonRow()
        state.failed -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text("Couldn't load more titles", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
            TextButton(onClick = onRetry) { Text("Retry", color = AppColors.Accent) }
        }
        state.offWifi -> Text(
            "Connect to Wi-Fi to load more",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.OnMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Md),
        )
    }
}

/** Placeholder cards in the shape of posters: tells the user more titles are on their way. */
@Composable
private fun SkeletonRow() {
    Row(
        Modifier.fillMaxWidth().testTag("loading_more_skeletons"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        repeat(SKELETON_CARD_COUNT) {
            SkeletonBlock(Modifier.weight(1f).aspectRatio(2f / 3f).testTag("skeleton_card"))
        }
    }
}
