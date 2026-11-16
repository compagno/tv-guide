package com.tvguide.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.tvguide.app.domain.episodes.EpisodeInfoFormatter
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroPlayback
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.FillKind
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs

/**
 * Auto-advancing hero banner: blurred poster as backdrop, sharp poster beside the text,
 * kicker, title, meta line, Like and Dislike buttons and page dots.
 * Slides cross-fade (600ms) and the backdrop slowly zooms out; auto-advance (every 5s) and the
 * zoom are skipped when the user turned animations off.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroBanner(
    items: List<HeroItem>,
    isLiked: (String) -> Boolean,
    onToggleLike: (HeroItem) -> Unit,
    onClick: (HeroItem) -> Unit,
    modifier: Modifier = Modifier,
    /** Disliked slides only appear when "Show disliked" is on; they say "Disliked"; tapping it again removes the dislike. */
    isDisliked: (String) -> Boolean = { false },
    onToggleDislike: (HeroItem) -> Unit = {},
    /** True when animations are off: no auto-advance. A parameter so tests can set it. */
    reducedMotion: Boolean = rememberReducedMotion(),
    /** True while the page under the hero scrolls: the hero then stands still so scrolling gets all the frame time. */
    isListScrolling: () -> Boolean = { false },
    /** Show the one-time "Like a title to get suggestions" bubble on the Like button of the visible slide. */
    likeHint: Boolean = false,
    onDismissLikeHint: () -> Unit = {},
) {
    if (items.isEmpty()) return
    val layout = LocalLayoutSpec.current
    val pagerState = rememberPagerState { items.size }

    // Every time the user starts dragging the hero, the auto-advance timer below starts over with a longer first wait.
    var swipeCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { if (it is DragInteraction.Start) swipeCount++ }
    }
    LaunchedEffect(items.size, reducedMotion, swipeCount) {
        if (!HeroPlayback.autoAdvances(items.size, reducedMotion)) return@LaunchedEffect
        // After a swipe the first slide change comes PAUSE_AFTER_SWIPE_MS later; otherwise every HERO_ADVANCE_MS.
        if (swipeCount > 0) delay(HeroPlayback.PAUSE_AFTER_SWIPE_MS - Motion.HERO_ADVANCE_MS)
        while (true) {
            delay(Motion.HERO_ADVANCE_MS)
            snapshotFlow { isListScrolling() }.first { scrolling -> !scrolling } // never animate while the user scrolls
            pagerState.animateScrollToPage(
                HeroPlayback.nextPage(pagerState.currentPage, items.size),
                animationSpec = tween(Motion.HERO_CROSS_FADE),
            )
        }
    }

    BoxWithConstraints(
        modifier
            .testTag("hero_banner")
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
                    isLiked = isLiked(items[page].title.id),
                    isDisliked = isDisliked(items[page].title.id),
                    heroWidth = heroWidth,
                    active = pagerState.currentPage == page,
                    reducedMotion = reducedMotion,
                    likeHint = likeHint && pagerState.currentPage == page,
                    onDismissLikeHint = onDismissLikeHint,
                    onToggleLike = { onToggleLike(items[page]) },
                    onToggleDislike = { onToggleDislike(items[page]) },
                    onClick = { onClick(items[page]) },
                    modifier = Modifier.crossFade(pagerState, page),
                )
            }
            // One slide needs no dots. The dots are one element for screen readers: "Slide 2 of 4".
            if (HeroPlayback.showsDots(items.size)) {
                val description = "Slide ${pagerState.currentPage + 1} of ${items.size}"
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(top = Spacing.Md, start = Spacing.Lg)
                        .clearAndSetSemantics { contentDescription = description },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items.indices.forEach { index ->
                        val selected = index == pagerState.currentPage
                        Box(
                            Modifier
                                .height(Sizes.HeroDotSize)
                                .width(if (selected) Sizes.HeroDotSelectedWidth else Sizes.HeroDotSize)
                                .clip(CircleShape)
                                .background(if (selected) AppColors.OnFilled else AppColors.DotInactive),
                        )
                    }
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
    isLiked: Boolean,
    isDisliked: Boolean,
    heroWidth: Dp,
    active: Boolean,
    reducedMotion: Boolean,
    likeHint: Boolean,
    onDismissLikeHint: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalLayoutSpec.current
    val title = item.title
    // Width of the Like button, to point the hint's tail at its middle. Read only while drawing the tail.
    val likeWidthPx = remember { mutableIntStateOf(0) }
    val wide = layout.useNavRail
    // Slow zoom: the active slide's backdrop eases from 110% down to 100% over 6 seconds.
    // The animated value is only READ inside graphicsLayer below (draw phase), so each animation frame redraws the
    // backdrop but does not recompose the whole slide (that made scrolling Home jittery).
    val zoom = animateFloatAsState(
        targetValue = if (active || reducedMotion) 1f else 1.1f,
        animationSpec = tween(if (reducedMotion) 0 else 6_000),
        label = "heroZoom",
    )
    // The slide is clickable, the hint bubble is NOT inside that clickable (its text stays a node of its own, and a tap
    // on its close button never opens the title).
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(onClick = onClick)) {
            // Backdrop: the poster, soft and zoomed (see the tiny decode below), on a gradient while it loads.
            Box(Modifier.fillMaxSize().background(fallbackGradient(title.name)))
            if (title.imageUrl != null) {
                // The backdrop is decoded at a tiny size and stretched: that IS the blur. A real blur (RenderEffect) is
                // recomputed by the GPU every frame while the hero moves, which made scrolling Home jittery.
                val backdropRequest = ImageRequest.Builder(LocalContext.current)
                    .data(title.imageUrl)
                    .size(BACKDROP_WIDTH_PX, BACKDROP_HEIGHT_PX)
                    .build()
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low, // smooth upscaling of the tiny picture = the blur
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = 1.1f * zoom.value
                            scaleX = scale
                            scaleY = scale
                            alpha = 0.9f
                        },
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to AppColors.HeroScrimTop, 0.45f to AppColors.HeroScrimMid, 1f to AppColors.HeroScrimBottom,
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
            // The text is narrower than the space left of the poster, so the two never overlap. The buttons sit at the
            // bottom, below the poster, so their row may use the full width: that keeps "Liked" and "Disliked"
            // on one line even on small phones.
            val textWidthFraction = if (wide) 0.55f else 0.6f
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(Spacing.Lg)
                    .fillMaxWidth(),
            ) {
                Text(
                    kicker(item),
                    modifier = Modifier.fillMaxWidth(textWidthFraction),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                    color = AppColors.AccentSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val titleSize = layout.heroTitleSize(heroWidth)
                Text(
                    title.name,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = titleSize, lineHeight = titleSize * 1.1f),
                    color = AppColors.OnScrim,
                    // Three lines for a long title; short landscape screens keep two so the buttons stay visible.
                    maxLines = if (layout.isShort) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(textWidthFraction).padding(vertical = if (layout.isShort) Spacing.Xs else Spacing.Sm),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(textWidthFraction).padding(bottom = if (layout.isShort) Spacing.Sm else Spacing.Md),
                ) {
                    title.genres.firstOrNull()?.let { genre ->
                        Text(
                            genre,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clip(PillShape).background(AppColors.GlassFill).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    title.year?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = AppColors.OnHeroMuted) }
                    title.rating?.let { Text("★ $it", style = MaterialTheme.typography.bodySmall, color = AppColors.OnHeroMuted) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                    HeroPill(
                        label = if (isLiked) "Liked" else "Like",
                        active = isLiked, activeColor = AppColors.Liked, activeFill = FillKind.LIKE, facesDown = false, onClick = onToggleLike,
                        modifier = Modifier.onSizeChanged { likeWidthPx.intValue = it.width },
                    )
                    HeroPill(
                        label = if (isDisliked) "Disliked" else "Dislike",
                        active = isDisliked, activeColor = AppColors.Disliked, activeFill = FillKind.OTHER, facesDown = true, onClick = onToggleDislike,
                    )
                }
            }
        }
        // The hint is an overlay above the buttons (no layout space). Its left edge is 8dp from the hero edge; the tail
        // points at the middle of the Like button, which starts one padding in.
        val density = LocalDensity.current
        // The gap is larger than the tail (about 8.5dp) so the tip never touches the Like button.
        val hintGap = Spacing.Md
        val hintStart = Spacing.Sm
        LikeHintBubble(
            visible = likeHint,
            reducedMotion = reducedMotion,
            onDismiss = onDismissLikeHint,
            tailCenterX = { with(density) { (Spacing.Lg - hintStart).toPx() } + likeWidthPx.intValue / 2f },
            maxWidth = minOf(HINT_MAX_WIDTH, heroWidth - hintStart * 2),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = hintStart, bottom = Spacing.Lg + Sizes.HeroButtonHeight + hintGap),
        )
    }
}

/** The hint bubble is at most this wide (it also stays inside narrow heroes). */
private val HINT_MAX_WIDTH = 250.dp

/** A pill button of the hero: thumb icon plus text. The core icon set has no Thumb down, so it is drawn upside down. */
@Composable
private fun HeroPill(
    label: String, active: Boolean, activeColor: Color, activeFill: FillKind, facesDown: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    // Slimmer buttons on phones in portrait, where the width is tight.
    val pillPadding = if (LocalLayoutSpec.current.useNavRail) Spacing.Lg else Spacing.Md
    // Readable on the pill in both states: the fill's own label colour when active, white on the glass pill otherwise.
    val labelColor = if (active) AppColors.onFill(activeFill) else AppColors.OnFilled
    Row(
        modifier
            .height(Sizes.HeroButtonHeight)
            .clip(PillShape)
            .background(if (active) activeColor else AppColors.GlassFillStrong)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = pillPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (active) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier.size(18.dp).graphicsLayer { scaleY = if (facesDown) -1f else 1f },
        )
        // A button label is never split over two lines.
        Text(label, style = MaterialTheme.typography.labelLarge, color = labelColor, maxLines = 1, softWrap = false)
    }
}

/** Size the blurred backdrop is decoded at: small on purpose (see the backdrop in HeroSlide). */
private const val BACKDROP_WIDTH_PX = 96
private const val BACKDROP_HEIGHT_PX = 144

/** "3 Nov" from a full release date; null when the title has no full date. */
private val RELEASE_DAY_FORMAT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun releaseDay(title: Title): String? = try {
    title.premiered?.let { LocalDate.parse(it).format(RELEASE_DAY_FORMAT) }
} catch (notADate: DateTimeParseException) {
    null
}

/**
 * "New episode S3 E4 - HBO" for a show with a new episode (liked or Watch later: they look the same),
 * "New release - 3 Nov" for a new movie, otherwise "Trending on HBO".
 */
private fun kicker(item: HeroItem): String {
    val service = item.title.service?.displayName
    val newEpisode = item.newEpisode
    return when {
        newEpisode != null -> "New episode ${EpisodeInfoFormatter.badge(newEpisode)}" + (service?.let { " · $it" } ?: "")
        item.newRelease -> "New release" + (releaseDay(item.title)?.let { " · $it" } ?: "")
        service != null -> "Trending on $service"
        else -> "Trending"
    }
}
