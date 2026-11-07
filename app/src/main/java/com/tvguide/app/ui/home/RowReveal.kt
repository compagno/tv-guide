package com.tvguide.app.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

/**
 * What a Home row needs to animate in and out of the list:
 * [inList] = the row is a list item (true while it is wanted and while it still collapses),
 * [visible] = the row's `RevealRow` should be showing, [onHidden] = tell the state the collapse is finished.
 */
class RowReveal(val inList: Boolean, val visible: Boolean, val onHidden: () -> Unit)

/**
 * Decides when a row that is [wanted] (for example "Your picks" once something is liked) enters and leaves the list.
 * A row that is wanted from the start, or that becomes wanted when [animateIn] was false in the previous composition,
 * is simply there at once (app start, section switch). Otherwise it is added hidden and revealed one frame later, so it
 * animates in. When it is no longer wanted it collapses first and is removed afterwards.
 * [animateIn] must be a value from BEFORE the change that made the row wanted (see [rememberPrevious]).
 */
@Composable
fun rememberRowReveal(wanted: Boolean, animateIn: Boolean): RowReveal {
    var listed by remember { mutableStateOf(wanted) }
    var shown by remember { mutableStateOf(wanted) }
    val memory = remember { RevealMemory(wanted) }
    if (wanted != memory.wanted) {
        // Decided once per change, in the very composition that sees it, so a row without animation never waits a frame.
        memory.wanted = wanted
        memory.appearsAtOnce = wanted && !animateIn
    }
    val appearsAtOnce = wanted && memory.appearsAtOnce
    val stillUnwanted by rememberUpdatedState(!wanted)
    LaunchedEffect(wanted) {
        when {
            !wanted -> shown = false // the RevealRow collapses, then onHidden removes the item
            listed -> shown = true
            animateIn -> {
                listed = true
                withFrameNanos { } // the row is composed hidden for one frame so that showing it animates
                shown = true
            }
            else -> {
                listed = true
                shown = true
            }
        }
    }
    return RowReveal(inList = listed || appearsAtOnce, visible = wanted && (shown || appearsAtOnce)) { if (stillUnwanted) listed = false }
}

/** What [rememberRowReveal] remembers between compositions. */
private class RevealMemory(var wanted: Boolean, var appearsAtOnce: Boolean = false)

/** The value [current] had in the previous composition (the first composition sees [current] itself). */
@Composable
fun <T> rememberPrevious(current: T): T {
    val holder = remember { PreviousHolder(current) }
    val previous = holder.value
    SideEffect { holder.value = current }
    return previous
}

/**
 * [value] while [settled], otherwise the last value returned. While the screen is between two states (a section switch)
 * a row keeps what it was doing instead of collapsing and coming back.
 */
@Composable
fun rememberSettled(value: Boolean, settled: Boolean): Boolean {
    val holder = remember { PreviousHolder(value) }
    if (settled) holder.value = value
    return holder.value
}

private class PreviousHolder<T>(var value: T)

/**
 * [current] while it is not empty, otherwise the last non-empty value seen. A row that collapses after its content is
 * gone (the last like was removed) keeps drawing what it showed until it has disappeared.
 */
@Composable
fun <T> rememberLastNonEmpty(current: List<T>): List<T> {
    val holder = remember { PreviousHolder(current) }
    if (current.isNotEmpty()) holder.value = current
    return holder.value
}
