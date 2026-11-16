package com.tvguide.app.ui.exchange

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvguide.app.domain.exchange.TickState
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing

// ---- icons the core icon set does not have (path data copied from the approved mockups, viewBox 24) ----

internal fun vectorIcon(name: String, pathData: String): ImageVector = ImageVector.Builder(
    name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString(pathData).toNodes(),
    pathFillType = PathFillType.NonZero,
    fill = SolidColor(Color.Black), // the real colour comes from the Icon's tint
).build()

/** Three dots in a row: the "More" item of the bottom bar / rail. */
val MoreIcon: ImageVector = vectorIcon(
    "More",
    "M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
)

/** Two vertical arrows: "Export and import lists". */
val SwapIcon: ImageVector = vectorIcon(
    "Swap",
    "M16 17.01V10h-2v7.01h-3L15 21l4-3.99h-3zM9 3L5 6.99h3V14h2V6.99h3L9 3z",
)

/** A document: the chosen file. */
val FileIcon: ImageVector = vectorIcon(
    "File",
    "M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6zm-1 7V3.5L18.5 9H13z",
)

/** A folder: "Import". */
val FolderIcon: ImageVector = vectorIcon(
    "Folder",
    "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
)

// ---- small building blocks of the Export and import page and its sheets ----

/** How a button looks. */
enum class ButtonStyle { PRIMARY, SECONDARY, WARNING, DISABLED }

/** Pill button, 48dp tall (or [compact] 36dp). A disabled button ignores taps. */
@Composable
fun ExchangeButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    compact: Boolean = false,
    dimmed: Boolean = false,
) {
    val container = when (style) {
        ButtonStyle.PRIMARY -> AppColors.Accent
        ButtonStyle.SECONDARY -> AppColors.SurfaceVariant
        ButtonStyle.WARNING -> AppColors.NewEpisode
        ButtonStyle.DISABLED -> AppColors.SurfaceHighest
    }
    val content = when (style) {
        ButtonStyle.PRIMARY -> AppColors.OnAccent
        ButtonStyle.SECONDARY -> AppColors.OnBackground
        ButtonStyle.WARNING -> AppColors.OnWarning
        ButtonStyle.DISABLED -> AppColors.OnDisabled
    }
    val shape = RoundedCornerShape(if (compact) 18.dp else 24.dp)
    // The outer box is the 48dp touch target; the pill inside is 36dp for compact buttons.
    Box(
        modifier
            .heightIn(min = Sizes.TouchTarget)
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = style != ButtonStyle.DISABLED && !dimmed, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (compact) 36.dp else Sizes.ActionButtonHeight)
                .clip(shape)
                .background(container)
                .then(if (style == ButtonStyle.SECONDARY) Modifier.border(1.dp, AppColors.Outline, shape) else Modifier)
                .padding(horizontal = if (compact) Spacing.Md else 20.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (dimmed) content.copy(alpha = 0.45f) else content
            if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
        }
    }
}

/** Rounded square with an icon: the header tile of a card or menu item. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, background: Color = AppColors.AccentTile, tint: Color = AppColors.OnAccentTile) {
    Box(modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

/** Square tick box. Only the row around it is clickable, so it has no semantics of its own. */
@Composable
fun TickBox(checked: Boolean, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (checked) AppColors.Accent else Color.Transparent, tween(Motion.PRESS), label = "tickFill")
    val border by animateColorAsState(if (checked) AppColors.Accent else AppColors.CheckboxBorder, tween(Motion.PRESS), label = "tickBorder")
    Box(
        modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(fill).border(2.dp, border, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(18.dp))
    }
}

/** Tick box for a parent row: empty, a dash when only some children are ticked, or a tick. */
@Composable
fun TriStateTickBox(state: TickState, modifier: Modifier = Modifier) {
    if (state != TickState.SOME) return TickBox(state == TickState.ALL, modifier)
    Box(
        modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.Accent),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(width = 12.dp, height = 2.dp).background(AppColors.OnAccent)) }
}

/** On / off switch drawn like the mockup (52x32). The row around it is the clickable, semantic part. */
@Composable
fun SwitchTrack(on: Boolean, modifier: Modifier = Modifier, middle: Boolean = false) {
    // [middle] is the position of a parent switch when only some of its children are on.
    val track by animateColorAsState(
        if (middle) AppColors.AccentMiddle else if (on) AppColors.Accent else AppColors.SurfaceHighest, tween(Motion.STATE_CHANGE), label = "swTrack",
    )
    val knob by animateColorAsState(if (on) AppColors.OnAccent else AppColors.ControlOff, tween(Motion.STATE_CHANGE), label = "swKnob")
    val knobOffset by animateDpAsState(if (middle) 16.dp else if (on) 26.dp else 6.dp, tween(Motion.STATE_CHANGE), label = "swOffset")
    Box(modifier.width(52.dp).height(32.dp).clip(CircleShape).background(track)) {
        Box(Modifier.offset(x = knobOffset, y = 6.dp).size(20.dp).clip(CircleShape).background(knob))
    }
}

/** Colours of a note box. */
enum class NoteTone { INFO, WARNING, ERROR }

/** A rounded note with an icon (errors, warnings, hints). */
@Composable
fun NoteBox(tone: NoteTone, icon: ImageVector, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val (fill, border, text) = when (tone) {
        NoteTone.INFO -> Triple(AppColors.InfoNoteFill, AppColors.InfoNoteBorder, AppColors.InfoNoteText)
        NoteTone.WARNING -> Triple(AppColors.WarningNoteFill, AppColors.WarningNoteBorder, AppColors.WarningNoteText)
        NoteTone.ERROR -> Triple(AppColors.DangerNoteFill, AppColors.DangerNoteBorder, AppColors.DangerNoteText)
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(fill).border(BorderStroke(1.dp, border), shape).padding(Spacing.Md),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = text, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalContentColor provides text,
                LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
            ) { content() }
        }
    }
}

/** Colours of the big round icon on a status screen. */
enum class CircleTone { NEUTRAL, SUCCESS, DANGER, WARNING }

/** A status screen: big round icon, title and a short explanation. */
@Composable
fun BigState(tone: CircleTone, icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    val (fill, tint) = when (tone) {
        CircleTone.NEUTRAL -> AppColors.SurfaceVariant to AppColors.OnMuted
        CircleTone.SUCCESS -> AppColors.SuccessContainer to AppColors.Success
        CircleTone.DANGER -> AppColors.DangerContainer to AppColors.Danger
        CircleTone.WARNING -> AppColors.WarningContainer to AppColors.WarningIcon
    }
    Column(
        modifier.fillMaxWidth().padding(vertical = Spacing.Xl, horizontal = Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground, textAlign = TextAlign.Center)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.OnMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 340.dp),
        )
    }
}

/** "1 title" / "5 titles". */
fun titlesText(count: Int): String = if (count == 1) "1 title" else "$count titles"
