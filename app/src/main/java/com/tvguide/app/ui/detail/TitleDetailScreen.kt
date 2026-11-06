package com.tvguide.app.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.bundleOf
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.DEFAULT_ARGS_KEY
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.TrackingChangeSnackbar

/**
 * The detail screen with its ViewModel. [openId] makes every opening of a title a fresh screen state
 * (see `AppDestination.Detail`). Like / Dislike / Watch later messages use the app's shared [snackbarHost].
 */
@Composable
fun TitleDetailScreen(
    ref: TitleRef,
    openId: Int,
    snackbarHost: SnackbarHostState,
    onBack: () -> Unit,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = rememberDetailViewModel(ref, openId)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trailerLauncher = remember(context) { TrailerLauncher { context.startActivity(it) } }

    TrackingChangeSnackbar(state.lastChange, snackbarHost, viewModel::undoLastChange, viewModel::dismissChange)
    TitleDetailContent(
        state = state,
        actions = TitleDetailActions(
            onBack = onBack,
            onRetry = viewModel::retry,
            onLoadWithMobileData = viewModel::loadWithMobileData,
            onToggleOverview = viewModel::toggleOverview,
            onToggleLike = viewModel::toggleLike,
            onToggleDislike = viewModel::toggleDislike,
            onToggleWatchLater = viewModel::toggleWatchLater,
            onOpenTitle = onOpenTitle,
            onOpenTrailer = { url ->
                trailerLauncher.openOrReport(url) {
                    scope.launch { snackbarHost.showSnackbar("No app found to open the trailer") }
                }
            },
        ),
        modifier = modifier,
    )
}

/**
 * Creates the ViewModel with the title in its SavedStateHandle (the default-arguments extra), using the
 * Hilt-aware factory of the owner (the activity). The key makes each opening its own instance.
 */
@Composable
private fun rememberDetailViewModel(ref: TitleRef, openId: Int): TitleDetailViewModel {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "No ViewModelStoreOwner" }
    val extras = remember(ref, openId) {
        val base = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
        MutableCreationExtras(base).apply {
            this[DEFAULT_ARGS_KEY] = bundleOf(
                TitleDetailViewModel.KEY_ID to ref.id,
                TitleDetailViewModel.KEY_KIND to ref.kind.name,
            )
        }
    }
    return viewModel(owner, key = "detail:$openId:${ref.kind.name}:${ref.id}", extras = extras)
}
