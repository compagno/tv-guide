package com.tvguide.app.ui.cast

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.os.bundleOf
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tvguide.app.ui.AppDestination
import com.tvguide.app.domain.model.Title

/**
 * The Cast page with its ViewModel. The person and the origin title go into the ViewModel's SavedStateHandle
 * (the default-arguments extra), like the detail screen does. One ViewModel per opening (see [AppDestination.Cast.viewModelKey]).
 */
@Composable
fun CastScreen(
    destination: AppDestination.Cast,
    onBack: () -> Unit,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
) {
    val person = destination.person
    val origin = destination.origin
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "No ViewModelStoreOwner" }
    val extras = remember(destination) {
        val base = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
        MutableCreationExtras(base).apply {
            this[DEFAULT_ARGS_KEY] = bundleOf(
                CastViewModel.KEY_NAME to person.name,
                CastViewModel.KEY_PHOTO to person.photoUrl,
                CastViewModel.KEY_ORIGIN_ID to origin.id,
                CastViewModel.KEY_ORIGIN_KIND to origin.kind.name,
            ).also { bundle -> person.tvMazeId?.let { bundle.putLong(CastViewModel.KEY_TV_MAZE_ID, it) } }
        }
    }
    val viewModel: CastViewModel = viewModel(owner, key = destination.viewModelKey, extras = extras)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CastContent(
        state = state,
        actions = CastActions(
            onBack = onBack,
            onSelectKind = viewModel::selectKind,
            onRetry = viewModel::retry,
            onLoadWithMobileData = viewModel::loadWithMobileData,
            onOpenTitle = onOpenTitle,
        ),
        modifier = modifier,
    )
}
