package com.tvguide.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteChange
import com.tvguide.app.domain.tracking.TrackingChange
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Motion
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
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
 * Shows "Added X to Watch later" / "Removed X from Liked" with Undo for 3 seconds whenever [change] is set.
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
        val message = trackingMessage(shown)
        val autoDismiss = launch {
            delay(Motion.SNACKBAR_MS)
            host.currentSnackbarData?.dismiss()
        }
        val result = host.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
        autoDismiss.cancel()
        if (result == SnackbarResult.ActionPerformed) onUndo() else onDismiss()
    }
}

/** The snackbar text of a change: "Added X to Liked", "Removed X from Watch later", "Disliked X", "Removed dislike from X". */
fun trackingMessage(change: TrackingChange): String {
    val name = change.title.name
    if (change.disliked) return if (change.added) "Disliked $name" else "Removed dislike from $name"
    val where = if (change.list == TrackingList.FAVOURITES) "Liked" else "Watch later"
    return if (change.added) "Added $name to $where" else "Removed $name from $where"
}

/** Snackbar text of a like / dislike change made on Home: "Added X to Liked", "Removed X from Liked", "Disliked X", "Removed dislike from X". */
fun tasteMessage(change: TasteChange): String {
    val name = change.title.name
    return when (change.now) {
        Taste.LIKED -> "Added $name to Liked"
        Taste.DISLIKED -> "Disliked $name"
        null -> if (change.previous?.taste == Taste.DISLIKED) "Removed dislike from $name" else "Removed $name from Liked"
    }
}

/** Shows [message] (no action) in the shared snackbar for a short time, replacing the one that is showing. */
suspend fun SnackbarHostState.showBrief(message: String) {
    currentSnackbarData?.dismiss()
    coroutineScope {
        val autoDismiss = launch {
            delay(Motion.BRIEF_MESSAGE_MS)
            currentSnackbarData?.dismiss()
        }
        showSnackbar(message, duration = SnackbarDuration.Indefinite)
        autoDismiss.cancel()
    }
}

/**
 * Calls [onDismiss] on the first touch anywhere on this area while [enabled]. The touch is only observed, not consumed,
 * so the tapped control still works. Not for messages with Undo: the touch on Undo would remove it first.
 */
fun Modifier.dismissOnAnyTouch(enabled: Boolean, onDismiss: () -> Unit): Modifier =
    if (!enabled) this else pointerInput(onDismiss) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onDismiss()
        }
    }
