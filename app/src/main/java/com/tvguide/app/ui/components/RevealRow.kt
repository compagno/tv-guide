package com.tvguide.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.flow.filter

/** Slow start, long gentle stop: the easing of the design (0.2, 0, 0, 1). */
private val RevealEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** How far a row rises while it appears. */
private val RiseDistance = 24.dp

/**
 * A Home row that grows, fades in and rises when [visible] becomes true (after [delayMillis]) and collapses out when it
 * becomes false. A row that is visible the first time it is composed is simply there (no animation at app start).
 * With [reducedMotion] every change is instant. While hidden nothing is composed and no room is taken.
 * [onHidden] is called once the row is completely gone (after its exit animation), so the caller can drop it.
 */
@Composable
fun RevealRow(
    visible: Boolean,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    reducedMotion: Boolean = rememberReducedMotion(),
    onHidden: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val state = remember { MutableTransitionState(visible) }
    state.targetState = visible
    val latestOnHidden by rememberUpdatedState(onHidden)
    LaunchedEffect(state) {
        snapshotFlow { state.isIdle && !state.currentState }.filter { it }.collect { latestOnHidden() }
    }
    val rise = with(LocalDensity.current) { RiseDistance.roundToPx() }
    val enter = if (reducedMotion) EnterTransition.None else {
        expandVertically(tween(Motion.ROW_REVEAL_MS, delayMillis, RevealEasing)) +
            fadeIn(tween(Motion.ROW_REVEAL_MS, delayMillis, RevealEasing)) +
            slideInVertically(tween(Motion.ROW_REVEAL_MS, delayMillis, RevealEasing)) { rise }
    }
    val exit = if (reducedMotion) ExitTransition.None else {
        shrinkVertically(tween(Motion.ROW_COLLAPSE_MS, easing = RevealEasing)) + fadeOut(tween(Motion.ROW_COLLAPSE_MS))
    }
    AnimatedVisibility(visibleState = state, modifier = modifier, enter = enter, exit = exit) { content() }
}
