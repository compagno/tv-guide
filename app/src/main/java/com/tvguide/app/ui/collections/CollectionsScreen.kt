package com.tvguide.app.ui.collections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.ui.components.dismissOnAnyTouch
import com.tvguide.app.ui.exchange.openShareSheet
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The Collections page with its ViewModel. [onOpenCollection] opens one collection (also used right after creating one).
 * The share sheet opens when a quick-share file is ready; a message disappears by itself after a few seconds.
 */
@Composable
fun CollectionsScreen(
    onOpenCollection: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.shareRequest) {
        val file = state.shareRequest ?: return@LaunchedEffect
        // If the phone has no app that takes the file, there is nothing to do: the user simply sees no share sheet.
        openShareSheet(context, file)
        viewModel.onShareHandled()
    }
    MessageTimeout(state.message, viewModel::onMessageShown)

    CollectionsContent(
        state = state,
        actions = CollectionsActions(
            onOpen = onOpenCollection,
            onNew = viewModel::onOpenCreateDialog,
            onShare = viewModel::onShareCollection,
            onShareAll = viewModel::onShareAll,
            onSortSelected = viewModel::onSortSelected,
            onRename = viewModel::onOpenRenameDialog,
            onDelete = viewModel::onOpenDeleteDialog,
            onDialogNameChanged = viewModel::onDialogNameChanged,
            onConfirmDialog = {
                val dialog = state.dialog ?: return@CollectionsActions
                scope.launch {
                    when (dialog.mode) {
                        DialogMode.CREATE -> (viewModel.create(dialog.name) as? CollectionResult.Saved)?.let { onOpenCollection(it.collection.id) }
                        DialogMode.RENAME -> dialog.collectionId?.let { viewModel.rename(it, dialog.name) }
                        DialogMode.DELETE -> dialog.collectionId?.let { viewModel.onDelete(it) }
                    }
                }
            },
            onDismissDialog = viewModel::onDismissDialog,
            onUndo = viewModel::onUndo,
        ),
        modifier = modifier.dismissOnAnyTouch(state.message?.canUndo == false, viewModel::onMessageShown),
    )
}

/** Clears [message] after the usual snackbar time. */
@Composable
internal fun MessageTimeout(message: UiMessage?, onShown: () -> Unit) {
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        // A message with Undo stays a little longer so there is time to use it.
        delay(if (message.canUndo) Motion.SNACKBAR_MS else Motion.BRIEF_MESSAGE_MS)
        onShown()
    }
}
