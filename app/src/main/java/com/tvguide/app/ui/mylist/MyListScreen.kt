package com.tvguide.app.ui.mylist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.model.Title

/** My List with its ViewModel. */
@Composable
fun MyListScreen(
    onOpenTitle: (Title) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MyListContent(
        state = state,
        actions = MyListActions(
            onSelectMode = viewModel::selectMode,
            onSelectKind = viewModel::selectKind,
            onOpenTitle = onOpenTitle,
            onRemove = viewModel::remove,
            onBack = onBack,
            onUndo = viewModel::undoLastChange,
            onDismissChange = viewModel::dismissChange,
        ),
        modifier = modifier,
    )
}
