package com.tvguide.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** Shimmering grey block: the loading placeholder shape. Shimmer loops every 1.3s (not when reduced motion). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.medium) {
    val reduced = rememberReducedMotion()
    val shift = if (reduced) 0f else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val value by transition.animateFloat(
            initialValue = -1f, targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmerShift",
        )
        value
    }
    Box(
        modifier.clip(shape).background(
            Brush.horizontalGradient(
                0f + shift * 0.3f to AppColors.Surface,
                0.5f + shift * 0.3f to AppColors.SurfaceHighest,
                1f + shift * 0.3f to AppColors.Surface,
            ),
        ),
    )
}

/** What the Home screen shows while the first scan has nothing to display yet: hero + two rows. */
@Composable
fun HomeSkeleton() {
    val layout = LocalLayoutSpec.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
        BoxWithConstraints(Modifier.padding(horizontal = layout.gutter)) {
            SkeletonBlock(Modifier.fillMaxWidth().height(layout.heroHeight(maxWidth)), MaterialTheme.shapes.large)
        }
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                SkeletonBlock(Modifier.padding(horizontal = layout.gutter).width(140.dp).height(16.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState(), enabled = false).padding(horizontal = layout.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                ) {
                    repeat(8) { SkeletonBlock(Modifier.width(layout.posterWidth).aspectRatio(2f / 3f)) }
                }
            }
        }
    }
}
