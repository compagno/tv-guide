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
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Spacing

/** Where the shimmer band is. Pure maths, so it can be unit-tested. */
internal object ShimmerMath {
    /** The band is this fraction of the block's width. */
    const val BAND_FRACTION = 0.5f

    /** Width of the light band for a block that is [width] wide. */
    fun bandWidth(width: Float): Float = width * BAND_FRACTION

    /**
     * Left edge of the band for [progress] 0..1. At 0 the band is completely left of the block, at 1 completely
     * right of it, so when the loop restarts the band is invisible and the loop has no visible jump.
     */
    fun bandStart(progress: Float, width: Float): Float {
        val band = bandWidth(width)
        return -band + progress * (width + 2 * band)
    }
}

/** Shimmering grey block: the loading placeholder shape. A light band sweeps left to right every 1.3s (not when reduced motion). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.medium) {
    val reduced = rememberReducedMotion()
    // The progress is a State that is only read while drawing, so the animation never recomposes the block.
    val progress: State<Float> = if (reduced) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "shimmer").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmerProgress",
        )
    }
    Box(
        modifier
            .clip(shape)
            .background(AppColors.Surface)
            .drawWithContent {
                drawContent()
                if (reduced) return@drawWithContent
                val start = ShimmerMath.bandStart(progress.value, size.width)
                val end = start + ShimmerMath.bandWidth(size.width)
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, AppColors.SurfaceHighest, Color.Transparent),
                        startX = start, endX = end,
                    ),
                )
            },
    )
}

/** Grey placeholder in the shape of the hero banner. */
@Composable
fun HeroSkeleton() {
    val layout = LocalLayoutSpec.current
    BoxWithConstraints(Modifier.padding(horizontal = layout.gutter)) {
        SkeletonBlock(Modifier.fillMaxWidth().height(layout.heroHeight(maxWidth)), MaterialTheme.shapes.large)
    }
}

/** Grey placeholder in the shape of a carousel: a row title and a row of posters. */
@Composable
fun CarouselSkeleton() {
    val layout = LocalLayoutSpec.current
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

/** Hero + two rows: the whole Home screen while nothing can be shown yet. */
@Composable
fun HomeSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
        HeroSkeleton()
        repeat(2) { CarouselSkeleton() }
    }
}
