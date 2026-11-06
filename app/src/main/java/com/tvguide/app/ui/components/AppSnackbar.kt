package com.tvguide.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Snackbar in the app's colours: raised surface, rounded, accent "Undo". */
@Composable
fun AppSnackbar(data: SnackbarData) {
    Snackbar(
        snackbarData = data,
        shape = MaterialTheme.shapes.medium,
        containerColor = AppColors.SurfaceHighest,
        contentColor = AppColors.OnBackground,
        actionColor = AppColors.Accent,
    )
}

/**
 * Shows "Added X to Watch later" / "Removed X from Favourites" with Undo for 3 seconds whenever [change] is set.
 * Undo calls [onUndo]; running out of time (or a swipe away) calls [onDismiss]. A new change replaces the old message.
 */
@Composable
fun TrackingChangeSnackbar(
    change: TrackingChange?,
    host: SnackbarHostState,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(change) {
        val shown = change ?: return@LaunchedEffect
        val where = if (shown.list == TrackingList.FAVOURITES) "Favourites" else "Watch later"
        val message = if (shown.added) "Added ${shown.title.name} to $where" else "Removed ${shown.title.name} from $where"
        val autoDismiss = launch {
            delay(Motion.SNACKBAR_MS)
            host.currentSnackbarData?.dismiss()
        }
        val result = host.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
        autoDismiss.cancel()
        if (result == SnackbarResult.ActionPerformed) onUndo() else onDismiss()
    }
}
