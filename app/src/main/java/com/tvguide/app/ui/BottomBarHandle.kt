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

/** Length of the handle zone along the edge. */
private val ZoneLength = 160.dp

/** Thickness of the handle zone, measured from the edge. */
private val ZoneThickness = BottomBarVisibility.TOUCH_ZONE_DP.dp

/**
 * The small handle that shows where the auto-hidden bottom bar (or rail, when [vertical]) is. Dragging about 24dp away
 * from the edge, or tapping the zone, calls [onReveal]. The zone sits above the system gesture area (the shell adds the
 * navigation bar padding), so it does not fight Android's own swipe.
 */
@Composable
fun BottomBarHandle(vertical: Boolean, onReveal: () -> Unit, modifier: Modifier = Modifier) {
    // The visible handle is drawn by [BottomBarStrip]; this is only the invisible touch zone on top of it.
    val latestReveal by rememberUpdatedState(onReveal)
    val dragDistancePx = with(LocalDensity.current) { RevealDragDistance.toPx() }
    val zone = if (vertical) Modifier.width(ZoneThickness).height(ZoneLength) else Modifier.width(ZoneLength).height(ZoneThickness)
    val dragModifier = if (vertical) {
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
    Box(
        modifier.then(zone).then(dragModifier)
            .semantics { contentDescription = "Show navigation" }
            .clickable(role = Role.Button, onClick = onReveal),
    )
}

/**
 * The solid strip that stands in for the auto-hidden bar. It is a real part of the layout (so the page ends above it)
 * in the colour of the open bar: [BottomBarVisibility.STRIP_DP] high (or wide when [vertical], beside the rail), with
 * a 1dp outline on the inner edge and the small 36x4dp handle. Touches are handled by [BottomBarHandle].
 */
@Composable
fun BottomBarStrip(vertical: Boolean, modifier: Modifier = Modifier) {
    val size = BottomBarVisibility.STRIP_DP.dp
    val base = if (vertical) modifier.width(size).fillMaxHeight() else modifier.fillMaxWidth().height(size)
    Box(base.background(AppColors.Surface)) {
        if (vertical) {
            Box(Modifier.align(Alignment.CenterEnd).width(StripBorder).fillMaxHeight().background(AppColors.Outline))
            Box(Modifier.align(Alignment.CenterStart).padding(start = StripHandleInset).size(width = Sizes.HandlePillShort, height = Sizes.HandlePillLong).clip(CircleShape).background(AppColors.OnMuted))
        } else {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(StripBorder).background(AppColors.Outline))
            Box(Modifier.align(Alignment.TopCenter).padding(top = StripHandleInset).size(width = Sizes.HandlePillLong, height = Sizes.HandlePillShort).clip(CircleShape).background(AppColors.OnMuted))
        }
    }
}

/** The outline on the inner edge of the strip. */
private val StripBorder = 1.dp

/** Gap between the strip's outline and the handle (the design puts the handle 5dp inside the strip, past the outline). */
private val StripHandleInset = 6.dp
