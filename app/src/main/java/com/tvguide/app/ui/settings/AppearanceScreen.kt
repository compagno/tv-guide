package com.tvguide.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.ui.home.ScreenBar
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import com.tvguide.app.ui.theme.ThemePalette

/** Width from which the live preview sits beside the options (tablets and phones held sideways). */
private val SideBySideMinWidth = 700.dp

private val SwatchSize = 48.dp
private val CardCornerRadius = 16.dp
private val MaxContentWidth = 960.dp

/** The Appearance page with its ViewModel. [onBack] is the arrow in the top bar. */
@Composable
fun AppearanceScreen(onBack: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    AppearanceContent(
        appearance = appearance,
        onSelectAccent = viewModel::selectAccent,
        onSelectBackground = viewModel::selectBackground,
        onReset = viewModel::resetToDefaults,
        onBack = onBack,
    )
}

/**
 * The Appearance page body (design docs/designs/notification-time-and-themes, "Appearance"): a live preview, six accent
 * swatches, two background cards and "Reset to defaults". Single column on narrow screens; preview left and options
 * right from [SideBySideMinWidth]. Every choice applies at once everywhere (the preview is drawn with the live theme).
 */
@Composable
fun AppearanceContent(
    appearance: Appearance,
    onSelectAccent: (AccentChoice) -> Unit,
    onSelectBackground: (BackgroundChoice) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val gutter = LocalLayoutSpec.current.gutter
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = "Appearance", subtitle = "Changes apply at once", onBack = onBack)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val sideBySide = maxWidth >= SideBySideMinWidth
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter, vertical = Spacing.Md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    if (sideBySide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                            Column(Modifier.weight(1f)) { PreviewCard() }
                            Options(appearance, onSelectAccent, onSelectBackground, onReset, Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                            PreviewCard()
                            Options(appearance, onSelectAccent, onSelectBackground, onReset)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Options(
    appearance: Appearance,
    onSelectAccent: (AccentChoice) -> Unit,
    onSelectBackground: (BackgroundChoice) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
        OptionCard("Accent colour") {
            FlowRow(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                AccentChoice.entries.forEach { choice ->
                    Swatch(choice, selected = choice == appearance.accent, onClick = { onSelectAccent(choice) })
                }
            }
            Text(
                "Heart (Like), NEW badge and alerts keep their own colours so they always stand out.",
                style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted,
            )
        }
        OptionCard("Background") {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                BackgroundChoice.entries.forEach { choice ->
                    BackgroundOption(choice, selected = choice == appearance.background, onClick = { onSelectBackground(choice) })
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = Sizes.ActionButtonHeight)
                .background(AppColors.SurfaceVariant, CircleShape).border(BorderStroke(1.dp, AppColors.Outline), CircleShape)
                .clickable(role = Role.Button, onClick = onReset),
            contentAlignment = Alignment.Center,
        ) {
            Text("Reset to defaults", style = MaterialTheme.typography.labelLarge, color = AppColors.OnBackground)
        }
    }
}

@Composable
private fun OptionCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(CardCornerRadius)
    Column(
        Modifier.fillMaxWidth().background(AppColors.Surface, shape).border(BorderStroke(1.dp, AppColors.Outline), shape).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
        content()
    }
}

/** A round colour swatch with its name; the selected one has a ring in its colour and a tick. */
@Composable
private fun Swatch(choice: AccentChoice, selected: Boolean, onClick: () -> Unit) {
    val colour = ThemePalette.of(Appearance(choice, BackgroundChoice.DARK)).accent
    Column(
        Modifier.widthIn(min = Sizes.TouchTarget).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${choice.label} accent" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Box(
            Modifier.size(SwatchSize).then(if (selected) Modifier.border(BorderStroke(3.dp, colour), CircleShape).padding(Spacing.Xs) else Modifier)
                .background(colour, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = AppColors.OnAccent)
        }
        Text(choice.label, style = MaterialTheme.typography.bodySmall, color = if (selected) AppColors.OnBackground else AppColors.OnMuted)
    }
}

@Composable
private fun BackgroundOption(choice: BackgroundChoice, selected: Boolean, onClick: () -> Unit) {
    val page = ThemePalette.of(Appearance(AccentChoice.VIOLET, choice)).background
    val description = if (choice == BackgroundChoice.DARK) "Default, blue-grey surfaces" else "Pure black, saves battery on OLED"
    val shape = RoundedCornerShape(Spacing.Md)
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowMinHeight)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AppColors.Accent else AppColors.Outline), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Box(Modifier.size(Sizes.TouchTarget).background(page, RoundedCornerShape(Spacing.Sm)).border(BorderStroke(1.dp, AppColors.Outline), RoundedCornerShape(Spacing.Sm)))
        Column(Modifier.weight(1f)) {
            Text(choice.label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = AppColors.OnBackground)
            Text(description, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
    }
}

/** Small copy of the app (hero, buttons, NEW badge, chips, nav tab) drawn with the live theme. */
@Composable
private fun PreviewCard() {
    val shape = RoundedCornerShape(CardCornerRadius)
    Column(
        Modifier.fillMaxWidth().background(AppColors.Background, shape).border(BorderStroke(1.dp, AppColors.Outline), shape)
            .semantics { contentDescription = "Live preview" },
    ) {
        Column(
            Modifier.fillMaxWidth().background(AppColors.AccentTile).padding(Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            Text("New episode S2E4 - Streaming service", style = MaterialTheme.typography.labelMedium, color = AppColors.AccentSecondary)
            Text("Slow Horses", style = MaterialTheme.typography.titleLarge, color = AppColors.OnBackground)
        }
        Column(Modifier.padding(Spacing.Lg), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                PreviewPill("Watch trailer", AppColors.Accent, AppColors.OnAccent)
                PreviewPill("Like", AppColors.Liked, AppColors.OnFilled)
                PreviewPill("NEW", AppColors.NewEpisode, AppColors.OnNewEpisode)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                PreviewPill("Drama", AppColors.AccentTile, AppColors.OnAccentTile)
                PreviewPill("Thriller", AppColors.SurfaceVariant, AppColors.OnBackground)
                Text("See all", style = MaterialTheme.typography.labelLarge, color = AppColors.Accent)
            }
        }
        Row(Modifier.fillMaxWidth().background(AppColors.Surface).padding(Spacing.Md), horizontalArrangement = Arrangement.SpaceEvenly) {
            PreviewPill("Home", AppColors.AccentTile, AppColors.OnBackground)
            Text("Liked", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
            Text("Watch later", style = MaterialTheme.typography.labelMedium, color = AppColors.OnMuted)
        }
    }
}

@Composable
private fun PreviewPill(text: String, background: Color, content: Color) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = content,
        modifier = Modifier.background(background, CircleShape).padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    )
}
