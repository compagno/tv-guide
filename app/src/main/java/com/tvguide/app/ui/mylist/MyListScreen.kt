package com.tvguide.app.ui.mylist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.tracking.TrackingList

/**
 * The Liked page ([TrackingList.FAVOURITES]), the Watch later page ([TrackingList.WATCH_LATER]) or the Disliked page ([TrackingList.DISLIKED]) with its ViewModel.
 * Each page gets its own ViewModel (the key is the list name) so they never share state.
 */
@Composable
fun MyListScreen(
    list: TrackingList,
    onOpenTitle: (Title) -> Unit,
    onBrowse: () -> Unit,
    modifier: Modifier = Modifier,
    /** Back arrow of the Disliked page; null for Liked and Watch later. */
    onBack: (() -> Unit)? = null,
    viewModel: MyListViewModel = hiltViewModel<MyListViewModel, MyListViewModel.Factory>(
        key = list.name,
        creationCallback = { factory -> factory.create(list) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MyListContent(
        state = state,
        actions = MyListActions(
            onSelectKind = viewModel::selectKind,
            onOpenTitle = onOpenTitle,
            onBrowse = onBrowse,
            onBack = onBack,
            onSelectSort = viewModel::selectSort,
            onToggleGenre = viewModel::toggleGenre,
            onClearGenres = viewModel::clearGenres,
            onReset = viewModel::reset,
        ),
        modifier = modifier,
    )
}
