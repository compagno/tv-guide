package com.tvguide.app.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.AiredEpisodeTile
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.EpisodeDateText
import com.tvguide.app.domain.detail.EpisodeFreshness
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.UpcomingEpisodeTile
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.components.BookmarkOutline
import com.tvguide.app.ui.components.PosterCard
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.components.SkeletonBlock
import com.tvguide.app.ui.components.fallbackGradient
import com.tvguide.app.ui.components.rememberReducedMotion
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.FillKind
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

// The detail screen follows docs/designs/title-detail: one scrolling column in portrait, two panes in landscape.

/** Longest overview that is shown completely without a "More" button (the design clamps longer ones to 4 lines). */
private const val OVERVIEW_SHORT_LIMIT = 200
private const val OVERVIEW_COLLAPSED_LINES = 4

/** Scroll distance after which the top bar turns solid and shows the title (design: about 230dp). */
private val SOLID_BAR_AFTER = Sizes.DetailBarSolidAfter


/**
 * The detail screen body (no ViewModel), so it can be tested on its own.
 * Portrait: hero, buttons, then the body in one column (two columns on tablets). Landscape: two panes
 * that scroll on their own. Missing data is simply left out, except for a few helpful placeholders.
 */
@Composable
fun TitleDetailContent(
    state: TitleDetailUiState,
    actions: TitleDetailActions,
    modifier: Modifier = Modifier,
    /** The "Add to collection" button shown under Watch later; null leaves it out (the screen supplies it). */
    collectionButton: (@Composable () -> Unit)? = null,
) {
    val reveal = rememberReveal()
    BoxWithConstraints(modifier.fillMaxSize().background(AppColors.Background)) {
        if (maxWidth > maxHeight) {
            LandscapePanes(state, actions, reveal, collectionButton)
        } else {
            PortraitPage(state, actions, reveal, collectionButton)
        }
    }
}

/** 0 to 1 over 450ms when the screen opens (content fade-in, poster scale-up); instantly 1 with reduced motion. */
@Composable
private fun rememberReveal(): Float {
    val reduced = rememberReducedMotion()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) progress.animateTo(1f, tween(Motion.CONTENT_REVEAL)) }
    return progress.value
}

// ---- page layouts ---------------------------------------------------------------------------------------

@Composable
private fun PortraitPage(state: TitleDetailUiState, actions: TitleDetailActions, reveal: Float, collectionButton: (@Composable () -> Unit)?) {
    val layout = LocalLayoutSpec.current
    val scroll = rememberScrollState()
    val solidAfterPx = with(LocalDensity.current) { SOLID_BAR_AFTER.toPx() }
    val solid by remember { derivedStateOf { scroll.value > solidAfterPx } }
    val wide = layout.useNavRail // tablets (and any window wider than a phone): bigger hero, two-column body
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().testTag(BODY_TAG).verticalScroll(scroll).alpha(reveal)) {
            Hero(state, posterWidth = layout.detailPosterWidth(landscape = false), reveal = reveal)
            Buttons(state, actions, Modifier.padding(horizontal = layout.gutter, vertical = Spacing.Lg), collectionButton)
            Body(state, actions, twoColumns = wide, Modifier.padding(horizontal = layout.gutter))
        }
        TopBar(title = if (solid) state.title?.name else null, solid = solid, onBack = actions.onBack)
    }
}

@Composable
private fun LandscapePanes(state: TitleDetailUiState, actions: TitleDetailActions, reveal: Float, collectionButton: (@Composable () -> Unit)?) {
    val layout = LocalLayoutSpec.current
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().alpha(reveal)) {
            Column(Modifier.weight(LEFT_PANE_WEIGHT).fillMaxSize().verticalScroll(rememberScrollState())) {
                Hero(state, posterWidth = layout.detailPosterWidth(landscape = true), reveal = reveal)
                Buttons(state, actions, Modifier.padding(horizontal = layout.gutter, vertical = Spacing.Md), collectionButton)
            }
            Column(
                Modifier.weight(1f - LEFT_PANE_WEIGHT).fillMaxSize().testTag(BODY_TAG).verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.gutter).padding(top = Spacing.Lg),
            ) {
                Body(state, actions, twoColumns = false, Modifier)
            }
        }
        TopBar(title = null, solid = false, onBack = actions.onBack)
    }
}

private const val LEFT_PANE_WEIGHT = 0.4f

/** Test tag of the scrolling area that holds the body (the whole page in portrait, the right pane in landscape). */
const val BODY_TAG = "detail_body"

/** Back arrow; in portrait it turns into a solid bar with the title after some scrolling. */
@Composable
private fun TopBar(title: String?, solid: Boolean, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (solid) AppColors.Surface else Color.Transparent)
            .windowInsetsPadding(WindowInsets.statusBars) // after the background: the solid bar also covers the status bar
            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(Sizes.TouchTarget).clip(CircleShape).background(if (solid) Color.Transparent else AppColors.ScrimLight),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (solid) AppColors.OnBackground else AppColors.OnScrim)
        }
        if (title != null) {
            Text(
                title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Spacing.Md),
            )
        }
    }
}

// ---- hero ----------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(state: TitleDetailUiState, posterWidth: Dp, reveal: Float) {
    val layout = LocalLayoutSpec.current
    val title = state.title
    // On Light the dark hero ends in rounded corners above the light page, so the edge looks intended.
    val edge = if (AppColors.IsLight) Modifier.clip(RoundedCornerShape(bottomStart = Sizes.DetailHeroLightCorner, bottomEnd = Sizes.DetailHeroLightCorner)) else Modifier
    Box(Modifier.fillMaxWidth().then(edge)) {
        // Backdrop: the poster, blurred, under a dark scrim (blur needs Android 12+; older versions show it darker).
        Box(Modifier.matchParentSize().background(fallbackGradient(title?.name.orEmpty())))
        if (title?.imageUrl != null) {
            AsyncImage(
                model = title.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().blur(22.dp).alpha(0.7f),
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to AppColors.HeroScrimMid, 0.6f to AppColors.DetailScrimMid, 1f to AppColors.DetailScrimEnd),
            ),
        )
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = layout.gutter).padding(top = Sizes.DetailTopClearance, bottom = Spacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
            verticalAlignment = Alignment.Bottom,
        ) {
            val posterModifier = Modifier
                .width(posterWidth)
                .aspectRatio(2f / 3f)
                .scale(0.92f + 0.08f * reveal)
                .clip(MaterialTheme.shapes.medium)
            if (title != null) PosterImage(title, posterModifier, showScrim = false)
            else SkeletonBlock(posterModifier)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Text(kickerText(state, title), style = MaterialTheme.typography.labelMedium, color = AppColors.AccentSecondary)
                if (title != null) {
                    Text(
                        title.name, style = MaterialTheme.typography.headlineLarge.copy(fontSize = layout.heroTitleSize(posterWidth * 3)),
                        color = AppColors.OnScrim,
                    ) // the title is never cut
                } else {
                    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(28.dp))
                }
                MetaLine(state)
                BadgeText(state)?.let { Badge(it, isRecent = state.badge == DetailBadge.RECENT_EPISODE) }
            }
        }
    }
}

private fun kickerText(state: TitleDetailUiState, title: Title?): String {
    if (state.ref.kind == TitleKind.MOVIE) return "Movie"
    return "TV show · " + if (title?.isEnded == true) "Ended" else "Ongoing"
}

/**
 * Year, star + rating, runtime and service pill on ONE vertical centre line: every item is a box of the same height with
 * its content centred, and the row aligns its items by their centres. The star is the core Star icon, not a text glyph
 * (a glyph comes from another font with another baseline and sat above the line).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaLine(state: TitleDetailUiState) {
    val title = state.title ?: return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        title.year?.let { MetaItem("meta-year") { MetaText(it.toString()) } }
        title.rating?.let {
            MetaItem("meta-rating") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = AppColors.Rating, modifier = Modifier.size(16.dp).testTag("meta-star"))
                    Text(
                        String.format(Locale.ENGLISH, "%.1f", it),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, lineHeightStyle = CenteredLines),
                        color = AppColors.OnScrim,
                    )
                }
            }
        }
        state.details?.runtimeMinutes?.let { MetaItem("meta-runtime") { MetaText(runtimeText(it)) } }
        title.service?.let {
            MetaItem("meta-service") {
                Text(
                    it.displayName,
                    style = MaterialTheme.typography.labelMedium.copy(lineHeightStyle = CenteredLines),
                    modifier = Modifier.clip(PillShape).background(AppColors.GlassFill).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** Same-height box that centres its content, so all meta items share one centre line. */
@Composable
private fun MetaItem(tag: String, content: @Composable () -> Unit) {
    Box(Modifier.height(MetaItemHeight).testTag(tag), contentAlignment = Alignment.Center) { content() }
}

/** Height of every item of the meta line. */
private val MetaItemHeight = 24.dp

/** Puts the text exactly in the middle of its line (no extra font padding above or below the digits). */
private val CenteredLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

@Composable
private fun MetaText(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall.copy(lineHeightStyle = CenteredLines), color = AppColors.OnHeroMuted)

private fun runtimeText(minutes: Int): String =
    if (minutes >= 60) "${minutes / 60}h" + (minutes % 60).takeIf { it > 0 }?.let { " ${it}m" }.orEmpty() else "$minutes min"

private fun BadgeText(state: TitleDetailUiState): String? = when (state.badge) {
    DetailBadge.NEW_EPISODE -> "NEW EPISODE"
    DetailBadge.RECENT_EPISODE -> state.episodeTiles?.lastAired?.ref?.let { "RECENT ${episodeShort(it)}" }
    DetailBadge.NEW_RELEASE -> "NEW RELEASE"
    null -> null
}

private fun episodeShort(ref: EpisodeRef) = "S${ref.season} E${ref.number}"

@Composable
private fun Badge(text: String, isRecent: Boolean) {
    Text(
        text, style = MaterialTheme.typography.labelSmall,
        color = if (isRecent) AppColors.OnBackground else AppColors.OnNewEpisode,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (isRecent) AppColors.SurfaceHighest else AppColors.NewEpisode)
            .then(if (!isRecent && AppColors.NewEpisodeOutline.alpha > 0f) Modifier.border(1.dp, AppColors.NewEpisodeOutline, MaterialTheme.shapes.small) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

// ---- Like / Dislike / Watch later buttons ------------------------------------------------------------------------

@Composable
private fun Buttons(state: TitleDetailUiState, actions: TitleDetailActions, modifier: Modifier, collectionButton: (@Composable () -> Unit)?) {
    val title = state.title
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        // Thumbs up and down sit side by side, like on the cards; Watch later has its own row below.
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            ActionButton(
                // Liking a disliked title clears the dislike (the repository does that).
                modifier = Modifier.weight(1f),
                label = if (state.isLiked) "Liked" else "Like",
                icon = if (state.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                active = state.isLiked, activeColor = AppColors.Liked, activeFill = FillKind.LIKE, enabled = title != null,
                onClick = { title?.let(actions.onToggleLike) },
            )
            ActionButton(
                modifier = Modifier.weight(1f),
                label = if (state.isDisliked) "Disliked" else "Dislike",
                icon = if (state.isDisliked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                iconFacesDown = true,
                active = state.isDisliked, activeColor = AppColors.Disliked, activeFill = FillKind.OTHER, enabled = title != null,
                onClick = { title?.let(actions.onToggleDislike) },
            )
        }
        ActionButton(
            modifier = Modifier,
            label = if (state.isWatchLater) "Saved for later" else "Watch later",
            icon = if (state.isWatchLater) BookmarkFilled else BookmarkOutline,
            active = state.isWatchLater, activeColor = AppColors.Accent, activeFill = FillKind.ACCENT, enabled = title != null,
            onClick = { title?.let(actions.onToggleWatchLater) },
        )
        collectionButton?.invoke()
    }
}

@Composable
private fun ActionButton(
    modifier: Modifier,
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    activeFill: FillKind,
    enabled: Boolean,
    onClick: () -> Unit,
    /** The core icon set has no Thumb down, so Dislike draws the thumb upside down. */
    iconFacesDown: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(Sizes.ActionButtonHeight),
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) activeColor else AppColors.SurfaceVariant,
            contentColor = if (active) AppColors.onFill(activeFill) else AppColors.OnBackground,
            disabledContainerColor = AppColors.Surface,
            disabledContentColor = AppColors.OnMuted,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp).graphicsLayer { scaleY = if (iconFacesDown) -1f else 1f })
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = Spacing.Sm))
    }
}

// ---- body ------------------------------------------------------------------------------------------------

@Composable
private fun Body(state: TitleDetailUiState, actions: TitleDetailActions, twoColumns: Boolean, modifier: Modifier) {
    val load = state.load
    val details = state.details
    Column(modifier.padding(bottom = Spacing.Xxl), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
        if (load is DetailsState.Loaded && load.offlineSavedAt != null) OfflineNote(load.offlineSavedAt)
        when {
            details != null -> {
                if (load is DetailsState.Failed) RefreshFailedBar(actions.onRetry)
                LoadedBody(state, details, actions, twoColumns)
            }
            load is DetailsState.NeedsMobileData -> MessageBox(
                symbol = "⚡", heading = "Connect to Wi-Fi to load details",
                text = "Details load on Wi-Fi only and this title is not saved on your device yet. You can still use the buttons above.",
                buttonLabel = "Load with mobile data (this once)", onButton = actions.onLoadWithMobileData,
            )
            load is DetailsState.Failed -> MessageBox(
                symbol = "!", heading = "Couldn't load this " + if (state.ref.kind == TitleKind.TV) "show" else "movie",
                text = "Something went wrong while loading the details. Nothing is saved for this title yet.",
                buttonLabel = "Retry", onButton = actions.onRetry,
            )
            else -> LoadingBody()
        }
    }
}

@Composable
private fun LoadingBody() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Loading details" },
            color = AppColors.Accent, trackColor = AppColors.SurfaceVariant,
        )
        SkeletonBlock(Modifier.fillMaxWidth(0.3f).height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(68.dp), MaterialTheme.shapes.large)
    }
}

@Composable
private fun MessageBox(symbol: String, heading: String, text: String, buttonLabel: String, onButton: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(AppColors.Surface).padding(Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(symbol, style = MaterialTheme.typography.titleLarge, color = AppColors.Accent)
        Text(heading, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center)
        Button(onClick = onButton, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent, contentColor = AppColors.OnAccent)) {
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun OfflineNote(savedAt: Instant) {
    val text = "Offline - showing details saved ${savedAgo(savedAt, Instant.now())}. Episodes and similar titles refresh when you are on Wi-Fi."
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(AppColors.Surface).padding(Spacing.Md),
    )
}

private fun savedAgo(savedAt: Instant, now: Instant): String = when (val days = Duration.between(savedAt, now).toDays()) {
    0L -> "today"
    1L -> "yesterday"
    else -> "$days days ago"
}

/** Shown above a saved copy when the refresh failed: the old details stay, Retry is one tap away. */
@Composable
private fun RefreshFailedBar(onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(AppColors.Surface).padding(horizontal = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Couldn't refresh. Showing the saved copy.", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = onRetry) {
            Text("Retry", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
        }
    }
}

@Composable
private fun LoadedBody(state: TitleDetailUiState, details: TitleDetails, actions: TitleDetailActions, twoColumns: Boolean) {
    val title = details.title
    val about: @Composable () -> Unit = {
        OverviewSection(details.overview, title.genres, state.overviewExpanded, actions.onToggleOverview)
        details.trailerUrl?.let { TrailerSection(it, state.trailerEnabled, actions.onOpenTrailer) }
    }
    val where: @Composable () -> Unit = { WhereToWatchSection(state, title, actions.onToggleLastAiredWatched) }
    if (twoColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) { about() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) { where() }
        }
    } else {
        about()
        where()
    }
    if (details.cast.isNotEmpty()) CastRow(details.cast, actions.onOpenCast)
    if (state.similar.isNotEmpty()) SimilarRow(state, actions)
}

@Composable
private fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewSection(overview: String?, genres: List<String>, expanded: Boolean, onToggle: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionTitle("Overview")
        if (overview == null) {
            Text("No description available yet.", style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted)
        } else {
            val isLong = overview.length > OVERVIEW_SHORT_LIMIT
            Text(
                overview, style = MaterialTheme.typography.bodyLarge, color = AppColors.OnBackground,
                maxLines = if (isLong && !expanded) OVERVIEW_COLLAPSED_LINES else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.animateContentSize(tween(Motion.EXPAND)),
            )
            if (isLong) {
                Text(
                    if (expanded) "Less" else "More", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent,
                    modifier = Modifier.clickable(onClick = onToggle).padding(vertical = Spacing.Xs),
                )
            }
        }
        if (genres.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                genres.forEach { genre ->
                    Text(
                        genre, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(PillShape).background(AppColors.SurfaceVariant).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/** "Watch trailer" opens YouTube outside the app. Visible but disabled (with a note) when we are not on Wi-Fi. */
@Composable
private fun TrailerSection(url: String, enabled: Boolean, onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionTitle("Trailer")
        Surface(
            onClick = { onOpen(url) }, enabled = enabled, shape = MaterialTheme.shapes.large,
            color = AppColors.Surface, contentColor = if (enabled) AppColors.OnBackground else AppColors.OnMuted,
            border = BorderStroke(1.dp, AppColors.Outline),
            modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.6f),
        ) {
            Row(Modifier.padding(Spacing.Md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                Icon(
                    Icons.Filled.PlayArrow, contentDescription = null, tint = AppColors.OnAccent,
                    modifier = Modifier.size(Sizes.IconBox).clip(CircleShape).background(AppColors.Accent).padding(8.dp),
                )
                Column {
                    Text("Watch trailer", style = MaterialTheme.typography.labelLarge)
                    Text(
                        if (enabled) "Opens YouTube outside the app" else "Connect to Wi-Fi to watch the trailer.",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun WhereToWatchSection(state: TitleDetailUiState, title: Title, onToggleWatched: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionTitle("Where to watch")
        val service = title.service
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(AppColors.Surface).padding(Spacing.Md),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                service?.displayName?.take(1) ?: "?", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                modifier = Modifier.size(Sizes.IconBox).clip(MaterialTheme.shapes.small).background(AppColors.SurfaceHighest).padding(top = 8.dp),
            )
            Column {
                if (service != null) {
                    Text(service.displayName, style = MaterialTheme.typography.labelLarge)
                    Text("Streaming service", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
                } else {
                    Text("Unknown service", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (title.kind == TitleKind.TV) EpisodeTilesSection(state, title, onToggleWatched) else ReleaseTile(title, state.badge == DetailBadge.NEW_RELEASE)
    }
}

@Composable
private fun EpisodeTilesSection(state: TitleDetailUiState, title: Title, onToggleWatched: () -> Unit) {
    val tiles = state.episodeTiles
    if (tiles == null) {
        InfoTile(kicker = "Episodes", heading = "No episode information yet", detail = null, highlight = false)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        tiles.lastAired?.let { LastAiredTile(it, state.lastAiredWatched, onToggleWatched) }
        val next = tiles.next
        if (next != null) UpcomingTile(next)
        else InfoTile("Next episode", if (title.isEnded) "Show has ended" else "No upcoming episode with a known date", null, false)
    }
}

@Composable
private fun LastAiredTile(tile: AiredEpisodeTile, watchedFlag: Boolean, onToggleWatched: () -> Unit) {
    val isNew = tile.freshness == EpisodeFreshness.NEW
    // A mark only counts while the episode is NEW, so a stale flag is ignored here too.
    val watched = isNew && watchedFlag
    val tag = when (tile.freshness) {
        EpisodeFreshness.NEW -> "NEW"
        EpisodeFreshness.RECENT -> "RECENT"
        EpisodeFreshness.OLD -> null
    }
    InfoTile(
        kicker = "Last aired" + tag?.let { " · $it" }.orEmpty() + if (watched) " · Watched" else "",
        heading = spelledOut(tile.ref),
        detail = listOfNotNull(tile.name, EpisodeDateText.lastAired(tile.date)).joinToString(" · "),
        highlight = isNew,
        accent = if (watched) AppColors.NewEpisodeWatched else AppColors.NewEpisode,
        trailing = if (isNew) { { MarkWatchedControl(watched, onToggleWatched) } } else null,
    )
}

/** Below this screen width the control shows only its check icon (design: "under about 320dp"). */
private const val NARROW_SCREEN_DP = 320

/** The check icon of the control is smaller than the text next to it. */
private val WatchedIconSize = 14.dp

/** Visual height of the control; its touch target is 48dp high. */
private val WatchedControlHeight = 28.dp

/** Minimum touch target size (Material guideline). */
private val WatchedTouchTarget = 48.dp

/**
 * Quiet text button at the end of the NEW "Last aired" tile: "Mark watched" (muted) or "Watched" (dim amber).
 * It is a toggle, so tapping "Watched" again removes the mark. Icon only on narrow screens.
 */
@Composable
private fun MarkWatchedControl(watched: Boolean, onToggle: () -> Unit) {
    val label = if (watched) "Watched" else "Mark watched"
    val color by animateColorAsState(
        if (watched) AppColors.NewEpisodeWatched else AppColors.OnMuted, tween(Motion.STATE_CHANGE), label = "watched-color",
    )
    val iconOnly = LocalConfiguration.current.screenWidthDp < NARROW_SCREEN_DP
    Box(
        Modifier
            // The touch target sticks out of the tile padding so the tile does not grow.
            .offset(x = Spacing.Sm, y = -Spacing.Md)
            // Natural width (the label must never be cut off); only the minimum is the touch target size.
            .defaultMinSize(minWidth = WatchedTouchTarget, minHeight = WatchedTouchTarget)
            .toggleable(value = watched, role = Role.Button, onValueChange = { onToggle() })
            .then(if (iconOnly) Modifier.semantics { contentDescription = label } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(WatchedControlHeight).padding(horizontal = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = color, modifier = Modifier.size(WatchedIconSize))
            if (!iconOnly) Text(label, style = MaterialTheme.typography.labelMedium, color = color, softWrap = false)
        }
    }
}

@Composable
private fun UpcomingTile(tile: UpcomingEpisodeTile) {
    InfoTile("Coming soon", spelledOut(tile.ref), listOfNotNull(tile.name, EpisodeDateText.comingSoon(tile.date)).joinToString(" · "), false)
}

private fun spelledOut(ref: EpisodeRef) = "Season ${ref.season}, Episode ${ref.number}"

/** The movie's "Release" tile: a full date, or only the year when that is all we know. Nothing at all if neither is known. */
@Composable
private fun ReleaseTile(title: Title, isNew: Boolean) {
    val fullDate = title.premiered?.let(::parseFullDate)
    val year = title.year ?: title.premiered?.take(4)?.toIntOrNull()
    val text = when {
        fullDate != null -> "Released ${EpisodeDateText.lastAired(fullDate)}"
        year != null -> "Released $year"
        else -> return
    }
    InfoTile("Release" + if (isNew) " · NEW" else "", text, if (fullDate == null) "Only the year is known" else null, isNew)
}

private fun parseFullDate(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (notADate: java.time.format.DateTimeParseException) {
    null
}

@Composable
private fun InfoTile(
    kicker: String,
    heading: String,
    detail: String?,
    highlight: Boolean,
    accent: Color = AppColors.NewEpisode,
    trailing: (@Composable () -> Unit)? = null,
) {
    // The highlight colour fades when it changes (for example amber to dim amber after "Mark watched").
    val highlightColor by animateColorAsState(accent, tween(Motion.STATE_CHANGE), label = "tile-accent")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AppColors.Surface)
            .border(BorderStroke(1.dp, if (highlight) highlightColor else AppColors.Outline), MaterialTheme.shapes.large)
            .padding(Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(kicker, style = MaterialTheme.typography.labelMedium, color = if (highlight) highlightColor else AppColors.OnMuted)
            Text(heading, style = MaterialTheme.typography.labelLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        trailing?.invoke()
    }
}

// ---- cast and similar --------------------------------------------------------------------------------------

@Composable
private fun CastRow(cast: List<CastMember>, onOpenCast: (PersonRef) -> Unit) {
    val layout = LocalLayoutSpec.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionTitle("Cast")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), contentPadding = PaddingValues(end = layout.gutter)) {
            // The same actor can play several characters, so the name alone is not a unique key (a duplicate key crashes the row).
            itemsIndexed(cast, key = { index, person -> "$index:${person.name}" }) { _, person -> CastPerson(person, onOpenCast) }
        }
    }
}

/** Round photo (initials when there is no photo), name and character. Tapping it opens the person's Cast page. */
@Composable
private fun CastPerson(person: CastMember, onOpenCast: (PersonRef) -> Unit) {
    Column(
        Modifier
            .width(Sizes.CastItemWidth)
            .defaultMinSize(minHeight = Sizes.TouchTarget)
            .clip(MaterialTheme.shapes.medium)
            .clickable { onOpenCast(PersonRef(person.name, person.tvMazeId, person.photoUrl)) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(Sizes.CastAvatar).clip(CircleShape).background(fallbackGradient(person.name)), contentAlignment = Alignment.Center) {
            Text(initialsOf(person.name), style = MaterialTheme.typography.titleMedium)
            if (person.photoUrl != null) {
                AsyncImage(model = person.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Text(
            person.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.Xs),
        )
        person.character?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center)
        }
    }
}

/** "Rebecca Ferguson" -> "RF"; the first letters of the first two words. */
internal fun initialsOf(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

@Composable
private fun SimilarRow(state: TitleDetailUiState, actions: TitleDetailActions) {
    val layout = LocalLayoutSpec.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        val heading = if (state.ref.kind == TitleKind.TV) "Similar shows" else "Similar movies"
        SectionTitle(heading)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), contentPadding = PaddingValues(end = layout.gutter)) {
            // distinctBy: a repeated id would be a duplicate lazy-list key, which crashes.
            items(state.similar.distinctBy { it.id }, key = { it.id }) { similar ->
                PosterCard(
                    title = similar, isLiked = similar.id in state.likedIds, isDisliked = similar.id in state.dislikedIds, badge = null,
                    caption = listOfNotNull(similar.service?.displayName, similar.genres.firstOrNull(), similar.year?.toString()).joinToString(" · "),
                    captionIsReason = false,
                    onClick = { actions.onOpenTitle(similar) },
                    onToggleLike = { actions.onToggleLike(similar) },
                    modifier = Modifier.width(layout.posterWidth),
                )
            }
        }
    }
}
