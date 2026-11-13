package com.tvguide.app.ui.cast

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tvguide.app.domain.cast.CreditsLists
import com.tvguide.app.domain.cast.CreditsState
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.components.SegmentedToggle
import com.tvguide.app.ui.components.SkeletonBlock
import com.tvguide.app.ui.components.fallbackGradient
import com.tvguide.app.ui.components.rememberReducedMotion
import com.tvguide.app.ui.detail.initialsOf
import com.tvguide.app.ui.home.WithBackToTop
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing

/** Windows at least this wide (and wider than tall) show two panes: person and toggle on the left, grid on the right. */
private val TWO_PANE_MIN_WIDTH = 600.dp

/** The left pane takes this share of the width, but never more than [LEFT_PANE_MAX_WIDTH]. */
private const val LEFT_PANE_FRACTION = 0.36f
private val LEFT_PANE_MAX_WIDTH = 340.dp

/** Thickness of the divider lines and borders. */
private val HAIRLINE = 1.dp

/** Only the first cards of a section fade in (one after the other); the rest appear at once, also when scrolled back to. */
private const val ANIMATED_CARDS = 9
private const val STAGGER_STEP_MS = 30

/** How far a card rises while it fades in. */
private val CARD_RISE = 8.dp

/** Loading placeholders in the grid: poster-shaped blocks with a short line under them. */
private const val SKELETON_CARDS = 9
private val SKELETON_LINE_HEIGHT = 10.dp
private const val SKELETON_LINE_WIDTH_FRACTION = 0.8f

/** Posters are 2:3. */
private const val POSTER_ASPECT_RATIO = 2f / 3f

/** The person photo; it grows from [AVATAR_START_SCALE] to full size while it fades in. */
private val AVATAR_SIZE = 96.dp
private const val AVATAR_START_SCALE = 0.8f

/** Notes (offline, refresh failed): card with a small dot, like the detail screen's offline note. */
private val NOTE_RADIUS = 12.dp
private val NOTE_DOT_SIZE = 6.dp
private val NOTE_SPACING = 12.dp

/** The round icon above the heading of a status block. */
private val STATUS_ICON_CIRCLE = 56.dp

/** Marker chip on a poster: dark scrim, small bold text. */
private val CHIP_BACKGROUND = Color.Black.copy(alpha = 0.8f)
private val CHIP_TEXT_SIZE = 10.sp

/**
 * Body of the Cast page (no ViewModel), so it can be tested on its own: top bar with the back arrow, person header,
 * TV Shows | Movies toggle and the poster grid, or one of the states (loading, offline prompt, error, empty section).
 * Landscape and wide windows use two panes (design: cast-filmography); the left pane stays while the grid scrolls.
 */
@Composable
fun CastContent(state: CastUiState, actions: CastActions, modifier: Modifier = Modifier) {
    // Cards that already faded in. It lives here, not in the cards, because lazy items are disposed while scrolling and
    // would play the animation again on scroll-back. A new section starts a new set, so its first cards fade in once.
    val revealed = remember(state.kind) { mutableSetOf<String>() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val twoPanes = maxWidth >= TWO_PANE_MIN_WIDTH && maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            TopBar(state.person.name, actions.onBack)
            if (twoPanes) TwoPanes(state, actions, revealed) else OnePane(state, actions, revealed)
        }
    }
}

@Composable
private fun TopBar(name: String, onBack: () -> Unit) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.gutter, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(Sizes.TouchTarget).clip(CircleShape).background(AppColors.SurfaceVariant)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)) // a person's name is never cut
    }
}

/** Portrait: the header and the toggle scroll with the grid. */
@Composable
private fun OnePane(state: CastUiState, actions: CastActions, revealed: MutableSet<String>) {
    val gridState = rememberLazyGridState()
    WithBackToTop(gridState) { gridModifier ->
        CreditsGrid(gridState, gridModifier) {
            fullWidthItem("header") { PersonHeader(state, stacked = false) }
            fullWidthItem("toggle") { ToggleRow(state, actions) }
            body(state, actions, revealed)
        }
    }
}

/** Landscape and wide: person and toggle stay on the left (scrollable on short screens), the grid scrolls on the right. */
@Composable
private fun TwoPanes(state: CastUiState, actions: CastActions, revealed: MutableSet<String>) {
    val layout = LocalLayoutSpec.current
    Row(Modifier.fillMaxSize().testTag(TWO_PANES_TAG)) {
        Column(
            Modifier
                .fillMaxWidth(LEFT_PANE_FRACTION)
                .widthIn(max = LEFT_PANE_MAX_WIDTH)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = layout.gutter, end = Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            PersonHeader(state, stacked = true)
            ToggleRow(state, actions)
        }
        Box(Modifier.fillMaxHeight().width(HAIRLINE).background(AppColors.Outline))
        val gridState = rememberLazyGridState()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            WithBackToTop(gridState) { gridModifier ->
                CreditsGrid(gridState, gridModifier) { body(state, actions, revealed) }
            }
        }
    }
}

@Composable
private fun CreditsGrid(gridState: LazyGridState, modifier: Modifier, content: LazyGridScope.() -> Unit) {
    val layout = LocalLayoutSpec.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(layout.seeAllMinCell),
        state = gridState,
        contentPadding = PaddingValues(horizontal = layout.gutter, vertical = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier = modifier.fillMaxSize().testTag(CAST_GRID_TAG),
        content = content,
    )
}

private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

// ---- header ---------------------------------------------------------------------------------------------------

/**
 * Round photo (initials when there is none), the name and the count line. [stacked] (two panes) puts the photo above
 * the text, left aligned; otherwise the photo is beside the text.
 */
@Composable
private fun PersonHeader(state: CastUiState, stacked: Boolean) {
    val line = state.countLine ?: if (state.load is CreditsState.Loading) "Loading credits..." else null
    val text: @Composable () -> Unit = {
        Text(state.person.name, style = MaterialTheme.typography.titleLarge)
        line?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted) }
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            PersonAvatar(state.person)
            Column { text() }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            PersonAvatar(state.person)
            Column(Modifier.weight(1f)) { text() }
        }
    }
}

/** The photo fades and scales in (280 ms) as if it grew out of the cast row; instant when animations are off. */
@Composable
private fun PersonAvatar(person: PersonRef) {
    val reduced = rememberReducedMotion()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) progress.animateTo(1f, tween(Motion.EXPAND)) }
    Box(
        Modifier
            .size(AVATAR_SIZE)
            .graphicsLayer {
                scaleX = AVATAR_START_SCALE + (1f - AVATAR_START_SCALE) * progress.value
                scaleY = scaleX
                alpha = progress.value
            }
            .clip(CircleShape)
            .background(fallbackGradient(person.name)),
        contentAlignment = Alignment.Center,
    ) {
        if (person.photoUrl == null) {
            Text(initialsOf(person.name), style = MaterialTheme.typography.titleLarge)
        } else {
            AsyncImage(model = person.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ToggleRow(state: CastUiState, actions: CastActions) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        SegmentedToggle(state.kind, actions.onSelectKind)
    }
}

// ---- body: cards or one of the states -------------------------------------------------------------------------

/** What fills the grid below the header: a status block, an offline or retry note, the cards, or skeletons. */
private fun LazyGridScope.body(state: CastUiState, actions: CastActions, revealed: MutableSet<String>) {
    val load = state.load
    when {
        load is CreditsState.NeedsMobileData -> fullWidthItem("mobile-data") { MobileDataPrompt(actions.onLoadWithMobileData) }
        load is CreditsState.Failed && load.saved == null -> fullWidthItem("error") { ErrorBlock(actions.onRetry) }
        load is CreditsState.Loading && load.saved == null -> skeletons()
        else -> {
            if (load is CreditsState.Loaded && load.offlineSavedAt != null) {
                fullWidthItem("offline-note") { NoteCard("Offline - showing saved credits") }
            }
            if (load is CreditsState.Failed) {
                fullWidthItem("refresh-failed") {
                    NoteCard("Couldn't refresh credits") { TextButton(onClick = actions.onRetry) { Text("Retry", color = AppColors.Accent) } }
                }
            }
            if (state.entries.isEmpty()) {
                fullWidthItem("empty") { EmptySection(state, actions) }
            } else {
                itemsIndexed(state.entries, key = { _, entry -> entry.credit.title.id }) { index, entry ->
                    CreditCard(entry, index, actions, revealed)
                }
            }
        }
    }
}

private fun LazyGridScope.skeletons() {
    items(SKELETON_CARDS, key = { "skeleton-$it" }) {
        Column {
            SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO))
            SkeletonBlock(Modifier.padding(top = Spacing.Sm).fillMaxWidth(SKELETON_LINE_WIDTH_FRACTION).height(SKELETON_LINE_HEIGHT))
        }
    }
}

/** A poster with the title and "year - role" under it. No like or bookmark buttons; a marker shows what is tracked. */
@Composable
private fun CreditCard(entry: CreditEntry, index: Int, actions: CastActions, revealed: MutableSet<String>) {
    val title = entry.credit.title
    val caption = CreditsLists.caption(entry.credit)
    val isDisliked = entry.marker == CreditMarker.DISLIKED
    Column(Modifier.revealOnce(title.id, index, revealed).clickable { actions.onOpenTitle(title) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO).clip(MaterialTheme.shapes.medium)) {
            // A disliked poster is dimmed, as everywhere else.
            PosterImage(title, Modifier.fillMaxSize().alpha(if (isDisliked) DISLIKED_POSTER_ALPHA else 1f))
            entry.marker?.let { MarkerChip(it, Modifier.align(Alignment.TopStart).padding(Spacing.Sm)) }
        }
        Text(title.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Spacing.Sm))
        if (caption.isNotEmpty()) {
            Text(caption, style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Same see-through value the other poster cards use for disliked titles. */
private const val DISLIKED_POSTER_ALPHA = 0.45f

/** All three markers look alike (dark chip, small bold text); Disliked is muted, the others are white. */
@Composable
private fun MarkerChip(marker: CreditMarker, modifier: Modifier) {
    val (label, color) = when (marker) {
        CreditMarker.LIKED -> "Liked" to AppColors.OnFilled
        CreditMarker.WATCH_LATER -> "Watch later" to AppColors.OnFilled
        CreditMarker.DISLIKED -> "Disliked" to AppColors.OnMuted
    }
    Text(
        label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = CHIP_TEXT_SIZE, fontWeight = FontWeight.Bold),
        color = color,
        modifier = modifier.clip(MaterialTheme.shapes.small).background(CHIP_BACKGROUND).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}

/**
 * The first [ANIMATED_CARDS] cards of a section fade in and rise a little, one after the other (450 ms), once.
 * [revealed] remembers which cards were animated, so a card that is scrolled out and back in appears at once.
 * Instant when animations are off.
 */
@Composable
private fun Modifier.revealOnce(id: String, index: Int, revealed: MutableSet<String>): Modifier {
    val reduced = rememberReducedMotion()
    val animate = remember(id) { !reduced && index < ANIMATED_CARDS && revealed.add(id) }
    val progress = remember(id) { Animatable(if (animate) 0f else 1f) }
    val risePx = with(LocalDensity.current) { CARD_RISE.toPx() }
    LaunchedEffect(id) {
        if (animate) progress.animateTo(1f, tween(Motion.CONTENT_REVEAL, delayMillis = index * STAGGER_STEP_MS))
    }
    return graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * risePx }
}

// ---- states ---------------------------------------------------------------------------------------------------

/** A note above the cards: surface card with a thin border, an amber dot and the text; [trailing] is e.g. a Retry button. */
@Composable
private fun NoteCard(text: String, trailing: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(NOTE_RADIUS)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = NOTE_SPACING)
            .clip(shape)
            .background(AppColors.Surface)
            .border(BorderStroke(HAIRLINE, AppColors.Outline), shape)
            .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Box(Modifier.size(NOTE_DOT_SIZE).clip(CircleShape).background(AppColors.NewEpisode))
        Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun StatusBlock(icon: ImageVector, heading: String, text: String, extra: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Box(Modifier.size(STATUS_ICON_CIRCLE).clip(CircleShape).background(AppColors.SurfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = AppColors.OnMuted)
        }
        Text(heading, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center)
        extra()
    }
}

@Composable
private fun ErrorBlock(onRetry: () -> Unit) {
    StatusBlock(Icons.Filled.Warning, "Couldn't load credits", "Check your connection and try again.") { PrimaryButton("Retry", onRetry) }
}

@Composable
private fun MobileDataPrompt(onLoad: () -> Unit) {
    StatusBlock(Icons.Filled.Info, "Credits not saved yet", "Not on Wi-Fi, so nothing is loaded.") {
        PrimaryButton("Load with mobile data", onLoad)
        Text("Asked every time, never remembered", style = MaterialTheme.typography.labelSmall, color = AppColors.OnMuted)
    }
}

@Composable
private fun EmptySection(state: CastUiState, actions: CastActions) {
    val isTv = state.kind == TitleKind.TV
    val other = if (isTv) TitleKind.MOVIE else TitleKind.TV
    StatusBlock(Icons.Filled.Search, "No credits in this section", "${state.person.name} has no ${if (isTv) "TV shows" else "movies"} we can list.") {
        if (state.otherSectionCount > 0) {
            val label = "Show ${if (other == TitleKind.TV) "TV Shows" else "Movies"} (${state.otherSectionCount})"
            OutlinedButton(
                onClick = { actions.onSelectKind(other) },
                modifier = Modifier.heightIn(min = Sizes.TouchTarget),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.SurfaceVariant),
                border = BorderStroke(HAIRLINE, AppColors.Outline),
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
            }
        }
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent, contentColor = AppColors.OnAccent)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
