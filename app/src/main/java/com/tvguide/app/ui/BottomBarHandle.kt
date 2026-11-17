package com.tvguide.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Sizes

/** How far the finger must travel from the edge before the bar is revealed. */
private val RevealDragDistance = 24.dp

/**
 * Makes a strip react to the reveal gesture: a tap, or a drag of about 24dp away from the screen edge (up for the bottom
 * strip, to the right when [vertical], beside the rail). It is applied to the visible strip itself, so only a touch ON
 * the strip counts (see [BottomBarVisibility.hitsStrip]); touches next to it go to the page.
 */
@Composable
private fun Modifier.revealOnTouch(vertical: Boolean, onReveal: () -> Unit): Modifier {
    val latestReveal by rememberUpdatedState(onReveal)
    val dragDistancePx = with(LocalDensity.current) { RevealDragDistance.toPx() }
    val drag = if (vertical) {
        Modifier.pointerInput(Unit) {
            var travelled = 0f
            detectHorizontalDragGestures(
                onDragStart = { travelled = 0f },
                onHorizontalDrag = { _, delta ->
                    travelled += delta
                    if (travelled >= dragDistancePx) { travelled = 0f; latestReveal() }
                },
            )
        }
    } else {
        Modifier.pointerInput(Unit) {
            var travelled = 0f
            detectVerticalDragGestures(
                onDragStart = { travelled = 0f },
                onVerticalDrag = { _, delta ->
                    travelled += delta
                    if (travelled <= -dragDistancePx) { travelled = 0f; latestReveal() }
                },
            )
        }
    }
    return this.then(drag)
        .semantics { contentDescription = "Show navigation" }
        .clickable(role = Role.Button, onClick = onReveal)
}

/**
 * The solid strip that stands in for the auto-hidden bar. It is a real part of the layout (so the page ends above it)
 * in the colour of the open bar: [BottomBarVisibility.STRIP_DP] high (or wide when [vertical], beside the rail), with
 * a 1dp outline on the inner edge and the small 36x4dp handle. With [onReveal] the strip itself is the touch target.
 */
@Composable
fun BottomBarStrip(vertical: Boolean, modifier: Modifier = Modifier, onReveal: (() -> Unit)? = null) {
    val size = BottomBarVisibility.STRIP_DP.dp
    val base = if (vertical) modifier.width(size).fillMaxHeight() else modifier.fillMaxWidth().height(size)
    // Only while the bar is hidden ([onReveal] given) does the strip take touches.
    val touch = if (onReveal != null) Modifier.revealOnTouch(vertical, onReveal) else Modifier
    Box(base.then(touch).background(AppColors.Surface)) {
        if (vertical) {
            Box(Modifier.align(Alignment.CenterEnd).width(Sizes.Hairline).fillMaxHeight().background(AppColors.Outline))
            Box(Modifier.align(Alignment.CenterStart).padding(start = Sizes.StripHandleInset).size(width = Sizes.HandlePillShort, height = Sizes.HandlePillLong).clip(CircleShape).background(AppColors.OnMuted))
        } else {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(Sizes.Hairline).background(AppColors.Outline))
            Box(Modifier.align(Alignment.TopCenter).padding(top = Sizes.StripHandleInset).size(width = Sizes.HandlePillLong, height = Sizes.HandlePillShort).clip(CircleShape).background(AppColors.OnMuted))
        }
    }
}

