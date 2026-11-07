package com.tvguide.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes

/** Corner radius of the hint bubble. */
private val BubbleCorner = 12.dp

/** Space left of the text; the close button on the right already has its own 48dp touch area. */
private val BubbleStartPadding = 12.dp

/** Space above and below the text. */
private val BubbleTextPadding = 6.dp

/** Size of the close icon inside its 48dp touch target. */
private val CloseIconSize = 18.dp

/** Side of the little square that forms the tail of the bubble. */
private val TailSize = 12.dp

/**
 * The one-time hint "Like a title to get suggestions", a small callout that points down at the hero Like button.
 * It is an overlay: the caller places it with `align` and padding inside the hero, so it takes no layout space.
 * [visible] false fades it out over [Motion.HINT_FADE_MS] (instant with [reducedMotion]) and removes it completely.
 * There is no entrance animation: when it is first composed visible it is simply there.
 * [tailCenterX] is the x of the tail inside the bubble in px; it is read only while drawing.
 */
@Composable
fun LikeHintBubble(
    visible: Boolean,
    reducedMotion: Boolean,
    onDismiss: () -> Unit,
    tailCenterX: () -> Float,
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dp.Unspecified,
) {
    // Starts in the current state, so a hint that is visible at the first frame does not animate in.
    val state = remember { MutableTransitionState(visible) }
    state.targetState = visible
    val exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(Motion.HINT_FADE_MS))
    AnimatedVisibility(visibleState = state, modifier = modifier, enter = EnterTransition.None, exit = exit) {
        val shape = RoundedCornerShape(BubbleCorner)
        Row(
            Modifier
                .widthIn(max = maxWidth)
                .drawBehind {
                    // The tail: a square turned 45 degrees under the bubble, pointing at the Like button.
                    val side = TailSize.toPx()
                    val centerX = tailCenterX().coerceIn(BubbleCorner.toPx(), size.width - BubbleCorner.toPx())
                    rotate(45f, pivot = Offset(centerX, size.height)) {
                        drawRect(AppColors.InfoNoteFill, Offset(centerX - side / 2, size.height - side / 2), Size(side, side))
                    }
                }
                .clip(shape)
                .background(AppColors.InfoNoteFill)
                .border(1.dp, AppColors.InfoNoteBorder, shape)
                .padding(start = BubbleStartPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Like a title to get suggestions",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.InfoNoteText,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = BubbleTextPadding),
            )
            // 48dp touch target around an 18dp icon.
            Box(
                Modifier
                    .size(Sizes.TouchTarget)
                    .semantics { contentDescription = "Dismiss hint" }
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = AppColors.InfoNoteText, modifier = Modifier.size(CloseIconSize))
            }
        }
    }
}
