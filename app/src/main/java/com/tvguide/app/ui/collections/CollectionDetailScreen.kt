package com.tvguide.app.ui.collections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.dismissOnAnyTouch
import com.tvguide.app.ui.exchange.openShareSheet

/**
 * One collection's page with its ViewModel. Each collection gets its own ViewModel (the key is the id), so two
 * collections never share state. [onBack] leaves the page, also after the collection was deleted here.
 */
@Composable
fun CollectionDetailScreen(
    collectionId: Long,
    onBack: () -> Unit,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionDetailViewModel = hiltViewModel<CollectionDetailViewModel, CollectionDetailViewModel.Factory>(
        key = "collection-$collectionId",
        creationCallback = { factory -> factory.create(collectionId) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.shareRequest) {
        val file = state.shareRequest ?: return@LaunchedEffect
        openShareSheet(context, file)
        viewModel.onShareHandled()
    }
    MessageTimeout(state.message, viewModel::onMessageShown)

    CollectionDetailContent(
        state = state,
        actions = CollectionDetailActions(
            onBack = onBack,
            onSelectKind = viewModel::onSelectKind,
            onOpenTitle = onOpenTitle,
            onRemove = viewModel::onRemove,
            onAddTitles = viewModel::onOpenPicker,
            onShare = viewModel::onShare,
            onRename = viewModel::onOpenRenameDialog,
            onDelete = viewModel::onOpenDeleteDialog,
            onDialogNameChanged = viewModel::onDialogNameChanged,
            onConfirmDialog = {
                val dialog = state.dialog ?: return@CollectionDetailActions
                when (dialog.mode) {
                    DialogMode.DELETE -> viewModel.delete(onDone = onBack)
                    else -> viewModel.rename(dialog.name)
                }
            },
            onDismissDialog = viewModel::onDismissDialog,
            onUndo = viewModel::onUndo,
            onPickerQuery = viewModel::onPickerQuery,
            onPickerFilter = viewModel::onPickerFilter,
            onPickerToggle = viewModel::onPickerToggle,
            onPickerConfirm = viewModel::onPickerConfirm,
            onClosePicker = viewModel::onClosePicker,
        ),
        modifier = modifier.dismissOnAnyTouch(state.message?.canUndo == false, viewModel::onMessageShown),
    )
}
