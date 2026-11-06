package com.tvguide.app.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.SearchState
import com.tvguide.app.ui.components.EmptyMessage
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** What the buttons in the search states do. Tapping a result opens its detail screen. */
data class SearchActions(
    val onRetry: () -> Unit = {},
    val onSearchWithMobileData: () -> Unit = {},
    val onDeclineMobileData: () -> Unit = {},
    val onToggleLike: (Title) -> Unit = {},
    val onToggleDislike: (Title) -> Unit = {},
    val onTitleClick: (Title) -> Unit = {},
)

/**
 * The search part of the Home screen: a heading row ("Results for ..." and a count), then the body of the
 * current [SearchState]: poster grid, loading line, or a message. Texts follow docs/designs/find-any-show.
 */
@Composable
fun SearchContent(
    ui: SearchUiState,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val state = ui.state
    if (state == SearchState.Idle) return

    val shownTitles = state.titlesToShow()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(layout.posterWidth - 8.dp),
        // Search results are plain poster cells, so the grid itself provides the side gutters.
        contentPadding = PaddingValues(start = layout.gutter, end = layout.gutter, bottom = Spacing.Xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier = modifier.fillMaxSize(),
    ) {
        fullWidth("header") { Heading(ui, offersMobileData = (state as? SearchState.Results)?.offersMobileData == true, actions) }
        if (state is SearchState.Loading) fullWidth("loading") { LoadingLine() }
        // The message comes before the posters, so "Retry" is visible without scrolling even on a short landscape phone.
        messageFor(ui, actions)
        items(shownTitles, key = { it.id }) { title ->
            PosterCard(
                title, title.id in ui.likedIds, title.id in ui.dislikedIds, null, title.caption(), false,
                onClick = { actions.onTitleClick(title) },
                onToggleLike = { actions.onToggleLike(title) },
                onToggleDislike = { actions.onToggleDislike(title) },
            )
        }
    }
}

private fun SearchState.titlesToShow(): List<Title> = when (this) {
    is SearchState.Results -> titles
    is SearchState.Loading -> shown
    is SearchState.Failed -> shown
    else -> emptyList()
}

@Composable
private fun Heading(ui: SearchUiState, offersMobileData: Boolean, actions: SearchActions) {
    val state = ui.state
    val subtitle = if (state is SearchState.Loading) "Searching…" else countText(state.titlesToShow().size, ui.kind)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Results for \"${ui.query.trim()}\"", style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        if (offersMobileData) {
            TextButton(onClick = actions.onSearchWithMobileData) {
                Text("Search online with mobile data", color = AppColors.Accent)
            }
        }
    }
}

/** "1 show found", "2 shows found", "1 movie found", "0 movies found". */
internal fun countText(count: Int, kind: TitleKind): String {
    val noun = if (kind == TitleKind.TV) "show" else "movie"
    return "$count ${if (count == 1) noun else noun + "s"} found"
}

private fun Title.caption(): String = listOfNotNull(service?.displayName, genres.firstOrNull()).joinToString(" · ")

@Composable
private fun LoadingLine() {
    LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Searching online" },
        color = AppColors.Accent,
        trackColor = AppColors.Outline,
    )
}

/** The message box under the heading for the states that have one. */
private fun LazyGridScope.messageFor(ui: SearchUiState, actions: SearchActions) {
    when (val state = ui.state) {
        is SearchState.NoResults -> fullWidth("message") {
            EmptyMessage(
                if (state.hiddenByFilters) "Nothing found with the current filters. Adjust or clear the filters."
                else "Nothing found. Titles are searched in English only; check the spelling.",
                withGutter = false,
            )
        }
        SearchState.NeedsMobileDataConsent -> fullWidth("message") {
            if (ui.mobileDeclined) EmptyMessage("Nothing found on this device. Connect to Wi-Fi to search online.", withGutter = false)
            else MobileDataQuestion(actions)
        }
        is SearchState.Failed -> fullWidth("message") {
            MessageWithButton("Search failed or timed out.", null) {
                Button(onClick = actions.onRetry, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent)) { Text("Retry") }
            }
        }
        else -> Unit
    }
}

@Composable
private fun MobileDataQuestion(actions: SearchActions) {
    MessageWithButton(
        "Search using mobile data for this one search?",
        "You are not on Wi-Fi and nothing saved on this device matches.",
    ) {
        Button(onClick = actions.onSearchWithMobileData, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent)) { Text("Search") }
        OutlinedButton(onClick = actions.onDeclineMobileData) { Text("Cancel") }
    }
}

/** Bordered message with a bold [title], optional [detail] and a row of buttons. */
@Composable
private fun MessageWithButton(title: String, detail: String?, buttons: @Composable () -> Unit) {
    // Same box as EmptyMessage (outline border, medium corners) so all search messages look alike.
    Column(
        Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, AppColors.Outline), MaterialTheme.shapes.medium)
            .padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) { buttons() }
    }
}

/** Adds one item that spans the full grid width. */
private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}
