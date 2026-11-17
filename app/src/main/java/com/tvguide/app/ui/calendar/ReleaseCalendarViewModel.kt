package com.tvguide.app.ui.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.calendar.CalendarExport
import com.tvguide.app.domain.calendar.CalendarSource
import com.tvguide.app.domain.calendar.CalendarSourceReader
import com.tvguide.app.domain.calendar.DayMarkers
import com.tvguide.app.domain.calendar.DayReleases
import com.tvguide.app.domain.calendar.ExportPeriod
import com.tvguide.app.domain.calendar.ExportScope
import com.tvguide.app.domain.calendar.IcsWriter
import com.tvguide.app.domain.calendar.MonthGrid
import com.tvguide.app.domain.calendar.Release
import com.tvguide.app.domain.calendar.ReleaseCalendar
import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.NetworkStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** A title name written inside a grid cell on wide screens. */
data class CellChip(val name: String, val isLiked: Boolean, val isOut: Boolean)

/** What happened to "Create calendar file". */
sealed interface CalendarFileEvent {
    /** The file is written; [file] is where a calendar app can read it. */
    data class Ready(val file: ExportedFile) : CalendarFileEvent

    /** The file could not be written. */
    data object Failed : CalendarFileEvent
}

/** One day cell of the grid. [chips] are the first titles of the day (Liked first), used on wide screens instead of dots. */
data class DayCell(
    val date: LocalDate,
    val markers: DayMarkers,
    val isToday: Boolean,
    val isSelected: Boolean,
    val chips: List<CellChip> = emptyList(),
) {
    /** How many releases the day has (dots plus the "+n" of the markers). */
    val releaseCount: Int get() = markers.dots.size + markers.extra
}

/** The Add to calendar sheet: whether it is open, the chosen options and the live event count. */
data class ExportState(
    val isOpen: Boolean = false,
    val scope: ExportScope = ExportScope.DEFAULT,
    val period: ExportPeriod = ExportPeriod.DEFAULT,
    val count: Int = 0,
)

/** Everything the release calendar screen draws. */
data class ReleaseCalendarUiState(
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    /** The grid, row by row, seven per row; null = blank cell. */
    val cells: List<DayCell?> = emptyList(),
    val dayReleases: DayReleases = DayReleases(emptyList(), emptyList()),
    /** Releases of the selected day that the filters hide. */
    val hiddenOnSelectedDay: Int = 0,
    val monthIsEmpty: Boolean = false,
    val canGoPrevious: Boolean = false,
    val export: ExportState = ExportState(),
)

/**
 * State of the release calendar. It reads saved data only (no scan of its own) and takes the section and filters from
 * the same preferences as Home. The shown month and selected day are kept in [SavedStateHandle] (rotation, process death).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReleaseCalendarViewModel internal constructor(
    private val preferences: UserPreferencesStore,
    private val reader: CalendarSourceReader,
    private val fileWriter: ExportFileWriter,
    private val network: NetworkStatus,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {
    /** Used by Hilt. Reading the saved titles and building the releases runs on [Dispatchers.Default], not on the main thread. */
    @Inject
    constructor(
        preferences: UserPreferencesStore,
        reader: CalendarSourceReader,
        fileWriter: ExportFileWriter,
        network: NetworkStatus,
        clock: Clock,
        savedState: SavedStateHandle,
    ) : this(preferences, reader, fileWriter, network, clock, savedState, Dispatchers.Default)

    /** The saved titles of [kind], or null while they are being read. */
    private data class Loaded(val kind: TitleKind, val sources: List<CalendarSource>?)

    /** What the owner chose on screen: month, day and the export sheet. */
    private data class Navigation(val month: YearMonth, val selected: LocalDate, val export: ExportState)

    /**
     * The releases and settings that the screen state is built from, worked out ONCE per change of the saved data or the
     * preferences (not on every tap): [all] before filters, [shown] after filters, [shownByDate] for the grid cells.
     * [isReady] is false while the saved titles are still being read or belong to the other section.
     */
    private class Data(
        val prefs: UserPreferences,
        val isReady: Boolean,
        val all: List<Release>,
        val shown: List<Release>,
        val shownByDate: Map<LocalDate, List<Release>>,
        val monthsWithReleases: Set<YearMonth>,
    )

    private val today: LocalDate get() = LocalDate.now(clock)

    private val _fileEvent = MutableStateFlow<CalendarFileEvent?>(null)

    /**
     * Set when the .ics file was written (or failed). The screen opens the calendar app and then calls [onFileEventHandled].
     * The file is written here, in the ViewModel, so a rotation in the middle does not cancel it.
     */
    val fileEvent: StateFlow<CalendarFileEvent?> = _fileEvent

    private val navigation = MutableStateFlow(restoreNavigation())

    private val loaded: Flow<Loaded> = preferences.preferences.map { it.kind }.distinctUntilChanged().flatMapLatest { kind ->
        flow {
            emit(Loaded(kind, null))
            emit(Loaded(kind, reader.load(kind)))
        }
    }

    private val data: StateFlow<Data?> = combine(preferences.preferences, loaded) { prefs, loaded -> buildData(prefs, loaded) }
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Everything the screen draws. */
    val uiState: StateFlow<ReleaseCalendarUiState> = combine(data, navigation) { data, navigation -> buildState(data, navigation) }
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialState())

    private fun buildData(prefs: UserPreferences, loaded: Loaded): Data {
        val sources = loaded.sources
        if (sources == null || loaded.kind != prefs.kind) return Data(prefs, false, emptyList(), emptyList(), emptyMap(), emptySet())
        val all = ReleaseCalendar.releases(sources, prefs.kind)
        val shown = ReleaseCalendar.visible(all, prefs.filters)
        return Data(prefs, true, all, shown, shown.groupBy { it.date }, all.map { YearMonth.from(it.date) }.toSet())
    }

    private fun initialState(): ReleaseCalendarUiState {
        val nav = navigation.value
        return ReleaseCalendarUiState(
            kind = preferences.lastKnownKind, month = nav.month, selectedDate = nav.selected, today = today,
            isLoading = true, canGoPrevious = ReleaseCalendar.canGoPrevious(nav.month, today),
        )
    }

    private fun restoreNavigation(): Navigation {
        val month = savedState.get<String>(KEY_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: YearMonth.from(today)
        val selected = savedState.get<String>(KEY_SELECTED)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val day = if (selected != null && YearMonth.from(selected) == month) selected else defaultDayOf(month)
        return Navigation(month, day, ExportState())
    }

    /** Today when it is in [month], otherwise the 1st. */
    private fun defaultDayOf(month: YearMonth): LocalDate = if (YearMonth.from(today) == month) today else month.atDay(1)

    private fun buildState(data: Data?, nav: Navigation): ReleaseCalendarUiState {
        val today = today
        val canGoPrevious = ReleaseCalendar.canGoPrevious(nav.month, today)
        if (data == null || !data.isReady) {
            return initialState().copy(
                kind = data?.prefs?.kind ?: preferences.lastKnownKind, filters = data?.prefs?.filters ?: Filters.NONE,
                month = nav.month, selectedDate = nav.selected, isOffline = !network.isOnWifi(),
                cells = MonthGrid.cells(nav.month).map { day -> day?.let { emptyCell(it, nav.selected, today) } },
                canGoPrevious = canGoPrevious, export = nav.export, isLoading = true,
            )
        }
        val kind = data.prefs.kind
        val filters = data.prefs.filters
        return ReleaseCalendarUiState(
            kind = kind, filters = filters, month = nav.month, selectedDate = nav.selected, today = today,
            isLoading = false, isOffline = !network.isOnWifi(),
            cells = MonthGrid.cells(nav.month).map { day -> day?.let { cellOf(it, data.shownByDate[it].orEmpty(), nav.selected, today) } },
            dayReleases = ReleaseCalendar.onDay(data.shownByDate[nav.selected].orEmpty(), nav.selected),
            hiddenOnSelectedDay = ReleaseCalendar.hiddenCount(data.all, filters, nav.selected),
            monthIsEmpty = nav.month !in data.monthsWithReleases, // filters do not make a month "empty"
            canGoPrevious = canGoPrevious,
            export = nav.export.copy(count = exportCount(data, nav, today)),
        )
    }

    private fun emptyCell(date: LocalDate, selected: LocalDate, today: LocalDate) =
        DayCell(date, DayMarkers(emptyList(), 0), isToday = date == today, isSelected = date == selected)

    /** The live count is only needed while the sheet is open. */
    private fun exportCount(data: Data, nav: Navigation, today: LocalDate): Int =
        if (nav.export.isOpen) CalendarExport.count(data.all, nav.export.scope, nav.export.period, nav.month, today, data.prefs.filters) else 0

    /** [releasesOfDay] are the shown releases of [date] only (grouped once per change, not searched for in every cell). */
    private fun cellOf(date: LocalDate, releasesOfDay: List<Release>, selected: LocalDate, today: LocalDate): DayCell {
        val ofDay = ReleaseCalendar.onDay(releasesOfDay, date)
        val chips = (ofDay.liked + ofDay.moreToWatch).take(MAX_CHIPS).map { CellChip(it.title.name, it.isLiked, it.isOut(today)) }
        return DayCell(date, ReleaseCalendar.markers(releasesOfDay, date, today), isToday = date == today, isSelected = date == selected, chips = chips)
    }

    private fun showMonth(month: YearMonth, selected: LocalDate = defaultDayOf(month)) {
        savedState[KEY_MONTH] = month.toString()
        savedState[KEY_SELECTED] = selected.toString()
        navigation.update { it.copy(month = month, selected = selected) }
    }

    /** The arrow to the month before; does nothing at the earliest month. */
    fun onPreviousMonth() {
        val month = navigation.value.month
        if (ReleaseCalendar.canGoPrevious(month, today)) showMonth(month.minusMonths(1), month.minusMonths(1).atDay(1))
    }

    /** The arrow to the next month; there is no limit forwards. */
    fun onNextMonth() {
        val next = navigation.value.month.plusMonths(1)
        showMonth(next, next.atDay(1))
    }

    /** The Today button: back to this month with today selected. */
    fun onToday() = showMonth(YearMonth.from(today), today)

    /** Selects [date]; a day outside the shown month is ignored. */
    fun onSelectDay(date: LocalDate) {
        if (YearMonth.from(date) != navigation.value.month) return
        showMonth(navigation.value.month, date)
    }

    /** Jumps to the next month that has releases and selects its first release day. Stays put when nothing later is known. */
    fun onGoToNextMonthWithReleases() {
        val current = data.value?.takeIf { it.isReady } ?: return
        val target = ReleaseCalendar.nextMonthWithReleases(current.shown, navigation.value.month) ?: return
        val firstDay = current.shown.filter { YearMonth.from(it.date) == target }.minOf { it.date }
        showMonth(target, firstDay)
    }

    /** The TV Shows | Movies toggle; shared with Home. */
    fun onSelectKind(kind: TitleKind) {
        viewModelScope.launch { preferences.setKind(kind) }
    }

    /** The filter panel; shared with Home. */
    fun onSetFilters(filters: Filters) {
        viewModelScope.launch { preferences.setFilters(filters) }
    }

    /** Opens the Add to calendar sheet. */
    fun onOpenExport() = navigation.update { it.copy(export = it.export.copy(isOpen = true)) }

    /** Closes the sheet; the chosen options are kept for this visit. */
    fun onCloseExport() = navigation.update { it.copy(export = it.export.copy(isOpen = false)) }

    /** "What to add". */
    fun onExportScope(scope: ExportScope) = navigation.update { it.copy(export = it.export.copy(scope = scope)) }

    /** "Period". */
    fun onExportPeriod(period: ExportPeriod) = navigation.update { it.copy(export = it.export.copy(period = period)) }

    /** The .ics text for the chosen options, or null when there is nothing to add. */
    fun createCalendarFile(): String? {
        val current = data.value?.takeIf { it.isReady } ?: return null
        val nav = navigation.value
        val chosen = CalendarExport.select(current.all, nav.export.scope, nav.export.period, nav.month, today, current.prefs.filters)
        return if (chosen.isEmpty()) null else IcsWriter.write(chosen, clock.instant())
    }

    /** "Create calendar file": closes the sheet and writes the file; the result arrives in [fileEvent]. Nothing to add does nothing. */
    fun onCreateFile() {
        val text = createCalendarFile() ?: return
        onCloseExport()
        viewModelScope.launch {
            _fileEvent.value = try {
                CalendarFileEvent.Ready(fileWriter.write(FILE_NAME, text))
            } catch (_: IOException) {
                CalendarFileEvent.Failed
            }
        }
    }

    /** The screen has dealt with [fileEvent]. */
    fun onFileEventHandled() {
        _fileEvent.value = null
    }

    companion object {
        private const val FILE_NAME = "Nudge-releases.ics"

        /** SavedStateHandle keys. */
        const val KEY_MONTH = "calendar_month"
        const val KEY_SELECTED = "calendar_selected"
        private const val STOP_TIMEOUT_MS = 5_000L

        /** Title names written in a cell on wide screens. */
        const val MAX_CHIPS = 2
    }
}
