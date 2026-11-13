package com.tvguide.app.ui.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing

/**
 * True while the strip is on screen. The "Offline - showing saved data" line hides itself then, because the strip already
 * says the same thing.
 */
val LocalMobileDataNoticeShown = compositionLocalOf { false }

/** Below this width the short sentence is used so nothing is cut off (a 360dp portrait phone). */
private val ShortTextBelowWidth = 400.dp

/** The notice strip is 40dp tall (the X keeps its own 48dp tap target). */
private val StripHeight = 40.dp

/**
 * The "Using mobile data" strip shown above the whole screen while the mobile-data setting is on and there is no
 * Wi-Fi (design docs/designs/settings-and-nav). Whether it shows is decided by `MobileDataNotice`; this is only the
 * strip: [onTurnOff] switches the setting off, [onDismiss] (the X) hides it until Wi-Fi availability changes.
 */
@Composable
fun MobileDataNoticeStrip(onTurnOff: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().background(AppColors.WarningNoteFill)) {
        val text = if (maxWidth < ShortTextBelowWidth) "Using mobile data (no Wi-Fi)" else "Using mobile data because Wi-Fi is unavailable"
        Row(
            Modifier.fillMaxWidth().heightIn(min = StripHeight).padding(start = Spacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(AppColors.WarningNoteText))
            Text(text, style = MaterialTheme.typography.labelLarge, color = AppColors.WarningNoteText, modifier = Modifier.weight(1f))
            Box(
                Modifier.heightIn(min = Sizes.TouchTarget).clickable(role = Role.Button, onClick = onTurnOff).padding(horizontal = Spacing.Sm),
                contentAlignment = Alignment.Center,
            ) {
                Text("Turn off", style = MaterialTheme.typography.labelLarge, color = AppColors.WarningNoteText)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss notice", tint = AppColors.WarningNoteText)
            }
        }
    }
}
