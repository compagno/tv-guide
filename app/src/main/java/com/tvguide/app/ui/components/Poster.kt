package com.tvguide.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tvguide.app.domain.episodes.CardBadge
import com.tvguide.app.domain.episodes.EpisodeLineKind
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.FillKind
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Spacing
import kotlin.math.abs

/** Deterministic gradient for a title (same title, same colours), used when a poster is missing or fails. */
fun fallbackGradient(name: String): Brush {
    val palette = AppColors.PosterFallback
    var hash = 0
    for (ch in name) hash = (hash * 31 + ch.code) % palette.size
    return Brush.linearGradient(listOf(palette[abs(hash)], Color(0xFF10131C)))
}

/**
 * The poster picture. Shows the image when it loads; otherwise a gradient with the title on it.
 * The caller decides the size (posters are 2:3).
 */
@Composable
fun PosterImage(title: Title, modifier: Modifier = Modifier, showScrim: Boolean = true) {
    var failed by remember(title.imageUrl) { mutableStateOf(false) }
    Box(modifier.background(fallbackGradient(title.name))) {
        if (title.imageUrl == null || failed) {
            Text(
                title.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = AppColors.OnScrim,
                modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.Sm).padding(bottom = 36.dp),
            )
        } else {
            AsyncImage(
                model = title.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showScrim) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xA6000000))),
                ),
            )
        }
    }
}

/** Accessible name of the Like thumb on cards, shared with tests and screen readers. */
object TasteLabels {
    fun like(name: String, isLiked: Boolean) = if (isLiked) "Remove $name from Liked" else "Like $name"
}

/**
 * One round Like thumb button: 36dp circle with a 48dp touch target, 300ms pop when it becomes active.
 * Filled icon and [activeColor] when [active], outlined on a dark scrim otherwise.
 */
@Composable
private fun ThumbButton(
    active: Boolean,
    activeColor: Color,
    activeFill: FillKind,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pop = remember { Animatable(1f) }
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(active) {
        if (firstRun) {
            firstRun = false
            return@LaunchedEffect
        }
        if (active) {
            pop.animateTo(1.25f, tween(Motion.HEART_POP / 2))
            pop.animateTo(1f, tween(Motion.HEART_POP / 2))
        }
    }
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .scale(pop.value)
                .clip(CircleShape)
                .background(if (active) activeColor else AppColors.ScrimLight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (active) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                contentDescription = null,
                tint = if (active) AppColors.onFill(activeFill) else AppColors.OnFilled,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Thumbs-up button (Like). Pink when the title is liked. */
@Composable
fun LikeButton(
    title: Title,
    isLiked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) = ThumbButton(
    active = isLiked,
    activeColor = AppColors.Liked,
    activeFill = FillKind.LIKE,
    description = TasteLabels.like(title.name, isLiked),
    onClick = onToggle,
    modifier = modifier,
)

/** The small "Disliked" marker drawn on the poster of a disliked title (only visible when "Show disliked" is on). */
@Composable
fun DislikedMarker(modifier: Modifier = Modifier) {
    Text(
        "Disliked",
        style = MaterialTheme.typography.labelSmall,
        color = AppColors.OnFilled,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(AppColors.Disliked)
            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}

/**
 * Amber NEW badge (soft glow pulse every 2.4s) or static grey RECENT badge.
 * The pulse is skipped when the user turned animations off.
 */
@Composable
fun EpisodeBadge(badge: CardBadge, modifier: Modifier = Modifier) {
    val isNew = badge.kind == EpisodeLineKind.NEW
    // A watched new episode keeps the NEW look but dimmer, and does not pulse (nothing to draw attention to).
    val newColor = if (badge.watched) AppColors.NewEpisodeWatched else AppColors.NewEpisode
    // The pulse is a State that is only read while drawing (drawBehind), never in composition: otherwise every NEW
    // badge on screen recomposed 60 times a second, all the time, which made scrolling jittery.
    val pulse: State<Float> = if (isNew && !badge.watched && !rememberReducedMotion()) {
        rememberInfiniteTransition(label = "badgePulse").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2_400), RepeatMode.Restart),
            label = "badgePulseValue",
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val shape = MaterialTheme.shapes.small
    Text(
        badge.label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isNew) AppColors.OnNewEpisode else AppColors.OnMuted,
        modifier = modifier
            .drawBehind {
                val progress = pulse.value
                if (progress > 0f) {
                    // A halo that grows up to 6dp and fades out: the "pulse" of the design.
                    val grow = 6.dp.toPx() * progress
                    drawRoundRect(
                        color = newColor.copy(alpha = 0.53f * (1f - progress)),
                        topLeft = Offset(-grow, -grow),
                        size = Size(size.width + 2 * grow, size.height + 2 * grow),
                        cornerRadius = CornerRadius(8.dp.toPx() + grow),
                    )
                }
            }
            .clip(shape)
            .background(if (isNew) newColor else AppColors.SurfaceHighest)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/**
 * A poster with a Like thumb, optional badge and a two-line caption.
 * [caption] is the second line (service and genre, or "Because you like ...").
 */
@Composable
fun PosterCard(
    title: Title,
    isLiked: Boolean,
    isDisliked: Boolean,
    badge: CardBadge?,
    caption: String,
    captionIsReason: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium)) {
            // A disliked poster is dimmed so it stands out as "not for me".
            PosterImage(title, Modifier.fillMaxSize().alpha(if (isDisliked) DISLIKED_POSTER_ALPHA else 1f))
            if (isDisliked) DislikedMarker(Modifier.align(Alignment.TopStart).padding(Spacing.Sm))
            else if (badge != null) EpisodeBadge(badge, Modifier.align(Alignment.TopStart).padding(Spacing.Sm))
            // Cards only have Like (also on a disliked card: liking clears the dislike). Dislike is on hero and detail.
            LikeButton(title, isLiked, onToggleLike, Modifier.align(Alignment.BottomEnd))
        }
        Text(
            title.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2, // a name identifies the title, so it gets two lines before it is cut
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.Sm),
        )
        Text(
            caption,
            style = MaterialTheme.typography.labelMedium,
            color = if (captionIsReason) AppColors.AccentSecondary else AppColors.OnMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How see-through the poster of a disliked title is. */
private const val DISLIKED_POSTER_ALPHA = 0.45f
