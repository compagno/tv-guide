package com.tvguide.app.ui.calendar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.calendar.CalendarEventData
import com.tvguide.app.domain.calendar.Release
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.showBrief
import kotlinx.coroutines.launch

/** The release calendar page with its ViewModel: opens titles, the calendar app and the share of the .ics file. */
@Composable
fun ReleaseCalendarScreen(
    snackbarHost: SnackbarHostState,
    onBack: () -> Unit,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReleaseCalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files = hiltViewModel<CalendarFileViewModel>()

    fun addOne(release: Release) {
        val opened = startActivityOrFalse(context, CalendarInsertIntent.create(CalendarEventData.of(release)))
        scope.launch {
            snackbarHost.showBrief(if (opened) "Opening your calendar for ${release.title.name}" else "No calendar app found")
        }
    }

    fun createFile() {
        val text = viewModel.createCalendarFile() ?: return
        viewModel.onCloseExport()
        scope.launch {
            val file = files.write(text)
            val opened = startActivityOrFalse(
                context,
                Intent.createChooser(CalendarFileIntent.create(Uri.parse(file.location), file.fileName), file.fileName),
            )
            snackbarHost.showBrief(if (opened) "Calendar file ready" else "No calendar app found")
        }
    }

    ReleaseCalendarContent(
        state = state,
        actions = ReleaseCalendarActions(
            onBack = onBack,
            onSelectKind = viewModel::onSelectKind,
            onSetFilters = viewModel::onSetFilters,
            onSelectDay = viewModel::onSelectDay,
            onPreviousMonth = viewModel::onPreviousMonth,
            onNextMonth = viewModel::onNextMonth,
            onToday = viewModel::onToday,
            onGoToNextMonthWithReleases = viewModel::onGoToNextMonthWithReleases,
            onOpenTitle = onOpenTitle,
            onAddOne = ::addOne,
            onOpenExport = viewModel::onOpenExport,
            onCloseExport = viewModel::onCloseExport,
            onExportScope = viewModel::onExportScope,
            onExportPeriod = viewModel::onExportPeriod,
            onCreateFile = ::createFile,
        ),
        modifier = modifier,
    )
}

/** True when an app took the intent; false when the phone has no app for it. */
private fun startActivityOrFalse(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}
