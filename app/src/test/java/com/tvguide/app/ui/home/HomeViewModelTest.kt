package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.model.UpcomingEpisode
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeTitleScanner
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryFavouritesStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/**
 * Ownership: the 24h / Wi-Fi skip rule lives in `ScanTitles` (tested there). The ViewModel asks for a scan
 * on every section or filter change and only displays the outcome. Section and filters come from the
 * preferences store (DataStore), never from SavedStateHandle; only search text and panel state are in
 * SavedStateHandle. The movie section has no service filter, so services are never applied to movies.
 * Carousel caps (12) live in HomeUiState (`...Preview`); "See all" uses the full lists.
 *
 * ViewModel tests use the real favourites repository, filters and selectors with fakes at the edges
 * (scanner, preference storage, episode source). The scanner returns all saved titles of a section,
 * like the real one, so the ViewModel must do the filtering itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val today = LocalDate.of(2026, 11, 5)

    private val got = title("tv1", "Game of Thrones", service = Service.HBO, genres = listOf("Drama", "Fantasy"), rating = 8.9)
    private val stranger = title("tv2", "Stranger Things", service = Service.NETFLIX, genres = listOf("Drama", "Horror", "Sci-Fi"), rating = 8.4)
    private val silo = title("tv3", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi", "Mystery"), rating = 8.0)
    private val severance = title("tv4", "Severance", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi", "Mystery"), rating = 7.7)
    private val bear = title("tv5", "The Bear", service = Service.HULU, genres = listOf("Drama", "Comedy"), rating = 7.4)
    private val abbott = title("tv6", "Abbott Elementary", service = Service.HULU, genres = listOf("Comedy"), rating = 6.3)
    private val tvCatalog = listOf(abbott, severance, got, bear, silo, stranger) // deliberately unsorted

    private val coraline = title("tt1", "Coraline", kind = TitleKind.MOVIE, genres = listOf("Animation", "Drama"), rating = 7.5)
    private val weapons = title("tt2", "Weapons", kind = TitleKind.MOVIE, genres = listOf("Horror", "Mystery"), rating = 8.5)
    private val pastLives = title("tt3", "Past Lives", kind = TitleKind.MOVIE, genres = listOf("Drama", "Romance"), rating = 7.0)
    private val movieCatalog = listOf(coraline, weapons, pastLives) // source order = popularity order

    private fun catalogFor(kind: TitleKind) = if (kind == TitleKind.TV) tvCatalog else movieCatalog

    private val favouritesRepository = FavouritesRepository(InMemoryFavouritesStore(), clock)

    private fun fresh(titles: List<Title>) = ScanOutcome(titles, ScanStatus.Fresh)

    private fun defaultScanner(onScan: suspend (TitleKind, Filters) -> ScanOutcome = { kind, _ -> fresh(catalogFor(kind)) }) =
        FakeTitleScanner(onScan)

    private fun TestScope.start(
        scanner: FakeTitleScanner = defaultScanner(),
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        episodes: FakeEpisodeSource = FakeEpisodeSource(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): HomeViewModel {
        val viewModel = HomeViewModel(preferences, favouritesRepository, scanner, episodes, clock, savedState)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun HomeViewModel.state() = uiState.value

    /** Marks titles as favourites one second apart, so the last one is the newest. */
    private suspend fun favourite(vararg titles: Title) {
        titles.forEach {
            favouritesRepository.toggle(it)
            clock.advance(java.time.Duration.ofSeconds(1))
        }
    }

    /** 15 Drama shows "t01".."t15" with falling ratings, plus a low-rated seed show. */
    private val manyShows = (1..15).map {
        title("m$it", "t%02d".format(it), genres = listOf("Drama"), rating = 9.0 - it * 0.1)
    }
    private val seed = title("seed", "Seed", genres = listOf("Drama"), rating = 1.0)

    private fun names(titles: List<Title>) = titles.map { it.name }

    // ---- scanning -------------------------------------------------------------------------------

    @Test
    fun `opening the app scans the saved section with the saved filters once`() = runTest {
        val saved = Filters(genres = setOf("Horror"))
        val scanner = defaultScanner()
        start(scanner, FakeUserPreferencesStore(UserPreferences(TitleKind.MOVIE, saved)))
        assertEquals(listOf(TitleKind.MOVIE to saved), scanner.calls)
    }

    @Test
    fun `skeletons are shown while the scan runs and removed when it ends`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(defaultScanner { kind, _ -> gate.await(); fresh(catalogFor(kind)) })
        assertTrue(viewModel.state().isScanning)
        assertTrue(viewModel.state().top.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(viewModel.state().isScanning)
        assertEquals(6, viewModel.state().top.size)
    }

    @Test
    fun `switching section scans that section and remembers the choice`() = runTest {
        val scanner = defaultScanner()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(scanner, preferences)

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(listOf(TitleKind.TV to Filters.NONE, TitleKind.MOVIE to Filters.NONE), scanner.calls)
        assertEquals(TitleKind.MOVIE, preferences.current.kind)
        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
    }

    @Test
    fun `after switching section the old section is not shown while the new scan runs`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(defaultScanner { kind, _ ->
            if (kind == TitleKind.MOVIE) gate.await()
            fresh(catalogFor(kind))
        })

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertTrue(viewModel.state().isScanning)
        assertTrue(viewModel.state().top.isEmpty())
        assertTrue(viewModel.state().hero.isEmpty())
    }

    @Test
    fun `changing a filter saves it and scans with it`() = runTest {
        val scanner = defaultScanner()
        val preferences = FakeUserPreferencesStore()
        val viewModel = start(scanner, preferences)

        viewModel.toggleService(Service.NETFLIX)
        advanceUntilIdle()

        val expected = Filters(services = setOf(Service.NETFLIX))
        assertEquals(expected, preferences.current.filters)
        assertEquals(expected, viewModel.state().filters)
        assertEquals(TitleKind.TV to expected, scanner.calls.last())
        assertEquals(2, scanner.calls.size)
    }

    @Test
    fun `clearing filters saves the empty selection and scans again`() = runTest {
        val scanner = defaultScanner()
        val preferences = FakeUserPreferencesStore(UserPreferences(filters = Filters(setOf(Service.HULU), setOf("Comedy"))))
        val viewModel = start(scanner, preferences)

        viewModel.clearFilters()
        advanceUntilIdle()

        assertEquals(Filters.NONE, preferences.current.filters)
        assertEquals(TitleKind.TV to Filters.NONE, scanner.calls.last())
    }

    @Test
    fun `search favourites and panel changes never trigger a scan`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)

        viewModel.setSearchQuery("silo")
        viewModel.toggleFiltersPanel()
        viewModel.toggleFavourite(silo)
        viewModel.undoLastFavouriteChange()
        advanceUntilIdle()

        assertEquals(1, scanner.calls.size)
    }

    @Test
    fun `when scans overlap the result for the latest filters wins`() = runTest {
        val staleGate = CompletableDeferred<Unit>()
        val staleTitle = title("old", "Stale", service = Service.NETFLIX)
        val freshTitle = title("new", "Fresh", service = Service.NETFLIX)
        val viewModel = start(defaultScanner { _, filters ->
            if (filters.services.isEmpty()) {
                staleGate.await()
                fresh(listOf(staleTitle))
            } else {
                fresh(listOf(freshTitle))
            }
        })

        viewModel.toggleService(Service.NETFLIX)
        advanceUntilIdle()
        staleGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("Fresh"), names(viewModel.state().top))
        assertFalse(viewModel.state().isScanning)
    }

    // ---- scan results ---------------------------------------------------------------------------

    @Test
    fun `tv top list is sorted by rating`() = runTest {
        val viewModel = start()
        assertEquals(
            listOf("Game of Thrones", "Stranger Things", "Silo", "Severance", "The Bear", "Abbott Elementary"),
            names(viewModel.state().top),
        )
    }

    @Test
    fun `tv top list ranks by popularity first then rating and leaves out ended shows`() = runTest {
        val hit = title("p1", "Hit", popularity = 99, rating = 5.0)
        val solid = title("p2", "Solid", popularity = 60, rating = 9.0)
        val ended = title("p3", "Over", popularity = 100, rating = 9.9, isEnded = true)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(solid, ended, hit)) })
        assertEquals(listOf("Hit", "Solid"), names(viewModel.state().top))
        assertEquals(listOf("Hit", "Solid"), names(viewModel.state().hero.map { it.title }))
    }

    @Test
    fun `shows that have not premiered yet are left out of top hero and suggested`() = runTest {
        favourite(severance)
        val future = title("u1", "Soon", genres = listOf("Drama"), popularity = 100, premiered = "2027-01-22")
        val undated = title("u2", "Undated", genres = listOf("Drama"), popularity = 99, premiered = null)
        val aired = title("u3", "Aired", genres = listOf("Drama"), popularity = 1)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(future, undated, aired, severance)) })
        val state = viewModel.state()
        assertEquals(listOf("Aired", "Severance"), names(state.top))
        assertEquals(listOf("Aired"), names(state.suggested.map { it.title }))
        assertTrue(state.hero.none { it.title.id == "u1" || it.title.id == "u2" })
    }

    @Test
    fun `search finds ended and unaired shows that top hero and suggested hide`() = runTest {
        favourite(severance)
        val ended = title("s1", "Found Ended", genres = listOf("Drama"), popularity = 100, isEnded = true)
        val soon = title("s2", "Found Soon", genres = listOf("Drama"), popularity = 99, premiered = "2027-01-22")
        val undated = title("s3", "Found Undated", genres = listOf("Drama"), premiered = null)
        val aired = title("s4", "Found Aired", genres = listOf("Drama"), popularity = 1)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(ended, soon, undated, aired, severance)) })

        viewModel.setSearchQuery("found")
        advanceUntilIdle()

        val state = viewModel.state()
        assertEquals(
            listOf("Found Ended", "Found Soon", "Found Aired", "Found Undated"), // top order, nothing hidden
            names(state.searchResults.orEmpty()),
        )
        assertEquals(listOf("Found Aired", "Severance"), names(state.top))
        assertEquals(listOf("Found Aired"), names(state.suggested.map { it.title }))
        assertTrue(state.hero.all { it.title.id in setOf("s4", "tv4") })
    }

    @Test
    fun `search still obeys the filters for ended shows`() = runTest {
        val ended = title("s1", "Found Ended", service = Service.HULU, isEnded = true)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(ended)) })
        viewModel.toggleService(Service.NETFLIX)
        viewModel.setSearchQuery("found")
        advanceUntilIdle()
        assertEquals(emptyList<Title>(), viewModel.state().searchResults)
    }

    @Test
    fun `ended shows are not suggested either`() = runTest {
        favourite(severance)
        val ended = title("p3", "Over", genres = listOf("Drama"), isEnded = true)
        val running = title("p4", "Going", genres = listOf("Drama"))
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(ended, running, severance)) })
        assertEquals(listOf("Going"), names(viewModel.state().suggested.map { it.title }))
    }

    @Test
    fun `movie top list keeps the source order`() = runTest {
        val viewModel = start(preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertEquals(listOf("Coraline", "Weapons", "Past Lives"), names(viewModel.state().top))
    }

    @Test
    fun `offline data is shown with the offline indicator`() = runTest {
        val viewModel = start(defaultScanner { kind, _ ->
            ScanOutcome(catalogFor(kind), ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI))
        })
        val state = viewModel.state()
        assertTrue(state.isOffline)
        assertFalse(state.isScanning)
        assertEquals(6, state.top.size)
    }

    @Test
    fun `recent saved data shows no offline indicator`() = runTest {
        val viewModel = start(defaultScanner { kind, _ ->
            ScanOutcome(catalogFor(kind), ScanStatus.UsedSavedData(SavedDataReason.SCANNED_RECENTLY))
        })
        assertFalse(viewModel.state().isOffline)
        assertEquals(SavedDataReason.SCANNED_RECENTLY, viewModel.state().savedDataReason)
    }

    @Test
    fun `fresh data has no saved data reason`() = runTest {
        val state = start().state()
        assertEquals(6, state.top.size)
        assertNull(state.savedDataReason)
    }

    @Test
    fun `failed scan with nothing saved gives empty rows and no crash`() = runTest {
        val viewModel = start(defaultScanner { _, _ ->
            ScanOutcome(emptyList(), ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED))
        })
        val state = viewModel.state()
        assertFalse(state.isScanning)
        assertTrue(state.top.isEmpty())
        assertTrue(state.hero.isEmpty())
        assertTrue(state.suggested.isEmpty())
        assertEquals(SavedDataReason.SCAN_FAILED, state.savedDataReason)
    }

    @Test
    fun `a scanner that throws is handled like a failed scan`() = runTest {
        val viewModel = start(defaultScanner { _, _ -> throw IOException("boom") })
        assertFalse(viewModel.state().isScanning)
        assertEquals(SavedDataReason.SCAN_FAILED, viewModel.state().savedDataReason)
    }

    // ---- filters applied to the right rows ------------------------------------------------------

    @Test
    fun `filters limit hero suggested and top`() = runTest {
        favouritesRepository.toggle(severance)
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        advanceUntilIdle()

        val state = viewModel.state()
        assertEquals(listOf("The Bear", "Abbott Elementary"), names(state.top))
        assertEquals(listOf("The Bear", "Abbott Elementary"), names(state.hero.map { it.title }))
        // Suggested candidates must be Hulu too: The Bear shares Drama with Severance, Abbott shares nothing.
        assertEquals(listOf("The Bear"), names(state.suggested.map { it.title }))
    }

    @Test
    fun `favourites ignore the filters`() = runTest {
        favouritesRepository.toggle(severance) // Apple TV+
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        advanceUntilIdle()

        assertEquals(listOf("Severance"), names(viewModel.state().favourites.map { it.title }))
    }

    @Test
    fun `genre and service filters combine`() = runTest {
        val viewModel = start()
        viewModel.toggleService(Service.APPLE_TV_PLUS)
        viewModel.toggleGenre("Mystery")
        advanceUntilIdle()
        assertEquals(listOf("Silo", "Severance"), names(viewModel.state().top))

        viewModel.toggleGenre("Mystery")
        viewModel.toggleGenre("Horror")
        advanceUntilIdle()
        assertTrue("Apple TV+ has no Horror", viewModel.state().top.isEmpty())
    }

    // ---- carousel caps -------------------------------------------------------------------------

    @Test
    fun `top row is capped at 12 in displayed order while see all keeps everything`() = runTest {
        val viewModel = start(defaultScanner { _, _ -> fresh(manyShows + seed) })
        val state = viewModel.state()
        assertEquals(16, state.top.size)
        assertEquals((1..12).map { "t%02d".format(it) }, names(state.topPreview))
    }

    @Test
    fun `suggested row is capped at 12 in displayed order while see all keeps everything`() = runTest {
        favourite(seed)
        val viewModel = start(defaultScanner { _, _ -> fresh(manyShows + seed) })
        val state = viewModel.state()
        assertEquals(15, state.suggested.size)
        assertEquals((1..12).map { "t%02d".format(it) }, names(state.suggestedPreview.map { it.title }))
    }

    @Test
    fun `favourites row is capped at 12 newest first while my list keeps everything`() = runTest {
        favourite(*manyShows.toTypedArray())
        val viewModel = start()
        val state = viewModel.state()
        assertEquals(15, state.favourites.size)
        assertEquals((15 downTo 4).map { "t%02d".format(it) }, names(state.favouritesPreview.map { it.title }))
    }

    // ---- movies have no service filter -----------------------------------------------------------

    @Test
    fun `a saved tv service filter does not empty the movie rows`() = runTest {
        favourite(coraline)
        val saved = UserPreferences(TitleKind.MOVIE, Filters(services = setOf(Service.NETFLIX)))
        val scanner = defaultScanner()
        val viewModel = start(scanner, FakeUserPreferencesStore(saved))

        val state = viewModel.state()

        assertEquals(listOf("Coraline", "Weapons", "Past Lives"), names(state.top))
        assertEquals(listOf("Coraline", "Weapons", "Past Lives"), names(state.hero.map { it.title }))
        assertEquals(listOf("Past Lives"), names(state.suggested.map { it.title }))
        assertEquals("movies are scanned without services", listOf(TitleKind.MOVIE to Filters.NONE), scanner.calls)
    }

    @Test
    fun `a genre filter still applies to movies when a service is also saved`() = runTest {
        val saved = UserPreferences(TitleKind.MOVIE, Filters(setOf(Service.NETFLIX), setOf("Horror")))
        val viewModel = start(preferences = FakeUserPreferencesStore(saved))
        assertEquals(listOf("Weapons"), names(viewModel.state().top))
    }

    @Test
    fun `the saved service filter applies again when switching back to tv`() = runTest {
        val saved = UserPreferences(TitleKind.MOVIE, Filters(services = setOf(Service.NETFLIX)))
        val viewModel = start(preferences = FakeUserPreferencesStore(saved))

        viewModel.selectKind(TitleKind.TV)
        advanceUntilIdle()

        assertEquals(listOf("Stranger Things"), names(viewModel.state().top))
    }

    // ---- favourites survive empty or failed scans -------------------------------------------------

    @Test
    fun `favourites with episode info still show when the scan failed with an empty list`() = runTest {
        favourite(silo)
        val episodes = FakeEpisodeSource(mapOf("tv3" to listOf(Episode(3, 7, today.plusDays(9)))))
        val viewModel = start(
            defaultScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED)) },
            episodes = episodes,
        )
        val item = viewModel.state().favourites.single()
        assertEquals("Silo", item.title.name)
        assertEquals(EpisodeRef(3, 7), item.episodeInfo.upcoming?.ref)
        assertTrue(viewModel.state().top.isEmpty())
    }

    @Test
    fun `favourites with episode info still show when offline with an empty list`() = runTest {
        favourite(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = start(
            defaultScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI)) },
            episodes = episodes,
        )
        assertTrue(viewModel.state().isOffline)
        assertEquals(EpisodeRef(3, 4), viewModel.state().favourites.single().episodeInfo.newEpisode)
    }

    @Test
    fun `favourites still show when the filters match nothing`() = runTest {
        favourite(silo)
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        viewModel.toggleGenre("Horror")
        advanceUntilIdle()

        assertTrue(viewModel.state().top.isEmpty())
        assertEquals(listOf("Silo"), names(viewModel.state().favourites.map { it.title }))
    }

    // ---- suggestions & hero ---------------------------------------------------------------------

    @Test
    fun `suggestions come from the favourites and explain why`() = runTest {
        favouritesRepository.toggle(severance)
        val viewModel = start()

        val suggested = viewModel.state().suggested

        assertEquals("Silo", suggested.first().title.name)
        assertEquals(severance, suggested.first().becauseOf)
        assertFalse("favourites are not suggested", suggested.any { it.title.id == severance.id })
        assertFalse("Abbott shares no genre with Severance", suggested.any { it.title.id == abbott.id })
    }

    @Test
    fun `no favourites means no suggestions`() = runTest {
        val state = start().state()
        assertEquals("rows are loaded", 6, state.top.size)
        assertTrue(state.suggested.isEmpty())
    }

    @Test
    fun `hero starts with a favourite that has a new episode`() = runTest {
        favouritesRepository.toggle(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = start(episodes = episodes)

        val hero = viewModel.state().hero

        assertEquals(listOf("Severance", "Game of Thrones", "Stranger Things"), names(hero.map { it.title }))
        assertEquals(EpisodeRef(3, 4), hero.first().newEpisode)
        assertNull(hero[1].newEpisode)
    }

    @Test
    fun `several favourites with new episodes lead the hero newest favourite first`() = runTest {
        favourite(severance, silo) // list is Silo, Severance
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(1))),
                "tv3" to listOf(Episode(2, 2, today.minusDays(2))),
            ),
        )
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Silo", "Severance", "Game of Thrones"), names(hero.map { it.title }))
        assertEquals(EpisodeRef(2, 2), hero[0].newEpisode)
        assertEquals(EpisodeRef(3, 4), hero[1].newEpisode)
        assertNull(hero[2].newEpisode)
    }

    @Test
    fun `hero is capped at three even with four favourites with new episodes`() = runTest {
        favourite(severance, silo, bear, stranger) // list is Stranger, Bear, Silo, Severance
        val newEp = listOf(Episode(1, 1, today.minusDays(1)))
        val episodes = FakeEpisodeSource(mapOf("tv4" to newEp, "tv3" to newEp, "tv5" to newEp, "tv2" to newEp))
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Stranger Things", "The Bear", "Silo"), names(hero.map { it.title }))
    }

    @Test
    fun `a favourite whose episode lookup failed is not promoted to the hero`() = runTest {
        favourite(severance, silo)
        val episodes = FakeEpisodeSource(
            episodesById = mapOf("tv3" to listOf(Episode(1, 1, today.minusDays(1)))),
            failingIds = setOf("tv4"),
        )
        val hero = start(episodes = episodes).state().hero
        assertEquals("Silo", hero.first().title.name)
        assertEquals(EpisodeRef(1, 1), hero.first().newEpisode)
        assertTrue("Severance has no known new episode", hero.drop(1).all { it.newEpisode == null })
    }

    @Test
    fun `a recent but not new favourite episode does not promote the hero`() = runTest {
        favourite(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(10)))))
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Game of Thrones", "Stranger Things", "Silo"), names(hero.map { it.title }))
    }

    @Test
    fun `movie favourites never produce new episode slides`() = runTest {
        favourite(coraline)
        val episodes = FakeEpisodeSource(mapOf("tt1" to listOf(Episode(1, 1, today))))
        val viewModel = start(episodes = episodes, preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertTrue(viewModel.state().hero.all { it.newEpisode == null })
        assertEquals(EpisodeInfo.NONE, viewModel.state().favourites.single().episodeInfo)
    }

    @Test
    fun `hero without new episodes shows the three best titles`() = runTest {
        val viewModel = start()
        assertEquals(listOf("Game of Thrones", "Stranger Things", "Silo"), names(viewModel.state().hero.map { it.title }))
    }

    // ---- favourites -----------------------------------------------------------------------------

    @Test
    fun `toggling a title adds it to favourites and offers undo`() = runTest {
        val viewModel = start()

        viewModel.toggleFavourite(silo)
        advanceUntilIdle()

        assertEquals(listOf("Silo"), names(viewModel.state().favourites.map { it.title }))
        val change = viewModel.state().lastFavouriteChange
        assertEquals(silo, change?.title)
        assertEquals(true, change?.added)
    }

    @Test
    fun `undo reverses an addition and clears the message`() = runTest {
        val viewModel = start()
        viewModel.toggleFavourite(silo)
        advanceUntilIdle()

        viewModel.undoLastFavouriteChange()
        advanceUntilIdle()

        assertTrue(viewModel.state().favourites.isEmpty())
        assertNull(viewModel.state().lastFavouriteChange)
    }

    @Test
    fun `removing a favourite can be undone`() = runTest {
        favouritesRepository.toggle(silo)
        val viewModel = start()

        viewModel.toggleFavourite(silo)
        advanceUntilIdle()
        assertTrue(viewModel.state().favourites.isEmpty())
        assertEquals(false, viewModel.state().lastFavouriteChange?.added)

        viewModel.undoLastFavouriteChange()
        advanceUntilIdle()
        assertEquals(listOf("Silo"), names(viewModel.state().favourites.map { it.title }))
    }

    @Test
    fun `dismissing the message keeps the change`() = runTest {
        val viewModel = start()
        viewModel.toggleFavourite(silo)
        advanceUntilIdle()

        viewModel.dismissFavouriteMessage()
        advanceUntilIdle()

        assertNull(viewModel.state().lastFavouriteChange)
        assertEquals(1, viewModel.state().favourites.size)
    }

    @Test
    fun `undo with nothing to undo does nothing`() = runTest {
        favouritesRepository.toggle(silo)
        val viewModel = start()
        viewModel.undoLastFavouriteChange()
        advanceUntilIdle()
        assertEquals(1, viewModel.state().favourites.size)
    }

    @Test
    fun `each section shows only its own favourites`() = runTest {
        favouritesRepository.toggle(silo)
        favouritesRepository.toggle(coraline)
        val viewModel = start()
        assertEquals(listOf("Silo"), names(viewModel.state().favourites.map { it.title }))

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(listOf("Coraline"), names(viewModel.state().favourites.map { it.title }))
    }

    @Test
    fun `favourites carry their new and upcoming episode info`() = runTest {
        favouritesRepository.toggle(severance)
        favouritesRepository.toggle(silo)
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(2))),
                "tv3" to listOf(Episode(3, 7, today.plusDays(9))),
            ),
        )
        val viewModel = start(episodes = episodes)

        val byName = viewModel.state().favourites.associate { it.title.name to it.episodeInfo }

        assertEquals(EpisodeInfo(EpisodeRef(3, 4), null), byName["Severance"])
        assertEquals(EpisodeInfo(null, UpcomingEpisode(EpisodeRef(3, 7), today.plusDays(9))), byName["Silo"])
    }

    @Test
    fun `an episode lookup failure only affects that favourite`() = runTest {
        favouritesRepository.toggle(severance)
        favouritesRepository.toggle(silo)
        val episodes = FakeEpisodeSource(
            episodesById = mapOf("tv3" to listOf(Episode(3, 7, today.plusDays(9)))),
            failingIds = setOf("tv4"),
        )
        val viewModel = start(episodes = episodes)

        val byName = viewModel.state().favourites.associate { it.title.name to it.episodeInfo }

        assertEquals(EpisodeInfo.NONE, byName["Severance"])
        assertEquals(EpisodeRef(3, 7), byName["Silo"]?.upcoming?.ref)
    }

    @Test
    fun `movie favourites have no episode info`() = runTest {
        favouritesRepository.toggle(coraline)
        val viewModel = start(preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertEquals(EpisodeInfo.NONE, viewModel.state().favourites.single().episodeInfo)
    }

    // ---- search ---------------------------------------------------------------------------------

    @Test
    fun `no search text means no search results`() = runTest {
        val state = start().state()
        assertEquals("rows are loaded", 6, state.top.size)
        assertNull(state.searchResults)
    }

    @Test
    fun `search finds titles by name ignoring case and surrounding spaces`() = runTest {
        val viewModel = start()
        viewModel.setSearchQuery("  SIL ")
        advanceUntilIdle()
        assertEquals(listOf("Silo"), names(viewModel.state().searchResults.orEmpty()))
    }

    @Test
    fun `blank search text counts as not searching`() = runTest {
        val viewModel = start()
        viewModel.setSearchQuery("   ")
        advanceUntilIdle()
        assertNull(viewModel.state().searchResults)
    }

    @Test
    fun `search with no match gives an empty list not null`() = runTest {
        val viewModel = start()
        viewModel.setSearchQuery("zzz")
        advanceUntilIdle()
        assertEquals(emptyList<Title>(), viewModel.state().searchResults)
    }

    @Test
    fun `search results obey the filters`() = runTest {
        val viewModel = start()
        viewModel.toggleService(Service.HULU)
        viewModel.setSearchQuery("a") // matches Severance (Apple) too, which the filter must hide
        advanceUntilIdle()
        assertEquals(listOf("The Bear", "Abbott Elementary"), names(viewModel.state().searchResults.orEmpty()))
    }

    @Test
    fun `clearing the search text brings the normal rows back`() = runTest {
        val viewModel = start()
        viewModel.setSearchQuery("silo")
        advanceUntilIdle()
        viewModel.setSearchQuery("")
        advanceUntilIdle()
        assertNull(viewModel.state().searchResults)
        assertEquals("", viewModel.state().searchQuery)
    }

    @Test
    fun `switching section clears the search`() = runTest {
        val viewModel = start()
        viewModel.setSearchQuery("silo")
        advanceUntilIdle()

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals("", viewModel.state().searchQuery)
        assertNull(viewModel.state().searchResults)
    }

    // ---- "Up to date" message and episode refresh ---------------------------------------------------

    @Test
    fun `a fresh scan asks the screen to show Up to date once`() = runTest {
        val viewModel = start()
        assertTrue(viewModel.state().showUpToDate)

        viewModel.consumeUpToDate()
        advanceUntilIdle()

        assertFalse(viewModel.state().showUpToDate)
    }

    @Test
    fun `saved data outcomes do not say Up to date`() = runTest {
        listOf(SavedDataReason.NOT_ON_WIFI, SavedDataReason.SCANNED_RECENTLY, SavedDataReason.SCAN_FAILED).forEach { reason ->
            val viewModel = start(defaultScanner { kind, _ -> ScanOutcome(catalogFor(kind), ScanStatus.UsedSavedData(reason)) })
            assertFalse(reason.name, viewModel.state().showUpToDate)
        }
    }

    @Test
    fun `no Up to date while the scan is still running`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(defaultScanner { kind, _ -> gate.await(); fresh(catalogFor(kind)) })
        assertFalse(viewModel.state().showUpToDate)
    }

    @Test
    fun `a new scan shows Up to date again`() = runTest {
        val viewModel = start()
        viewModel.consumeUpToDate()
        advanceUntilIdle()

        viewModel.toggleGenre("Drama") // filter change = new scan
        advanceUntilIdle()

        assertTrue(viewModel.state().showUpToDate)
    }

    @Test
    fun `episode info is looked up again after a scan`() = runTest {
        favourite(silo)
        var episodesNow = listOf(Episode(1, 1, today.minusDays(40))) // old: nothing to show
        val source = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title) = episodesNow
        }
        val viewModel = HomeViewModel(FakeUserPreferencesStore(), favouritesRepository, defaultScanner(), source, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertEquals(EpisodeInfo.NONE, viewModel.state().favourites.single().episodeInfo)

        episodesNow = listOf(Episode(1, 2, today.minusDays(1))) // a new episode appears
        viewModel.toggleGenre("Drama") // triggers a new scan
        advanceUntilIdle()

        assertEquals(EpisodeRef(1, 2), viewModel.state().favourites.single().episodeInfo.newEpisode)
    }

    @Test
    fun `episode info is looked up again on a new day`() = runTest {
        favourite(silo)
        val episodes = listOf(Episode(2, 5, today.plusDays(1))) // tomorrow: upcoming
        val source = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title) = episodes
        }
        val viewModel = HomeViewModel(FakeUserPreferencesStore(), favouritesRepository, defaultScanner(), source, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertNull(viewModel.state().favourites.single().episodeInfo.newEpisode)

        clock.advance(java.time.Duration.ofDays(1)) // the episode airs today now
        viewModel.toggleFiltersPanel() // any change that rebuilds the screen
        advanceUntilIdle()

        assertEquals(EpisodeRef(2, 5), viewModel.state().favourites.single().episodeInfo.newEpisode)
    }

    // ---- panel and state restore ----------------------------------------------------------------

    @Test
    fun `filter panel toggles open and closed`() = runTest {
        val viewModel = start()
        assertFalse(viewModel.state().filtersExpanded)
        viewModel.toggleFiltersPanel()
        advanceUntilIdle()
        assertTrue(viewModel.state().filtersExpanded)
        viewModel.toggleFiltersPanel()
        advanceUntilIdle()
        assertFalse(viewModel.state().filtersExpanded)
    }

    @Test
    fun `search text and open panel survive rotation`() = runTest {
        val savedState = SavedStateHandle()
        val first = start(savedState = savedState)
        first.setSearchQuery("silo")
        first.toggleFiltersPanel()
        advanceUntilIdle()

        // Rotation: the ViewModel is recreated with the same saved state.
        val second = start(savedState = savedState)

        assertEquals("silo", second.state().searchQuery)
        assertTrue(second.state().filtersExpanded)
        assertEquals(listOf("Silo"), names(second.state().searchResults.orEmpty()))
        assertEquals(setOf("search_query", "filters_expanded"), savedState.keys())
    }

    @Test
    fun `section and filters come from preferences and are not read from saved state`() = runTest {
        val prefs = UserPreferences(TitleKind.MOVIE, Filters(genres = setOf("Horror")))
        val savedState = SavedStateHandle(mapOf("kind" to "TV", "filters" to "Hulu")) // must be ignored
        val viewModel = start(preferences = FakeUserPreferencesStore(prefs), savedState = savedState)
        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
        assertEquals(prefs.filters, viewModel.state().filters)
    }

    @Test
    fun `saved filters and section are restored on a new start`() = runTest {
        val saved = UserPreferences(TitleKind.MOVIE, Filters(genres = setOf("Horror")))
        val viewModel = start(preferences = FakeUserPreferencesStore(saved))
        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
        assertEquals(saved.filters, viewModel.state().filters)
        assertEquals(listOf("Weapons"), names(viewModel.state().top))
    }
}
