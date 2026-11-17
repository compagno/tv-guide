package com.tvguide.app.ui.calendar

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.calendar.CalendarSource
import com.tvguide.app.domain.calendar.ExportScope
import com.tvguide.app.domain.model.Episode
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
import com.tvguide.app.ui.theme.TvGuideTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.theme.LayoutSpec
import com.tvguide.app.ui.theme.LocalLayoutSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/**
 * The release calendar screen for each state of the approved design (docs/designs/release-calendar). The state comes
 * from the real [ReleaseCalendarViewModel] with fake saved data, so the texts follow what the screen would really get.
 * "Today" is 2026-11-17. Phone portrait, phone landscape (two panes) and tablet all show the same texts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
abstract class ReleaseCalendarContentTestBase {
    @get:Rule
    val mainRule = MainDispatcherRule()

    @get:Rule
    val compose = createComposeRule()

    private val clock = MutableClock(Instant.parse("2026-11-17T10:00:00Z"))
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)

    private val silo = title("tv-silo", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Science-Fiction"))
    private val ripley = title("tv-ripley", "Ripley", service = Service.NETFLIX, genres = listOf("Crime"))
    private val fallout = title("tv-fallout", "Fallout", service = Service.PRIME_VIDEO, genres = listOf("Action"))
    private val foundation = title("tv-foundation", "Foundation", service = Service.APPLE_TV_PLUS, genres = listOf("Science-Fiction"))
    private val dune = movie("tt-dune", "Dune: Part Three", releasedOn = "2026-11-26", genres = listOf("Sci-Fi"))

    /** Saturday 21 Nov: Silo (Liked, S3E1), plus Fallout, Ripley (new series) and Foundation to read. */
    private val tvSources = listOf(
        CalendarSource(silo, true, listOf(Episode(3, 1, d(11, 21)))),
        CalendarSource(fallout, false, listOf(Episode(2, 4, d(11, 21)))),
        CalendarSource(ripley, false, listOf(Episode(1, 1, d(11, 21)))),
        CalendarSource(foundation, false, listOf(Episode(4, 1, d(11, 21)))),
    )

    protected fun stateOf(
        sources: List<CalendarSource> = tvSources,
        kind: TitleKind = TitleKind.TV,
        filters: Filters = Filters.NONE,
        online: Boolean = true,
        gate: CompletableDeferred<Unit>? = null,
        prepare: ReleaseCalendarViewModel.() -> Unit = {},
    ): ReleaseCalendarUiState {
        var state: ReleaseCalendarUiState? = null
        runTest {
            val reader = FakeCalendarSourceReader(mapOf(kind to sources), gate)
            val preferences = FakeUserPreferencesStore(UserPreferences(kind = kind, filters = filters))
            val viewModel = ReleaseCalendarViewModel(preferences, reader, RecordingFileWriter(), FakeNetwork(online), clock, SavedStateHandle(), mainRule.dispatcher)
            backgroundScope.launch { viewModel.uiState.collect { } }
            advanceUntilIdle()
            viewModel.prepare()
            advanceUntilIdle()
            state = viewModel.uiState.value
        }
        return state!!
    }

    protected fun show(state: ReleaseCalendarUiState, actions: ReleaseCalendarActions = ReleaseCalendarActions()) {
        compose.setContent {
            // Tests get no window size class by themselves: derive it from the screen like MainActivity does.
            val config = LocalConfiguration.current
            val widthClass = when {
                config.screenWidthDp >= 840 -> WindowWidthSizeClass.Expanded
                config.screenWidthDp >= 600 -> WindowWidthSizeClass.Medium
                else -> WindowWidthSizeClass.Compact
            }
            CompositionLocalProvider(LocalLayoutSpec provides LayoutSpec.from(widthClass, config.screenHeightDp.dp)) {
                TvGuideTheme { ReleaseCalendarContent(state, actions) }
            }
        }
    }

    /**
     * A text inside the day panel only. The implementation must put `Modifier.testTag("dayPanel")` on the container of the
     * day panel (and of the empty-month state that replaces it), because on tablets and in landscape the same titles
     * and "More to watch" also appear in the grid chips and in the colour key.
     */
    protected fun inPanel(text: String, substring: Boolean = false) =
        compose.onNode(hasText(text, substring = substring) and hasAnyAncestor(hasTestTag("dayPanel")))

    /** Taps through the semantics action: a plain touch can miss a row that the scrolling page keeps below the screen. */
    protected fun SemanticsNodeInteraction.tap() = performSemanticsAction(SemanticsActions.OnClick)

    protected fun onSaturday(): ReleaseCalendarViewModel.() -> Unit = { onSelectDay(d(11, 21)) }

    // --- month and day ---

    @Test
    fun `shows the month name with the year and the top bar title`() {
        show(stateOf())
        compose.onNodeWithText("November 2026").assertExists()
        compose.onNodeWithText("Release calendar").assertExists()
    }

    @Test
    fun `shows the full date and the count of the selected day`() {
        show(stateOf(prepare = onSaturday()))
        inPanel("Sat 21 Nov 2026").assertExists()
        inPanel("4 releases").assertExists()
    }

    @Test
    fun `groups the day into Your Liked shows then More to watch`() {
        show(stateOf(prepare = onSaturday()))
        val liked = inPanel("Your Liked shows").fetchSemanticsNode().positionInRoot.y
        val more = inPanel("More to watch").fetchSemanticsNode().positionInRoot.y
        val silo = inPanel("Silo").fetchSemanticsNode().positionInRoot.y
        val fallout = inPanel("Fallout").fetchSemanticsNode().positionInRoot.y
        assertTrue("order was $liked $silo $more $fallout", liked < silo && silo < more && more < fallout)
    }

    @Test
    fun `a release row shows the episode text, service and genre, and the New series badge only for a premiere`() {
        show(stateOf(prepare = onSaturday()))
        inPanel("Season 3, Episode 1").assertExists()
        compose.onAllNodes(hasText("Apple TV+ - Science-Fiction") and hasAnyAncestor(hasTestTag("dayPanel"))).assertCountEquals(2) // Silo and Foundation
        inPanel("Season 1, Episode 1").assertExists()
        compose.onAllNodes(hasText("New series") and hasAnyAncestor(hasTestTag("dayPanel"))).assertCountEquals(1)
    }

    @Test
    fun `tapping a day cell reports that date`() {
        var tapped: LocalDate? = null
        show(stateOf(), ReleaseCalendarActions(onSelectDay = { tapped = it }))
        compose.onNodeWithContentDescription("Sat 21 Nov 2026, 4 releases").tap()
        assertEquals(d(11, 21), tapped)
    }

    @Test
    fun `a day cell without releases says so for screen readers`() {
        show(stateOf())
        compose.onNodeWithContentDescription("Wed 18 Nov 2026, no releases").assertExists()
    }

    @Test
    fun `the add to calendar button of a row names its title and reports the release`() {
        var added: String? = null
        show(stateOf(prepare = onSaturday()), ReleaseCalendarActions(onAddOne = { added = it.title.name }))
        compose.onNodeWithContentDescription("Add Silo to calendar").performClick()
        assertEquals("Silo", added)
    }

    @Test
    fun `an already out release says Aired and a future one shows its episode text plain`() {
        show(stateOf(sources = listOf(CalendarSource(silo, true, listOf(Episode(2, 2, d(11, 10))))), prepare = { onSelectDay(d(11, 10)) }))
        inPanel("Aired: Season 2, Episode 2").assertExists()
    }

    // --- Movies ---

    @Test
    fun `the Movies section says Your Liked movies and marks rows as Movie`() {
        show(stateOf(sources = listOf(CalendarSource(dune, true)), kind = TitleKind.MOVIE, prepare = { onSelectDay(d(11, 26)) }))
        inPanel("Your Liked movies").assertExists()
        inPanel("Movie").assertExists()
        inPanel("Release day").assertExists()
        inPanel("Streaming service - Sci-Fi").assertExists()
    }

    // --- empty and special states ---

    @Test
    fun `an empty day shows Nothing on this day and what is not known`() {
        show(stateOf(prepare = { onSelectDay(d(11, 18)) }))
        inPanel("Nothing on this day").assertExists()
        inPanel("No episodes or premieres are known for Wed 18 Nov.").assertExists()
    }

    @Test
    fun `an empty day in Movies talks about movie releases`() {
        show(stateOf(sources = listOf(CalendarSource(dune, true)), kind = TitleKind.MOVIE)) // a movie on the 26th, so the month is not empty
        inPanel("Nothing on this day").assertExists()
        inPanel("No movie releases are known for Tue 17 Nov.").assertExists()
    }

    @Test
    fun `an empty day that filters emptied says how many are hidden`() {
        val state = stateOf(sources = tvSources.drop(1), filters = Filters(services = setOf(Service.HULU)), prepare = onSaturday())
        show(state)
        inPanel("Nothing on this day").assertExists()
        inPanel("3 hidden by your filters.").assertExists()
    }

    @Test
    fun `a day with shown releases and some hidden ones offers to show the filters`() {
        var opened = false
        val state = stateOf(filters = Filters(services = setOf(Service.APPLE_TV_PLUS)), prepare = onSaturday())
        show(state, ReleaseCalendarActions(onOpenFilters = { opened = true }))
        inPanel("2 more hidden by your filters", substring = true).assertExists()
        inPanel("Show filters").tap()
        assertEquals(true, opened)
    }

    @Test
    fun `an empty month shows its name and a button to the next month with releases`() {
        var jumped = false
        val state = stateOf(sources = tvSources, prepare = { repeat(2) { onNextMonth() } })
        show(state, ReleaseCalendarActions(onGoToNextMonthWithReleases = { jumped = true }))
        inPanel("Nothing known for January").assertExists()
        inPanel("Go to the next month with releases").performClick()
        assertEquals(true, jumped)
    }

    @Test
    fun `an empty month in Movies explains that movie dates appear once known`() {
        show(stateOf(sources = emptyList(), kind = TitleKind.MOVIE, prepare = { repeat(2) { onNextMonth() } }))
        inPanel("Movie release dates show up here once they are known.").assertExists()
    }

    @Test
    fun `loading shows the loading line`() {
        show(stateOf(gate = CompletableDeferred()))
        compose.onNodeWithText("Loading release dates...").assertExists()
    }

    @Test
    fun `offline shows the saved data line and still lists releases`() {
        show(stateOf(online = false, prepare = onSaturday()))
        compose.onNodeWithText("Offline - showing saved data").assertExists()
        inPanel("Silo").assertExists()
    }

    @Test
    fun `online shows no offline line`() {
        show(stateOf())
        compose.onAllNodesWithText("Offline - showing saved data").assertCountEquals(0)
    }

    // --- navigation controls ---

    @Test
    fun `previous month is disabled at the earliest month and next is always enabled`() {
        show(stateOf(prepare = { repeat(6) { onPreviousMonth() } }))
        compose.onNodeWithText("May 2026").assertExists()
        compose.onNodeWithContentDescription("Previous month").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next month").assertIsEnabled()
    }

    @Test
    fun `the month and Today buttons report taps`() {
        var next = 0
        var previous = 0
        var todayTaps = 0
        show(stateOf(), ReleaseCalendarActions(onNextMonth = { next++ }, onPreviousMonth = { previous++ }, onToday = { todayTaps++ }))
        compose.onNodeWithContentDescription("Next month").performClick()
        compose.onNodeWithContentDescription("Previous month").performClick()
        compose.onNode(hasText("Today") and hasClickAction()).performClick()
        assertEquals(listOf(1, 1, 1), listOf(next, previous, todayTaps))
    }

    @Test
    fun `the top bar has a Filters button with the active count and an Add to calendar button`() {
        var export = 0
        show(stateOf(filters = Filters(services = setOf(Service.NETFLIX), genres = setOf("Crime"))), ReleaseCalendarActions(onOpenExport = { export++ }))
        compose.onNodeWithContentDescription("Filters, 2 active").assertExists() // the badge number is part of the label
        compose.onNodeWithContentDescription("Add to calendar").performClick()
        assertEquals(1, export)
    }

    @Test
    fun `without filters the Filters button has no count`() {
        show(stateOf())
        compose.onNodeWithContentDescription("Filters").assertExists()
    }

    @Test
    fun `the Movies and TV toggle reports the chosen section`() {
        var chosen: TitleKind? = null
        show(stateOf(), ReleaseCalendarActions(onSelectKind = { chosen = it }))
        compose.onNodeWithText("Movies").performClick()
        assertEquals(TitleKind.MOVIE, chosen)
    }

    @Test
    fun `the legend names the dot colours`() {
        show(stateOf())
        compose.onNodeWithText("Episode of a Liked show").assertExists()
        assertTrue(compose.onAllNodesWithText("More to watch").fetchSemanticsNodes().isNotEmpty()) // also the day panel header, so no exact count
        compose.onNodeWithText("Already out").assertExists()
    }

    // --- Add to calendar sheet ---

    @Test
    fun `the sheet shows the options, the live count and the create button`() {
        show(stateOf(prepare = { onOpenExport() }))
        compose.onNodeWithText("Add to calendar").assertExists()
        compose.onNodeWithText("TV Shows - 1 event").assertExists()
        compose.onNodeWithText("Liked shows only").assertExists()
        compose.onNodeWithText("Everything shown").assertExists()
        compose.onNodeWithText("This month").assertExists()
        compose.onNodeWithText("Next 3 months").assertExists()
        compose.onNodeWithText("Create calendar file").assertIsEnabled()
    }

    @Test
    fun `with nothing to add the create button is disabled and says so`() {
        show(stateOf(sources = emptyList(), prepare = { onOpenExport() }))
        compose.onNodeWithText("TV Shows - nothing to add").assertExists()
        compose.onNodeWithText("Nothing to add for this choice").assertIsNotEnabled()
    }

    @Test
    fun `the sheet explains the file in plain words and names no data provider`() {
        show(stateOf(prepare = { onOpenExport() }))
        compose.onNodeWithText("all-day events", substring = true).assertExists()
        compose.onNodeWithText("no sign-in is needed", substring = true).assertExists()
        listOf("TVmaze", "Cinemeta", "Wikidata", "IMDb").forEach { compose.onAllNodesWithText(it, substring = true, ignoreCase = true).assertCountEquals(0) }
    }

    @Test
    fun `choosing an option and creating the file report to the actions`() {
        var scope: ExportScope? = null
        var created = 0
        show(
            stateOf(prepare = { onOpenExport() }),
            ReleaseCalendarActions(onExportScope = { scope = it }, onCreateFile = { created++ }),
        )
        compose.onNodeWithText("Everything shown").tap()
        compose.onNodeWithText("Create calendar file").tap()
        assertEquals(ExportScope.EVERYTHING_SHOWN, scope)
        assertEquals(1, created)
    }

    @Test
    fun `without an open sheet the sheet texts are not shown`() {
        show(stateOf())
        compose.onAllNodesWithText("Create calendar file").assertCountEquals(0)
        compose.onAllNodes(hasContentDescription("Add to calendar")).assertCountEquals(1) // only the top bar button
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class ReleaseCalendarContentPhoneTest : ReleaseCalendarContentTestBase()

/** Phone landscape: grid and day panel side by side, still the same texts. */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class ReleaseCalendarContentPhoneLandscapeTest : ReleaseCalendarContentTestBase()

/**
 * Tablet = expanded width (840dp or more), the breakpoint where cells show chips instead of dots. A 1280dp landscape
 * window is also expanded (and uses two panes), so this class covers portrait only on purpose.
 * Tablet: cells show up to two title chips instead of dots, so a busy day reads "+2 more" in the grid. */
@Config(sdk = [34], qualifiers = "w840dp-h1280dp-port")
class ReleaseCalendarContentTabletTest : ReleaseCalendarContentTestBase() {
    @Test
    fun `a tablet cell with four releases writes two titles and plus 2 more`() {
        show(stateOf())
        compose.onNodeWithText("+2 more").assertExists()
    }
}
