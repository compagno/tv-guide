package com.tvguide.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.ThemePalette

/**
 * The titled PREVIEW card (design appearance-v2 / v3): a bordered frame, a header and a dashed divider around a small
 * sample screen. It is drawn with the given [palette] (not the saved theme), so it follows a slider while the finger is
 * still down. Nothing in it is tappable, unless [onTap] is given (the Colours page in two panes): then the Like, NEW, star and
 * alert samples work like the strip of a portrait phone and select that colour. [compact] (a short screen) uses a 44dp hero strip and no mini navigation bar.
 * [lowContrast] lists the colours that are hard to see; they get a line under the card (never changed by the app).
 */
@Composable
internal fun PreviewCard(
    palette: ThemePalette,
    compact: Boolean,
    lowContrast: List<ColourKind>,
    modifier: Modifier = Modifier,
    onTap: ((StripElement) -> Unit)? = null,
) {
    val frame = RoundedCornerShape(Sizes.AppearanceCardCorner)
    val muted = palette.onMuted
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Column(
            Modifier.fillMaxWidth().background(palette.surface, frame).border(BorderStroke(Sizes.PreviewBorder, muted), frame)
                .semantics { contentDescription = "Preview" },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.Md + Spacing.Xs, vertical = Spacing.Sm)
                    .drawBehind {
                        // The dashed divider under the header.
                        drawLine(muted, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("PREVIEW", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2f.sp), color = palette.onBackground)
                if (!compact) Text(if (onTap == null) "Sample only, nothing here is tappable" else "Tap a colour to change it", style = MaterialTheme.typography.labelMedium, color = palette.onMuted)
            }
            SampleScreen(palette, compact, onTap, Modifier.padding(if (compact) Spacing.Sm else Spacing.Md))
        }
        if (lowContrast.isNotEmpty()) LowContrastLine(palette, lowContrast)
    }
}

/** The line under the preview that names the colours that are hard to see. */
@Composable
internal fun LowContrastLine(palette: ThemePalette, kinds: List<ColourKind>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().dashedBox(palette.onMuted, palette.surfaceHighest).padding(Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = "Warning", tint = palette.onBackground, modifier = Modifier.size(Sizes.NoticeIcon))
        Text(
            "Low contrast here: ${kinds.joinToString(", ") { it.label }}. Shown as you chose.",
            style = MaterialTheme.typography.bodySmall, color = palette.onBackground,
        )
    }
}

/** A neutral dashed box that stays readable whatever colours are chosen. */
internal fun Modifier.dashedBox(line: Color, fill: Color): Modifier = this
    .background(fill, RoundedCornerShape(Spacing.Sm))
    .drawBehind {
        drawRoundRect(
            line, cornerRadius = androidx.compose.ui.geometry.CornerRadius(Spacing.Sm.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
        )
    }

@Composable
private fun SampleScreen(p: ThemePalette, compact: Boolean, onTap: ((StripElement) -> Unit)?, modifier: Modifier) {
    val shape = RoundedCornerShape(Spacing.Md)
    Column(modifier.fillMaxWidth().background(p.background, shape).border(BorderStroke(Sizes.HairlineBorder, p.outline), shape)) {
        if (compact) {
            Row(
                Modifier.fillMaxWidth().height(Sizes.CompactHero).background(p.accentTile).padding(horizontal = Spacing.Md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                Text("Slow Horses", style = MaterialTheme.typography.titleMedium, color = p.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("New episode S2E4", style = MaterialTheme.typography.labelMedium, color = p.accentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Column(Modifier.fillMaxWidth().background(p.accentTile).padding(Spacing.Lg), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text("New episode S2E4 - Streaming service", style = MaterialTheme.typography.labelMedium, color = p.accentSecondary)
                Text("Slow Horses", style = MaterialTheme.typography.titleLarge, color = p.onBackground)
            }
        }
        Column(Modifier.padding(if (compact) Spacing.Sm else Spacing.Lg), verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.Sm else Spacing.Md)) {
            SampleRow {
                SamplePill("Watch trailer", p.accent, p.onAccent)
                SamplePill("♥ Like", p.like, p.onLike, Modifier.tappable(StripElement.LIKE, onTap))
                SamplePill("NEW", p.newEpisode, p.onNewEpisode, Modifier.tappable(StripElement.NEW, onTap))
                StarRating(p, Modifier.tappable(StripElement.STAR, onTap))
            }
            SampleRow {
                SamplePill("Drama", p.accentTile, p.onAccentTile)
                SampleSwitch(p)
                Text("See all", style = MaterialTheme.typography.labelLarge, color = p.accent)
            }
            SampleRow {
                SampleNote("Offline", p.danger, p.dangerFill, Modifier.tappable(StripElement.ERROR, onTap))
                SampleNote("Mobile data", p.warning, p.warningFill, Modifier.tappable(StripElement.WARNING, onTap))
                SampleNote("Scan done", p.info, p.infoFill, Modifier.tappable(StripElement.INFO, onTap))
                SampleNote("Saved", p.success, p.successContainer, Modifier.tappable(StripElement.SUCCESS, onTap))
            }
        }
        if (!compact) {
            Row(Modifier.fillMaxWidth().background(p.surface).padding(Spacing.Md), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                SamplePill("Home", p.accentTile, p.onBackground)
                Text("Liked", style = MaterialTheme.typography.labelMedium, color = p.onMuted)
                Text("Watch later", style = MaterialTheme.typography.labelMedium, color = p.onMuted)
            }
        }
    }
}

/** Makes a sample act like its element of the strip when [onTap] is given; otherwise it stays plain. */
private fun Modifier.tappable(element: StripElement, onTap: ((StripElement) -> Unit)?): Modifier =
    if (onTap == null) this else this
        .heightIn(min = Sizes.TouchTarget)
        .clickable(role = Role.Button, onClick = { onTap(element) })
        .semantics { contentDescription = "Change the ${ColourStrip.kindFor(element).label} colour" }

@Composable
private fun StarRating(p: ThemePalette, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = p.rating, modifier = Modifier.size(Sizes.NoticeIcon))
        Text("8.1", style = MaterialTheme.typography.labelLarge, color = p.onBackground)
    }
}

@Composable
private fun SampleSwitch(p: ThemePalette) {
    Box(Modifier.width(Sizes.SampleSwitchWidth).height(Sizes.SampleSwitchHeight).background(p.accent, CircleShape)) {
        Box(Modifier.padding(Spacing.Xs).size(Sizes.SampleSwitchHeight - Spacing.Xs * 2).align(Alignment.CenterEnd).background(p.onAccent, CircleShape))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SampleRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm), itemVerticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun SamplePill(text: String, background: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = content,
        modifier = modifier.background(background, CircleShape).padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    )
}

@Composable
private fun SampleNote(text: String, content: Color, fill: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = content,
        modifier = modifier.background(fill, MaterialTheme.shapes.small).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    )
}

// ---- the live strip of the Colours page ----

/**
 * The sticky strip at the top of the Colours page on a portrait phone: Like, NEW, the star and the four alerts, drawn with
 * [palette]. Tapping an element works like tapping that colour's section ([onTap], see [ColourStrip]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColourStripBar(palette: ThemePalette, onTap: (StripElement) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth().background(palette.background).padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
            .semantics { contentDescription = "Live preview, tap a colour to change it" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        fun tap(element: StripElement, description: String) = Modifier
            .heightIn48()
            .clickable(role = Role.Button, onClick = { onTap(element) })
            .semantics { contentDescription = description }
        StripItem(StripElement.LIKE, "♥ Like", palette.like, palette.onLike, ::tap)
        StripItem(StripElement.NEW, "NEW", palette.newEpisode, palette.onNewEpisode, ::tap)
        Row(tap(StripElement.STAR, "Change the Rating star colour"), verticalAlignment = Alignment.CenterVertically) { StarRating(palette) }
        StripItem(StripElement.ERROR, "Error", palette.dangerFill, palette.danger, ::tap)
        StripItem(StripElement.WARNING, "Warn", palette.warningFill, palette.warning, ::tap)
        StripItem(StripElement.INFO, "Info", palette.infoFill, palette.info, ::tap)
        StripItem(StripElement.SUCCESS, "OK", palette.successContainer, palette.success, ::tap)
    }
}

private fun Modifier.heightIn48(): Modifier = this.then(Modifier.heightIn(min = Sizes.TouchTarget))

@Composable
private fun StripItem(element: StripElement, text: String, fill: Color, content: Color, tap: (StripElement, String) -> Modifier) {
    val kind = ColourStrip.kindFor(element)
    Row(tap(element, "Change the ${kind.label} colour"), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = content,
            modifier = Modifier.background(fill, CircleShape).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        )
    }
}
