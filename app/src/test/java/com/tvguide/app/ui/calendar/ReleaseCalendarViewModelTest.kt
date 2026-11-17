package com.tvguide.app.ui.calendar

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.calendar.CalendarSource
import com.tvguide.app.domain.calendar.ExportPeriod
import com.tvguide.app.domain.calendar.ExportScope
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeCalendarSourceReader
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.RecordingFileWriter
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.episodesOn
import com.tvguide.app.testutil.movie
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * The state of the release calendar screen. "Today" is Tuesday 2026-11-17. Real domain logic, fakes at the edges
 * (saved data, preferences, network). The screen reads saved data only, so being offline changes only a note.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseCalendarViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 17)
    private val clock = MutableClock(Instant.parse("2026-11-17T10:00:00Z"))
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)

    private val silo = title("tv-silo", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"))
    private val fallout = title("tv-fallout", "Fallout", service = Service.PRIME_VIDEO, genres = listOf("Action"))
    private val dune = movie("tt-dune", "Dune: Part Three", releasedOn = "2026-11-26", genres = listOf("Sci-Fi"))
    private val hoppers = movie("tt-hoppers", "Hoppers", releasedOn = "2026-11-26", genres = listOf("Comedy"))

    private val tvSources = listOf(
        CalendarSource(silo, true, episodesOn(d(11, 10), d(11, 21), d(12, 3), d(1, 14, 2027))),
        CalendarSource(fallout, false, episodesOn(d(11, 21), d(11, 28))),
    )
    private val movieSources = listOf(CalendarSource(dune, true), CalendarSource(hoppers, false))

    private fun reader(gate: CompletableDeferred<Unit>? = null) =
        FakeCalendarSourceReader(mapOf(TitleKind.TV to tvSources, TitleKind.MOVIE to movieSources), gate)

    private fun TestScope.start(
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        reader: FakeCalendarSourceReader = reader(),
        network: FakeNetwork = FakeNetwork(),
        saved: SavedStateHandle = SavedStateHandle(),
        writer: RecordingFileWriter = RecordingFileWriter(),
    ): ReleaseCalendarViewModel {
        val viewModel = ReleaseCalendarViewModel(preferences, reader, writer, network, clock, saved, mainRule.dispatcher)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun ReleaseCalendarViewModel.state() = uiState.value
    private fun ReleaseCalendarViewModel.cell(date: LocalDate) = state().cells.filterNotNull().single { it.date == date }

    // --- first look ---

    @Test
    fun `opens on the current month with today selected`() = runTest {
        val state = start().state()
        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(today, state.selectedDate)
        assertEquals(TitleKind.TV, state.kind)
        assertFalse(state.isLoading)
    }

    @Test
    fun `the grid is Monday first and November 2026 has its 30 days after six blanks`() = runTest {
        val cells = start().state().cells
        assertEquals(42, cells.size)
        assertTrue(cells.take(6).all { it == null })
        assertEquals(d(11, 1), cells[6]!!.date)
    }

    @Test
    fun `only today is marked as today and only the selected day as selected`() = runTest {
        val days = start().state().cells.filterNotNull()
        assertEquals(listOf(today), days.filter { it.isToday }.map { it.date })
        assertEquals(listOf(today), days.filter { it.isSelected }.map { it.date })
    }

    @Test
    fun `cells carry the markers of their releases`() = runTest {
        val viewModel = start()
        assertEquals(listOf(true, false), viewModel.cell(d(11, 21)).markers.dots.map { it.isLiked })
        assertTrue(viewModel.cell(d(11, 10)).markers.dots.single().isOut)
        assertTrue(viewModel.cell(d(11, 18)).markers.dots.isEmpty())
    }

    // --- loading, offline ---

    @Test
    fun `it is loading until the saved data arrives and then not`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(reader = reader(gate))
        assertTrue(viewModel.state().isLoading)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.state().isLoading)
        assertEquals(2, viewModel.cell(d(11, 21)).markers.dots.size) // the grid is filled once loaded
    }

    @Test
    fun `being off Wi-Fi still shows the saved releases and sets the offline note`() = runTest {
        val viewModel = start(network = FakeNetwork(onWifi = false))
        assertTrue(viewModel.state().isOffline)
        assertEquals(2, viewModel.cell(d(11, 21)).markers.dots.size)
    }

    @Test
    fun `on Wi-Fi the offline note is off`() = runTest {
        assertFalse(start().state().isOffline)
    }

    // --- day panel ---

    @Test
    fun `selecting a day fills the panel with its Liked and More to watch titles`() = runTest {
        val viewModel = start()
        viewModel.onSelectDay(d(11, 21))
        advanceUntilIdle()
        val panel = viewModel.state().dayReleases
        assertEquals(d(11, 21), viewModel.state().selectedDate)
        assertEquals(listOf("Silo"), panel.liked.map { it.title.name })
        assertEquals(listOf("Fallout"), panel.moreToWatch.map { it.title.name })
        assertTrue(viewModel.cell(d(11, 21)).isSelected)
        assertFalse(viewModel.cell(today).isSelected)
    }

    @Test
    fun `a day without releases has an empty panel and no hidden count`() = runTest {
        val viewModel = start()
        viewModel.onSelectDay(d(11, 18))
        advanceUntilIdle()
        assertEquals(0, viewModel.state().dayReleases.total)
        assertEquals(0, viewModel.state().hiddenOnSelectedDay)
    }

    // --- sections ---

    @Test
    fun `switching to Movies shows only movies and saves the section for Home`() = runTest {
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(preferences)
        viewModel.onSelectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
        assertEquals(TitleKind.MOVIE, preferences.preferences.first().kind)
        viewModel.onSelectDay(d(11, 26))
        advanceUntilIdle()
        assertEquals(listOf("Dune: Part Three"), viewModel.state().dayReleases.liked.map { it.title.name })
        assertEquals(listOf("Hoppers"), viewModel.state().dayReleases.moreToWatch.map { it.title.name })
        assertTrue(viewModel.cell(d(11, 21)).markers.dots.isEmpty()) // no TV episodes in the Movies section
    }

    @Test
    fun `the section starts from the saved section`() = runTest {
        val viewModel = start(FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
        assertEquals(2, viewModel.cell(d(11, 26)).markers.dots.size) // Dune and Hoppers
        assertTrue(viewModel.cell(d(11, 21)).markers.dots.isEmpty()) // no TV episodes
    }

    // --- filters ---

    @Test
    fun `filters narrow More to watch and count the hidden ones but keep Liked titles`() = runTest {
        val preferences = FakeUserPreferencesStore(UserPreferences(filters = Filters(services = setOf(Service.NETFLIX))))
        val viewModel = start(preferences)
        viewModel.onSelectDay(d(11, 21))
        advanceUntilIdle()
        assertEquals(listOf("Silo"), viewModel.state().dayReleases.liked.map { it.title.name })
        assertTrue(viewModel.state().dayReleases.moreToWatch.isEmpty())
        assertEquals(1, viewModel.state().hiddenOnSelectedDay)
    }

    @Test
    fun `a filtered out release has no dot on the grid but a Liked one keeps its dot`() = runTest {
        val preferences = FakeUserPreferencesStore(UserPreferences(filters = Filters(services = setOf(Service.NETFLIX))))
        val viewModel = start(preferences)
        assertEquals(listOf(true), viewModel.cell(d(11, 21)).markers.dots.map { it.isLiked })
        assertTrue(viewModel.cell(d(11, 28)).markers.dots.isEmpty())
    }

    @Test
    fun `changing the filters updates the state and is saved for Home`() = runTest {
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(preferences)
        val onlyApple = Filters(services = setOf(Service.APPLE_TV_PLUS))
        viewModel.onSetFilters(onlyApple)
        advanceUntilIdle()
        assertEquals(onlyApple, viewModel.state().filters)
        assertEquals(onlyApple, preferences.preferences.first().filters)
    }

    // --- month navigation ---

    @Test
    fun `next month selects its first day and previous month goes back`() = runTest {
        val viewModel = start()
        viewModel.onNextMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 12), viewModel.state().month)
        assertEquals(d(12, 1), viewModel.state().selectedDate)
        viewModel.onPreviousMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 11), viewModel.state().month)
    }

    @Test
    fun `next month crosses the year end`() = runTest {
        val viewModel = start()
        repeat(2) { viewModel.onNextMonth() }
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 1), viewModel.state().month)
    }

    @Test
    fun `going back stops at six months before this month and the previous button is off there`() = runTest {
        val viewModel = start()
        repeat(10) { viewModel.onPreviousMonth() }
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 5), viewModel.state().month)
        assertFalse(viewModel.state().canGoPrevious)
    }

    @Test
    fun `the previous button is on one month after the earliest month`() = runTest {
        val viewModel = start()
        repeat(5) { viewModel.onPreviousMonth() }
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 6), viewModel.state().month)
        assertTrue(viewModel.state().canGoPrevious)
    }

    @Test
    fun `the Today button returns to this month and selects today`() = runTest {
        val viewModel = start()
        repeat(3) { viewModel.onNextMonth() }
        viewModel.onToday()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 11), viewModel.state().month)
        assertEquals(today, viewModel.state().selectedDate)
    }

    @Test
    fun `selecting a day outside the shown month is ignored`() = runTest {
        val viewModel = start()
        viewModel.onSelectDay(d(12, 3))
        advanceUntilIdle()
        assertEquals(today, viewModel.state().selectedDate)
    }

    @Test
    fun `an empty month says so, a month with releases does not`() = runTest {
        val viewModel = start()
        assertFalse(viewModel.state().monthIsEmpty)
        repeat(2) { viewModel.onNextMonth() } // January 2027 has one Silo episode
        advanceUntilIdle()
        assertFalse(viewModel.state().monthIsEmpty)
        viewModel.onNextMonth() // February 2027: nothing known
        advanceUntilIdle()
        assertTrue(viewModel.state().monthIsEmpty)
        assertTrue(viewModel.state().cells.filterNotNull().all { it.markers.dots.isEmpty() })
    }

    @Test
    fun `go to the next month with releases jumps over to December and selects the first release day`() = runTest {
        val viewModel = start()
        viewModel.onGoToNextMonthWithReleases()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 12), viewModel.state().month) // December has Silo on the 3rd
        assertEquals(d(12, 3), viewModel.state().selectedDate)
    }

    @Test
    fun `go to the next month with releases stays put when nothing later is known`() = runTest {
        val viewModel = start()
        repeat(3) { viewModel.onNextMonth() } // February 2027, nothing after it
        advanceUntilIdle()
        viewModel.onGoToNextMonthWithReleases()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 2), viewModel.state().month)
    }

    // --- state restore ---

    @Test
    fun `a new view model with the same saved state shows the same month and day`() = runTest {
        val saved = SavedStateHandle()
        val first = start(saved = saved)
        first.onNextMonth()
        first.onSelectDay(d(12, 3))
        advanceUntilIdle()
        val restored = start(saved = saved)
        assertEquals(YearMonth.of(2026, 12), restored.state().month)
        assertEquals(d(12, 3), restored.state().selectedDate)
    }

    // --- export sheet ---

    @Test
    fun `the export sheet starts closed with Liked only and this month, counting Liked events of the shown month`() = runTest {
        val viewModel = start()
        assertFalse(viewModel.state().export.isOpen)
        viewModel.onOpenExport()
        advanceUntilIdle()
        val export = viewModel.state().export
        assertTrue(export.isOpen)
        assertEquals(ExportScope.LIKED_ONLY, export.scope)
        assertEquals(ExportPeriod.SHOWN_MONTH, export.period)
        assertEquals(2, export.count) // Silo on 10 Nov and 21 Nov
    }

    @Test
    fun `choosing everything shown or next 3 months updates the live count`() = runTest {
        val viewModel = start()
        viewModel.onOpenExport()
        viewModel.onExportScope(ExportScope.EVERYTHING_SHOWN)
        advanceUntilIdle()
        assertEquals(4, viewModel.state().export.count) // Silo x2, Fallout x2 in November
        viewModel.onExportPeriod(ExportPeriod.NEXT_THREE_MONTHS)
        advanceUntilIdle()
        // From 17 Nov: Silo 21 Nov, 3 Dec; Fallout 21 Nov, 28 Nov. 14 Jan 2027 is also within 3 months.
        assertEquals(5, viewModel.state().export.count)
    }

    @Test
    fun `the count follows the filters when everything shown is chosen`() = runTest {
        val preferences = FakeUserPreferencesStore(UserPreferences(filters = Filters(services = setOf(Service.NETFLIX))))
        val viewModel = start(preferences)
        viewModel.onOpenExport()
        viewModel.onExportScope(ExportScope.EVERYTHING_SHOWN)
        advanceUntilIdle()
        assertEquals(2, viewModel.state().export.count) // only the Liked Silo episodes remain
    }

    @Test
    fun `an empty choice has count zero and creates no file`() = runTest {
        val viewModel = start()
        repeat(3) { viewModel.onNextMonth() } // February 2027
        viewModel.onOpenExport()
        advanceUntilIdle()
        assertEquals(0, viewModel.state().export.count)
        assertNull(viewModel.createCalendarFile())
    }

    @Test
    fun `creating the file gives calendar text with exactly the counted events`() = runTest {
        val viewModel = start()
        viewModel.onOpenExport()
        advanceUntilIdle()
        val text = viewModel.createCalendarFile()
        assertNotNull(text)
        assertEquals(viewModel.state().export.count, text!!.lines().count { it.trim() == "BEGIN:VEVENT" })
        assertTrue(text.contains("SUMMARY:Silo - S1E1"))
        assertFalse(text.contains("Fallout")) // Liked only by default
    }

    @Test
    fun `creating the file writes the calendar text through the writer and reports where it is`() = runTest {
        val writer = RecordingFileWriter()
        val viewModel = start(writer = writer)
        viewModel.onOpenExport()
        advanceUntilIdle()
        viewModel.onCreateFile()
        advanceUntilIdle()
        val event = viewModel.fileEvent.value as CalendarFileEvent.Ready
        assertEquals("Nudge-releases.ics", event.file.fileName)
        assertEquals("Nudge-releases.ics", writer.written.single().first)
        assertTrue(writer.written.single().second.contains("SUMMARY:Silo - S1E1"))
        assertFalse(viewModel.state().export.isOpen)
        viewModel.onFileEventHandled()
        assertNull(viewModel.fileEvent.value)
    }

    @Test
    fun `a writer that fails gives a Failed event and nothing else`() = runTest {
        val writer = RecordingFileWriter().apply { failWith = java.io.IOException("disk full") }
        val viewModel = start(writer = writer)
        viewModel.onOpenExport()
        advanceUntilIdle()
        viewModel.onCreateFile()
        advanceUntilIdle()
        assertEquals(CalendarFileEvent.Failed, viewModel.fileEvent.value)
    }

    @Test
    fun `creating a file with nothing to add writes nothing and keeps the sheet`() = runTest {
        val writer = RecordingFileWriter()
        val viewModel = start(writer = writer)
        repeat(3) { viewModel.onNextMonth() } // February 2027
        viewModel.onOpenExport()
        advanceUntilIdle()
        viewModel.onCreateFile()
        advanceUntilIdle()
        assertTrue(writer.written.isEmpty())
        assertNull(viewModel.fileEvent.value)
        assertTrue(viewModel.state().export.isOpen)
    }

    @Test
    fun `the live count is not worked out while the sheet is closed`() = runTest {
        assertEquals(0, start().state().export.count)
    }

    @Test
    fun `closing the sheet keeps the chosen options for next time during this visit`() = runTest {
        val viewModel = start()
        viewModel.onOpenExport()
        viewModel.onExportScope(ExportScope.EVERYTHING_SHOWN)
        viewModel.onCloseExport()
        advanceUntilIdle()
        assertFalse(viewModel.state().export.isOpen)
        assertEquals(ExportScope.EVERYTHING_SHOWN, viewModel.state().export.scope)
    }
}
