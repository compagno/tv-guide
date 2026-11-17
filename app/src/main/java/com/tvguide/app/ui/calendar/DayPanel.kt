package com.tvguide.app.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.calendar.Release
import com.tvguide.app.domain.calendar.ReleaseKind
import com.tvguide.app.domain.calendar.ReleaseText
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.components.PosterImage
import com.tvguide.app.ui.components.SkeletonBlock
import com.tvguide.app.ui.exchange.vectorIcon
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.PillShape
import com.tvguide.app.ui.theme.Spacing
import java.time.LocalDate

/** Poster width in a release row: 56dp on phones, 64dp on wide screens (design). */
private val PhonePosterWidth = 56.dp
private val WidePosterWidth = 64.dp

/** Height of a grey placeholder row while the dates load (about one release row). */
private val RowSkeletonHeight = 84.dp

/** Calendar-plus: the "Add to calendar" icon (path built from the Material calendar with a plus). */
internal val CalendarPlusIcon = vectorIcon(
    "CalendarPlus",
    "M19 3h-1V1h-2v2H8V1H6v2H5c-1.11 0-1.99.9-1.99 2L3 19c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V8h14v11zm-5.5-9h-3v2.5H8v3h2.5V18h3v-2.5H16v-3h-2.5V10z",
)

/** The calendar glyph of the empty states. */
private val CalendarIcon = vectorIcon(
    "Calendar",
    "M19 3h-1V1h-2v2H8V1H6v2H5c-1.11 0-1.99.9-1.99 2L3 19c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V8h14v11z",
)

/** Everything under (or beside) the grid: the selected day, or the empty-month message when the month has nothing. */
@Composable
internal fun DayArea(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions, onShowFilters: () -> Unit) {
    Column(Modifier.testTag(DAY_PANEL_TAG).padding(top = Spacing.Lg)) {
        when {
            state.isLoading -> LoadingPanel()
            state.monthIsEmpty -> EmptyMonth(state, actions.onGoToNextMonthWithReleases)
            else -> DayPanel(state, actions, onShowFilters)
        }
    }
}

@Composable
private fun LoadingPanel() {
    val layout = LocalLayoutSpec.current
    Column(Modifier.padding(horizontal = layout.gutter), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        repeat(2) {
            SkeletonBlock(Modifier.fillMaxWidth().heightIn(min = RowSkeletonHeight), CalendarStyle.RowShape)
        }
    }
}

@Composable
private fun DayPanel(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions, onShowFilters: () -> Unit) {
    val layout = LocalLayoutSpec.current
    val day = state.dayReleases
    DayHeader(state.selectedDate, state.today, day.total)
    if (day.liked.isNotEmpty()) {
        GroupHeader(if (state.kind == TitleKind.TV) "Your Liked shows" else "Your Liked movies", AppColors.Accent)
        ReleaseRows(day.liked, state.today, actions)
    }
    if (day.moreToWatch.isNotEmpty()) {
        GroupHeader("More to watch", AppColors.AccentSecondary)
        ReleaseRows(day.moreToWatch, state.today, actions)
    }
    if (day.total == 0) {
        NothingOnThisDay(state)
    } else if (state.hiddenOnSelectedDay > 0) {
        Row(
            Modifier.padding(horizontal = layout.gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text("${state.hiddenOnSelectedDay} more hidden by your filters", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            TextButton(onClick = onShowFilters) { Text("Show filters") }
        }
    }
}

@Composable
private fun DayHeader(selected: LocalDate, today: LocalDate, total: Int) {
    val layout = LocalLayoutSpec.current
    val count = when (total) {
        0 -> "No releases"
        1 -> "1 release"
        else -> "$total releases"
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(CalendarDateText.dayLong(selected), style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground)
            Text(count, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            if (selected.isBefore(today)) Text("Already out", style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
        }
        if (selected == today) {
            Text(
                "Today", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccent, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(PillShape).background(AppColors.Accent).padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun GroupHeader(text: String, dotColor: Color) {
    val layout = LocalLayoutSpec.current
    Row(
        Modifier.padding(horizontal = layout.gutter, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = AppColors.OnMuted)
    }
}

@Composable
private fun ReleaseRows(releases: List<Release>, today: LocalDate, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    Column(Modifier.padding(horizontal = layout.gutter).padding(bottom = Spacing.Sm), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        releases.forEach { ReleaseRow(it, today, actions) }
    }
}

/** One compact release row: poster, kind badge, name, service - genre, episode text and the add-to-calendar button. */
@Composable
private fun ReleaseRow(release: Release, today: LocalDate, actions: ReleaseCalendarActions) {
    val layout = LocalLayoutSpec.current
    val shape = CalendarStyle.RowShape
    Row(
        Modifier.fillMaxWidth().clip(shape).background(AppColors.Surface).border(BorderStroke(1.dp, AppColors.Outline), shape)
            .clickable(role = Role.Button) { actions.onOpenTitle(release.title) }.padding(Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(
            release.title,
            Modifier.width(if (layout.isExpanded) WidePosterWidth else PhonePosterWidth).aspectRatio(2f / 3f).clip(CalendarStyle.PosterShape),
            showScrim = false,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            KindBadge(release.kind)
            Text(
                release.title.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = AppColors.OnBackground, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(serviceAndGenre(release), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted)
            Text(
                episodeText(release, today), style = MaterialTheme.typography.bodyMedium,
                color = if (release.isOut(today)) AppColors.OnMuted else AppColors.AccentSecondary,
            )
        }
        IconButton(onClick = { actions.onAddOne(release) }, modifier = Modifier.size(44.dp)) {
            Icon(CalendarPlusIcon, contentDescription = "Add ${release.title.name} to calendar", tint = AppColors.OnBackground)
        }
    }
}

@Composable
private fun KindBadge(kind: ReleaseKind) {
    val label = when (kind) {
        ReleaseKind.NEW_SERIES -> "New series"
        ReleaseKind.MOVIE -> "Movie"
        ReleaseKind.EPISODE -> return
    }
    Text(
        label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = AppColors.OnBackground,
        modifier = Modifier.clip(CalendarStyle.ChipShape)
            .background(if (kind == ReleaseKind.NEW_SERIES) AppColors.Accent.copy(alpha = CalendarStyle.NEW_SERIES_TINT) else AppColors.SurfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** "Apple TV+ - Science-Fiction"; a missing service reads "Streaming service". */
private fun serviceAndGenre(release: Release): String =
    listOfNotNull(ReleaseText.serviceName(release.title.service), release.title.genres.firstOrNull()).joinToString(" - ")

private fun episodeText(release: Release, today: LocalDate): String {
    val out = release.isOut(today)
    val episode = release.episode ?: return if (out) "Released" else "Release day"
    val text = "Season ${episode.season}, Episode ${episode.number}"
    return if (out) "Aired: $text" else text
}

@Composable
private fun NothingOnThisDay(state: ReleaseCalendarUiState) {
    val layout = LocalLayoutSpec.current
    val reason = if (state.hiddenOnSelectedDay > 0) {
        "${state.hiddenOnSelectedDay} hidden by your filters."
    } else {
        val what = if (state.kind == TitleKind.TV) "episodes or premieres" else "movie releases"
        "No $what are known for ${CalendarDateText.dayShort(state.selectedDate)}."
    }
    BigMessage("Nothing on this day", reason, compact = true, modifier = Modifier.padding(horizontal = layout.gutter))
}

@Composable
private fun EmptyMonth(state: ReleaseCalendarUiState, onNextWithReleases: () -> Unit) {
    val explanation = if (state.kind == TitleKind.TV) {
        "Release dates show up here once they are published. Like more shows to see their next episodes."
    } else {
        "Movie release dates show up here once they are known."
    }
    BigMessage("Nothing known for ${CalendarDateText.monthName(state.month)}", explanation, compact = false) {
        TextButton(onClick = onNextWithReleases) { Text("Go to the next month with releases") }
    }
}

/** Icon circle, heading and text, centred (design "bigstate"). [action] is an optional button below. */
@Composable
private fun BigMessage(
    heading: String,
    text: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = if (compact) Spacing.Lg else Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(if (compact) 48.dp else 72.dp).clip(CircleShape).background(AppColors.SurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CalendarIcon, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(if (compact) 24.dp else 36.dp))
        }
        Text(heading, style = MaterialTheme.typography.titleMedium, color = AppColors.OnBackground, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.OnMuted, textAlign = TextAlign.Center)
        action()
    }
}
