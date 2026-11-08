package com.tvguide.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import com.tvguide.app.domain.suggest.RefreshOutcome
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import kotlinx.coroutines.delay

/** Content description of the refresh icon (also what the tests look for). */
const val REFRESH_DESCRIPTION = "Show different suggestions"

/** Only this many first cards play the reveal (they are the visible ones, the list is back at the start). */
private const val REVEALED_CARDS = 6

private const val FULL_TURN = 360f
private const val MUTED_ALPHA = 0.75f

/**
 * State of one refreshable row: counts refreshes ([tick], drives the animations), holds the temporary
 * "Updated - N new suggestions" subtitle ([feedback]) and remembers which cards already played their reveal.
 */
@Stable
class RefreshRowState {
    var tick by mutableIntStateOf(0)
        private set
    var feedback by mutableStateOf<String?>(null)
        private set

    /** Ids of the cards that already played the reveal of the current [tick]; a card scrolled back in must not replay it. */
    private val revealed = mutableSetOf<String>()

    /** Handles the answer to a press on the icon. [showMessage] gets the snackbar text when nothing differs. */
    fun onOutcome(outcome: RefreshOutcome, showMessage: (String) -> Unit) {
        when (outcome) {
            is RefreshOutcome.Updated -> {
                tick++
                revealed.clear()
                feedback = outcome.subtitle
            }
            RefreshOutcome.NoOtherSuggestions -> showMessage(RefreshOutcome.NoOtherSuggestions.MESSAGE)
        }
    }

    /** True once per card and refresh, and only for the first visible cards: they should play the reveal now. */
    internal fun shouldReveal(cardId: String, index: Int): Boolean =
        tick > 0 && index < REVEALED_CARDS && revealed.add(cardId)

    internal fun clearFeedback() {
        feedback = null
    }
}

/** Remembers the [RefreshRowState] of a row and clears its feedback subtitle after [Motion.REFRESH_FEEDBACK_MS]. */
@Composable
fun rememberRefreshRowState(): RefreshRowState {
    val state = remember { RefreshRowState() }
    LaunchedEffect(state.feedback) {
        if (state.feedback == null) return@LaunchedEffect
        delay(Motion.REFRESH_FEEDBACK_MS)
        state.clearFeedback()
    }
    return state
}

/** The refresh state of the row a card is in (null outside a refreshable row). */
private val LocalRefreshRow = compositionLocalOf<RefreshRowState?> { null }

/** Gives the cards of one row access to the [state] of their row. */
@Composable
fun ProvideRefreshRow(state: RefreshRowState, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRefreshRow provides state, content = content)
}

/**
 * Small plain refresh icon: [Sizes.RefreshIcon] icon in a 48dp touch target, muted, accent and spinning while it works.
 * The target sticks out [Sizes.RefreshTargetOverhang] on both sides without taking layout space, so the row header
 * keeps its height and the title its width. [spinKey] changes with every refresh and starts one turn.
 */
@Composable
fun RefreshIconButton(spinKey: Int, onClick: () -> Unit, modifier: Modifier = Modifier, reducedMotion: Boolean = false) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(spinKey) {
        if (spinKey == 0 || reducedMotion) return@LaunchedEffect
        rotation.snapTo(0f)
        rotation.animateTo(FULL_TURN, tween(Motion.REFRESH_SPIN_MS))
    }
    val overhang = with(LocalDensity.current) { Sizes.RefreshTargetOverhang.roundToPx() }
    IconButton(
        onClick = onClick,
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width - 2 * overhang, placeable.height) { placeable.place(-overhang, 0) }
            }
            .size(Sizes.TouchTarget),
    ) {
        Icon(
            Icons.Filled.Refresh,
            contentDescription = REFRESH_DESCRIPTION,
            tint = if (rotation.isRunning) AppColors.Accent else AppColors.OnMuted.copy(alpha = MUTED_ALPHA),
            modifier = Modifier.size(Sizes.RefreshIcon).graphicsLayer { rotationZ = rotation.value },
        )
    }
}

/**
 * A card that fades in (and rises, unless [reducedMotion]) once after its row was refreshed. Only the first visible
 * cards play it, and only once per refresh: cards that scroll in later, or back into view, are drawn normally.
 * The animated values are read only while drawing.
 */
@Composable
fun Modifier.refreshReveal(cardId: String, index: Int, reducedMotion: Boolean): Modifier {
    val row = LocalRefreshRow.current ?: return this
    val tick = row.tick
    val play = remember(tick, cardId) { row.shouldReveal(cardId, index) }
    val progress = remember(tick, cardId) { Animatable(if (play) 0f else 1f) }
    val risePx = with(LocalDensity.current) { Sizes.RefreshCardRise.toPx() }
    LaunchedEffect(tick, cardId) {
        if (!play) return@LaunchedEffect
        val delayMillis = if (reducedMotion) 0 else index * Motion.REFRESH_CARD_STAGGER_MS
        val duration = if (reducedMotion) Motion.PRESS else Motion.REFRESH_CARD_REVEAL_MS
        progress.animateTo(1f, tween(duration, delayMillis))
    }
    if (!play) return this
    return graphicsLayer {
        alpha = progress.value
        translationY = if (reducedMotion) 0f else (1f - progress.value) * risePx
    }
}
