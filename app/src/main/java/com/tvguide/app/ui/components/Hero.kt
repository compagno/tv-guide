package com.tvguide.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing
import kotlin.math.abs

/**
 * Auto-advancing hero banner: blurred poster as backdrop, sharp poster beside the text,
 * kicker, title, meta line, a Favourite button and page dots.
 * Slides cross-fade (600ms) and the backdrop slowly zooms out; auto-advance (every 5s) and the
 * zoom are skipped when the user turned animations off.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroBanner(
    items: List<HeroItem>,
    isFavourite: (String) -> Boolean,
    onToggleFavourite: (HeroItem) -> Unit,
    onClick: (HeroItem) -> Unit,
    modifier: Modifier = Modifier,
    /** True when animations are off: no auto-advance. A parameter so tests can set it. */
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    if (items.isEmpty()) return
    val layout = LocalLayoutSpec.current
    val pagerState = rememberPagerState { items.size }

    LaunchedEffect(items.size, reducedMotion) {
        if (items.size < 2 || reducedMotion) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(Motion.HERO_ADVANCE_MS)
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size, animationSpec = tween(Motion.HERO_CROSS_FADE))
        }
    }

    BoxWithConstraints(
        modifier
            .padding(horizontal = layout.gutter)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AppColors.Surface),
    ) {
        val heroWidth = maxWidth
        Box(Modifier.fillMaxWidth().height(layout.heroHeight(heroWidth))) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                HeroSlide(
                    item = items[page],
                    isFavourite = isFavourite(items[page].title.id),
                    heroWidth = heroWidth,
                    active = pagerState.currentPage == page,
                    reducedMotion = reducedMotion,
                    onToggleFavourite = { onToggleFavourite(items[page]) },
                    onClick = { onClick(items[page]) },
                    modifier = Modifier.crossFade(pagerState, page),
                )
            }
            Row(
                Modifier.align(Alignment.TopStart).padding(top = Spacing.Md, start = Spacing.Lg),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items.indices.forEach { index ->
                    val selected = index == pagerState.currentPage
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (selected) 18.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color(0x66FFFFFF)),
                    )
                }
            }
        }
    }
}

/**
 * Turns the pager's sliding into a cross-fade: every page stays in place and fades by its distance
 * from the visible position.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.crossFade(pagerState: PagerState, page: Int): Modifier = graphicsLayer {
    val distance = pagerState.currentPage + pagerState.currentPageOffsetFraction - page
    translationX = distance * size.width // cancels the pager's own sideways movement
    alpha = 1f - abs(distance).coerceIn(0f, 1f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSlide(
    item: HeroItem,
    isFavourite: Boolean,
    heroWidth: Dp,
    active: Boolean,
    reducedMotion: Boolean,
    onToggleFavourite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val title = item.title
    val wide = layout.useNavRail
    // Slow zoom: the active slide's backdrop eases from 110% down to 100% over 6 seconds.
    val zoom by animateFloatAsState(
        targetValue = if (active || reducedMotion) 1f else 1.1f,
        animationSpec = tween(if (reducedMotion) 0 else 6_000),
        label = "heroZoom",
    )
    Box(modifier.fillMaxSize().clickable(onClick = onClick)) {
        // Backdrop: the poster, blurred (blur needs Android 12+; older versions just show it darker).
        Box(Modifier.fillMaxSize().background(fallbackGradient(title.name)))
        if (title.imageUrl != null) {
            AsyncImage(
                model = title.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().scale(1.1f * zoom).blur(22.dp).alpha(0.9f),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x330B0D12), 0.45f to Color(0x660B0D12), 1f to Color(0xF20B0D12),
                ),
            ),
        )
        // Sharp poster: top right on phones (34% of the width, at most 132dp), centred right on wide windows.
        PosterImage(
            title,
            Modifier
                .align(if (wide) Alignment.CenterEnd else Alignment.TopEnd)
                .padding(if (wide) Spacing.Xl else Spacing.Lg)
                .then(if (wide) Modifier.fillMaxHeight(0.78f) else Modifier.width(layout.heroPosterWidth(heroWidth)))
                .aspectRatio(2f / 3f)
                .clip(MaterialTheme.shapes.medium),
            showScrim = false,
        )
        // The text column is narrower than the space left of the poster, so the two never overlap.
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(Spacing.Lg)
                .fillMaxWidth(if (wide) 0.55f else 0.6f),
        ) {
            Text(
                kicker(item),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                color = AppColors.AccentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val titleSize = layout.heroTitleSize(heroWidth)
            Text(
                title.name,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = titleSize, lineHeight = titleSize * 1.1f),
                color = AppColors.OnBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = if (layout.isShort) Spacing.Xs else Spacing.Sm),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = if (layout.isShort) Spacing.Sm else Spacing.Md),
            ) {
                title.genres.firstOrNull()?.let { genre ->
                    Text(
                        genre,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(PillShape).background(Color(0x26FFFFFF)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                title.year?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = Color(0xFFC9D0DE)) }
                title.rating?.let { Text("★ $it", style = MaterialTheme.typography.bodySmall, color = Color(0xFFC9D0DE)) }
            }
            Row(
                Modifier
                    .height(40.dp)
                    .clip(PillShape)
                    .background(if (isFavourite) AppColors.Favourite else Color(0x2EFFFFFF))
                    .clickable(role = Role.Button, onClick = onToggleFavourite)
                    .padding(horizontal = Spacing.Lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    if (isFavourite) "In Favourites" else "Favourite",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** "New episode S3 E4 - HBO" for favourites with a new episode, otherwise "Trending on HBO". */
private fun kicker(item: HeroItem): String {
    val service = item.title.service?.displayName
    val newEpisode = item.newEpisode
    return when {
        newEpisode != null -> "New episode ${EpisodeInfoFormatter.badge(newEpisode)}" + (service?.let { " · $it" } ?: "")
        service != null -> "Trending on $service"
        else -> "Trending"
    }
}
