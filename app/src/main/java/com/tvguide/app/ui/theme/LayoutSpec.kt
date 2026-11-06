package com.tvguide.app.ui.theme

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Size rules that depend on the window (design-system.md "Layout"). Built from the window size class,
 * never from a device name, so phones, tablets and both orientations all work.
 */
data class LayoutSpec(
    val widthClass: WindowWidthSizeClass,
    val isShort: Boolean,
    val posterWidth: Dp,
    val gutter: Dp,
    val seeAllMinCell: Dp,
    val listCardMinWidth: Dp = 320.dp,
) {
    /** Compact windows use a bottom bar; wider ones a navigation rail. */
    val useNavRail: Boolean get() = widthClass != WindowWidthSizeClass.Compact
    val isExpanded: Boolean get() = widthClass == WindowWidthSizeClass.Expanded

    /** Width of the poster on the detail screen hero: smaller in landscape panes, larger on tablets. */
    fun detailPosterWidth(landscape: Boolean): Dp = when {
        landscape -> if (isShort) 96.dp else 150.dp
        useNavRail -> 230.dp
        else -> 120.dp
    }

    /** Height of the hero banner for a hero that is [width] wide. */
    fun heroHeight(width: Dp): Dp = when {
        isShort -> 220.dp
        widthClass == WindowWidthSizeClass.Compact -> (width * 0.84f).coerceIn(340.dp, 420.dp)
        isExpanded -> (width * 0.36f).coerceIn(320.dp, 440.dp)
        else -> (width * 0.5f).coerceIn(300.dp, 400.dp)
    }

    /** Hero title size: 24sp up to 38sp growing with the width (7%), 42sp on expanded windows, 24sp when short. */
    fun heroTitleSize(heroWidth: Dp): TextUnit = when {
        isShort -> 24.sp
        isExpanded -> 42.sp
        else -> (heroWidth.value * 0.07f).coerceIn(24f, 38f).sp
    }

    /** Width of the sharp hero poster on phones: 34% of the hero, at most 132dp. */
    fun heroPosterWidth(heroWidth: Dp): Dp = minOf(heroWidth * 0.34f, 132.dp)

    companion object {
        /** A "short" window is a phone in landscape: less than 500dp tall. */
        private val SHORT_HEIGHT = 500.dp

        fun from(widthClass: WindowWidthSizeClass, heightDp: Dp): LayoutSpec {
            val short = heightDp < SHORT_HEIGHT
            return when (widthClass) {
                WindowWidthSizeClass.Compact -> LayoutSpec(
                    widthClass, short, posterWidth = if (short) 136.dp else 128.dp, gutter = 16.dp, seeAllMinCell = 96.dp,
                )
                WindowWidthSizeClass.Medium -> LayoutSpec(
                    widthClass, short, posterWidth = if (short) 136.dp else 148.dp, gutter = 16.dp, seeAllMinCell = 140.dp,
                )
                else -> LayoutSpec(
                    widthClass, short, posterWidth = if (short) 136.dp else 168.dp, gutter = 24.dp, seeAllMinCell = 160.dp,
                )
            }
        }
    }
}

/** Gives every composable access to the current [LayoutSpec]. */
val LocalLayoutSpec = staticCompositionLocalOf { LayoutSpec.from(WindowWidthSizeClass.Compact, 800.dp) }
