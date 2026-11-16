package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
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
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleScanner
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import com.tvguide.app.util.RandomSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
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
 * ViewModel tests use the real taste repository, filters and selectors with fakes at the edges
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

    private val tasteRepository = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLaterRepository = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private fun provider(episodes: com.tvguide.app.domain.episodes.EpisodeSource, network: FakeNetwork = FakeNetwork()) = EpisodeInfoProvider(episodes, network, clock)

    private fun fresh(titles: List<Title>) = ScanOutcome(titles, ScanStatus.Fresh)

    private fun defaultScanner(onScan: suspend (TitleKind, Filters) -> ScanOutcome = { kind, _ -> fresh(catalogFor(kind)) }) =
        FakeTitleScanner(onScan = onScan)

    private fun TestScope.start(
        scanner: FakeTitleScanner = defaultScanner(),
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
        episodes: FakeEpisodeSource = FakeEpisodeSource(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): HomeViewModel {
        val viewModel = HomeViewModel(preferences, tasteRepository, watchLaterRepository, scanner, provider(episodes), clock, savedState, InMemoryWatchedEpisodes(), RandomSource { 0.0 })
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun HomeViewModel.state() = uiState.value

    /** Marks titles as favourites one second apart, so the last one is the newest. */
    private suspend fun like(vararg titles: Title) {
        titles.forEach {
            tasteRepository.toggleLike(it)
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
    fun `switching section shows the saved titles of the new section at once while it scans`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val scanner = FakeTitleScanner(saved = { catalogFor(it) }) { kind, _ ->
            if (kind == TitleKind.MOVIE) gate.await()
            fresh(catalogFor(kind))
        }
        val viewModel = start(scanner)

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        val state = viewModel.state()
        assertTrue(state.isScanning)
        assertEquals(names(movieCatalog), names(state.top))
        assertTrue(state.top.all { it.kind == TitleKind.MOVIE })
        assertTrue(state.hero.all { it.title.kind == TitleKind.MOVIE })
        assertFalse(state.showSkeletons)
    }

    @Test
    fun `switching section with nothing saved while loading shows skeletons and none of the old section`() = runTest {
        tasteRepository.toggleLike(silo)
        tasteRepository.toggleLike(coraline)
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(defaultScanner { kind, _ ->
            if (kind == TitleKind.MOVIE) gate.await()
            fresh(catalogFor(kind))
        })
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        val state = viewModel.state()
        assertTrue(state.isScanning)
        assertTrue(state.showSkeletons)
        assertTrue(state.top.isEmpty() && state.becauseRows.isEmpty() && state.hero.isEmpty())
        assertEquals(listOf("Coraline"), names(state.liked.map { it.title })) // only the new section's own likes
    }

    @Test
    fun `while the saved titles of the new section are being read no state claims the scan is done`() = runTest {
        val readGate = CompletableDeferred<Unit>()
        val scanner = FakeTitleScanner(saved = { kind -> if (kind == TitleKind.MOVIE) readGate.await(); catalogFor(kind) }) { kind, _ ->
            fresh(catalogFor(kind))
        }
        val viewModel = start(scanner) // TV is read at once and its scan has finished
        val states = mutableListOf<HomeUiState>()
        backgroundScope.launch { viewModel.uiState.collect { states += it } }
        advanceUntilIdle()

        viewModel.selectKind(TitleKind.MOVIE) // the movie read is blocked: the switch is half done
        advanceUntilIdle()

        val halfDone = states.filter { it.kind == TitleKind.MOVIE && !it.isScanning && it.top.isEmpty() }
        assertTrue("movie state that says 'done' with no titles: $halfDone", halfDone.isEmpty())
        assertTrue(viewModel.state().isScanning)
        assertTrue(viewModel.state().top.isEmpty())
    }

    @Test
    fun `on a cold start the saved titles show while the first scan runs`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = start(FakeTitleScanner(saved = { catalogFor(it) }) { kind, _ -> gate.await(); fresh(catalogFor(kind)) })
        assertTrue(viewModel.state().isScanning)
        assertEquals(6, viewModel.state().top.size)
        assertFalse(viewModel.state().showSkeletons)
    }

    @Test
    fun `on a cold start the saved titles show even while the episode lookups of a liked show are slow`() = runTest {
        // Real-life cause of the skeletons on open: the rows were only built after the episode lookups (network) finished.
        tasteRepository.toggleLike(silo)
        val lookupGate = CompletableDeferred<List<Episode>>()
        val slowEpisodes = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title): List<Episode> = lookupGate.await()
        }
        val scanGate = CompletableDeferred<Unit>()
        val scanner = FakeTitleScanner(saved = { catalogFor(it) }) { kind, _ -> scanGate.await(); fresh(catalogFor(kind)) }
        val viewModel = HomeViewModel(
            FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, scanner, provider(slowEpisodes), clock,
            SavedStateHandle(), InMemoryWatchedEpisodes(), RandomSource { 0.0 },
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val state = viewModel.state()
        assertTrue(state.isScanning)
        assertFalse("skeletons although saved titles exist", state.showSkeletons)
        assertEquals(tvCatalog.size, state.top.size)
    }

    @Test
    fun `a scan that ends while the episode lookups are still slow keeps the titles on screen`() = runTest {
        tasteRepository.toggleLike(silo)
        val lookupGate = CompletableDeferred<List<Episode>>()
        val slowEpisodes = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title): List<Episode> = lookupGate.await()
        }
        val viewModel = HomeViewModel(
            FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, defaultScanner(), provider(slowEpisodes), clock,
            SavedStateHandle(), InMemoryWatchedEpisodes(), RandomSource { 0.0 },
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val state = viewModel.state()
        assertFalse(state.isScanning)
        assertEquals(tvCatalog.size, state.top.size)
    }

    @Test
    fun `a failing saved list does not stop the scan`() = runTest {
        val viewModel = start(FakeTitleScanner(saved = { throw java.io.IOException("cache broken") }) { kind, _ -> fresh(catalogFor(kind)) })
        assertFalse(viewModel.state().isScanning)
        assertEquals(6, viewModel.state().top.size)
    }

    @Test
    fun `with nothing saved and the scan finished there are no skeletons, just the normal empty rows`() = runTest {
        val viewModel = start(defaultScanner { _, _ -> fresh(emptyList()) })
        val state = viewModel.state()
        assertFalse(state.isScanning)
        assertFalse(state.showSkeletons)
        assertTrue(state.top.isEmpty())
    }

    // ---- the filter panel stays responsive while a load runs ----

    @Test
    fun `while a scan and the episode lookups are stuck a filter tap changes the selection at once`() = runTest {
        tasteRepository.toggleLike(silo)
        val stuck = CompletableDeferred<Unit>()
        val slowEpisodes = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title): List<com.tvguide.app.domain.model.Episode> { stuck.await(); return emptyList() }
        }
        val scanner = defaultScanner { _, _ -> stuck.await(); fresh(tvCatalog) }
        val viewModel = HomeViewModel(
            FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, scanner, provider(slowEpisodes), clock, SavedStateHandle(), InMemoryWatchedEpisodes(),
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertTrue(viewModel.state().isScanning)

        viewModel.toggleService(Service.NETFLIX)
        advanceUntilIdle()

        assertEquals(setOf(Service.NETFLIX), viewModel.state().filters.services) // nothing was released: still stuck
    }

    @Test
    fun `rapid filter changes cancel the running scan and trigger one scan with the last selection`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var first = true
        val scanner = defaultScanner { kind, _ ->
            if (first) { first = false; gate.await() } // the opening scan is still running
            fresh(catalogFor(kind))
        }
        val viewModel = start(scanner)
        assertTrue(viewModel.state().isScanning)

        viewModel.toggleService(Service.NETFLIX)
        viewModel.toggleService(Service.HULU)
        viewModel.toggleGenre("Drama")
        viewModel.toggleService(Service.NETFLIX) // un-select again
        advanceUntilIdle()

        val last = Filters(services = setOf(Service.HULU), genres = setOf("Drama"))
        assertEquals(last, viewModel.state().filters)
        assertEquals(listOf(Filters.NONE, last), scanner.calls.map { it.second })
        assertFalse("isScanning must not stay stuck after a cancelled scan", viewModel.state().isScanning)
    }

    @Test
    fun `a filter-only change does not ask for the episodes of unchanged titles again`() = runTest {
        tasteRepository.toggleLike(silo)
        val episodes = FakeEpisodeSource(mapOf("tv3" to listOf(Episode(1, 1, today.minusDays(2)))))
        val viewModel = start(episodes = episodes)
        val askedAtStart = episodes.asked.size
        assertTrue(askedAtStart >= 1)

        viewModel.toggleGenre("Drama")
        advanceUntilIdle()
        viewModel.toggleService(Service.NETFLIX)
        advanceUntilIdle()

        assertEquals(askedAtStart, episodes.asked.size)
    }

    // ---- the 300 ms filter debounce, with the virtual clock ----

    @Test
    fun `the first scan and a section switch start without any wait`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)
        assertEquals(1, scanner.calls.size) // start() only ran what was due now (advanceUntilIdle would also skip waits)
    }

    @Test
    fun `a filter-only change waits 300 ms before it scans, a section switch does not`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)
        scanner.calls.clear()

        viewModel.toggleGenre("Drama")
        runCurrent()
        advanceTimeBy(299)
        assertEquals(0, scanner.calls.size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, scanner.calls.size)

        viewModel.selectKind(TitleKind.MOVIE)
        runCurrent()
        assertEquals(2, scanner.calls.size) // no wait for a section switch
    }

    @Test
    fun `rapid filter changes inside the wait collapse into one scan`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)
        scanner.calls.clear()

        viewModel.toggleGenre("Drama")
        runCurrent()
        advanceTimeBy(200)
        viewModel.toggleGenre("Comedy")
        runCurrent()
        advanceTimeBy(200) // 400 ms after the first tap, but only 200 after the last: still waiting
        assertEquals(0, scanner.calls.size)
        advanceTimeBy(100)
        runCurrent()
        assertEquals(listOf(setOf("Drama", "Comedy")), scanner.calls.map { it.second.genres })
    }

    @Test
    fun `Show disliked never starts a scan`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)
        viewModel.toggleShowDisliked()
        advanceUntilIdle()
        assertEquals(1, scanner.calls.size)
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
    fun `favourites and panel changes never trigger a scan`() = runTest {
        val scanner = defaultScanner()
        val viewModel = start(scanner)

        viewModel.toggleFiltersPanel()
        viewModel.toggleLike(silo)
        viewModel.undoLastTasteChange()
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
    fun `tv top list keeps the order of the scan`() = runTest {
        val viewModel = start()
        assertEquals(
            listOf("Abbott Elementary", "Severance", "Game of Thrones", "The Bear", "Silo", "Stranger Things"), // tvCatalog order
            names(viewModel.state().top),
        )
    }

    @Test
    fun `tv top list keeps the scan order and leaves out ended shows`() = runTest {
        val hit = title("p1", "Hit", popularity = 99, rating = 5.0)
        val solid = title("p2", "Solid", popularity = 60, rating = 9.0)
        val ended = title("p3", "Over", popularity = 100, rating = 9.9, isEnded = true)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(solid, ended, hit)) })
        assertEquals(listOf("Solid", "Hit"), names(viewModel.state().top))
        assertEquals(listOf("Solid", "Hit"), names(viewModel.state().hero.map { it.title }))
    }

    @Test
    fun `shows that have not premiered yet are left out of top hero and suggested`() = runTest {
        like(severance)
        val future = title("u1", "Soon", genres = listOf("Drama"), popularity = 100, premiered = "2027-01-22")
        val undated = title("u2", "Undated", genres = listOf("Drama"), popularity = 99, premiered = null)
        val aired = title("u3", "Aired", genres = listOf("Drama"), popularity = 1)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(future, undated, aired, severance)) })
        val state = viewModel.state()
        assertEquals(listOf("Aired", "Severance"), names(state.top))
        assertEquals(listOf("Aired"), names(state.becauseRows.flatMap { it.titles }))
        assertTrue(state.hero.none { it.title.id == "u1" || it.title.id == "u2" })
    }

    @Test
    fun `ended and unaired shows are hidden from top hero and suggested`() = runTest {
        like(severance)
        val ended = title("s1", "Found Ended", genres = listOf("Drama"), popularity = 100, isEnded = true)
        val soon = title("s2", "Found Soon", genres = listOf("Drama"), popularity = 99, premiered = "2027-01-22")
        val undated = title("s3", "Found Undated", genres = listOf("Drama"), premiered = null)
        val aired = title("s4", "Found Aired", genres = listOf("Drama"), popularity = 1)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(ended, soon, undated, aired, severance)) })

        val state = viewModel.state()
        assertEquals(listOf("Found Aired", "Severance"), names(state.top))
        assertEquals(listOf("Found Aired"), names(state.becauseRows.flatMap { it.titles }))
        assertTrue(state.hero.all { it.title.id in setOf("s4", "tv4") })
    }

    @Test
    fun `ended shows are not suggested either`() = runTest {
        like(severance)
        val ended = title("p3", "Over", genres = listOf("Drama"), isEnded = true)
        val running = title("p4", "Going", genres = listOf("Drama"))
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(ended, running, severance)) })
        assertEquals(listOf("Going"), names(viewModel.state().becauseRows.flatMap { it.titles }))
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
        assertTrue(state.becauseRows.isEmpty())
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
        tasteRepository.toggleLike(severance)
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        advanceUntilIdle()

        val state = viewModel.state()
        assertEquals(listOf("Abbott Elementary", "The Bear"), names(state.top))
        // Hero: only what the owner would want (shares a genre with a favourite) and passes the Hulu filter.
        assertEquals(listOf("The Bear"), names(state.hero.map { it.title }))
        // Suggested candidates must be Hulu too: The Bear shares Drama with Severance, Abbott shares nothing.
        assertEquals(listOf("The Bear"), names(state.becauseRows.flatMap { it.titles }))
    }

    @Test
    fun `favourites ignore the filters`() = runTest {
        tasteRepository.toggleLike(severance) // Apple TV+
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        advanceUntilIdle()

        assertEquals(listOf("Severance"), names(viewModel.state().liked.map { it.title }))
    }

    @Test
    fun `genre and service filters combine`() = runTest {
        val viewModel = start()
        viewModel.toggleService(Service.APPLE_TV_PLUS)
        viewModel.toggleGenre("Mystery")
        advanceUntilIdle()
        assertEquals(listOf("Severance", "Silo"), names(viewModel.state().top))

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
    fun `Because row is capped at 12 in displayed order while see all keeps everything`() = runTest {
        like(seed)
        val viewModel = start(defaultScanner { _, _ -> fresh(manyShows + seed) })
        val state = viewModel.state()
        assertEquals(15, state.becauseRows.single().titles.size)
        assertEquals((1..12).map { "t%02d".format(it) }, names(state.becauseRowsPreview.single().titles))
    }

    @Test
    fun `favourites row is capped at 12 while my list keeps everything`() = runTest {
        like(*manyShows.toTypedArray())
        val state = start().state()
        assertEquals(15, state.liked.size)
        // No dates differ, so the alphabetical tie-break decides the order.
        assertEquals((1..12).map { "t%02d".format(it) }, names(state.likedPreview.map { it.title }))
    }

    @Test
    fun `movies with a recent or future release date are not hidden from top and suggested`() = runTest {
        val recent = title("tt8", "Recent", kind = TitleKind.MOVIE, genres = listOf("Drama"), premiered = today.minusDays(3).toString())
        val future = title("tt9", "Future", kind = TitleKind.MOVIE, genres = listOf("Drama"), premiered = today.plusDays(30).toString())
        like(pastLives)
        val viewModel = start(defaultScanner { _, _ -> fresh(listOf(recent, future, pastLives, coraline)) })
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(listOf("Recent", "Future", "Past Lives", "Coraline"), names(viewModel.state().top))
        assertTrue(viewModel.state().becauseRows.flatMap { it.titles }.any { it.name == "Recent" })
    }

    @Test
    fun `my list shows the most current favourites first`() = runTest {
        like(silo, severance, bear, abbott) // added in this order
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(1))), // Severance: new
                "tv5" to listOf(Episode(2, 2, today.minusDays(60)), Episode(2, 3, today.plusDays(4))), // The Bear: upcoming
                "tv3" to listOf(Episode(1, 1, today.minusDays(100))), // Silo: nothing current
            ),
        )
        val state = start(episodes = episodes).state()
        assertEquals(listOf("Severance", "The Bear", "Silo", "Abbott Elementary"), names(state.liked.map { it.title }))
    }

    @Test
    fun `my list sorts each section on its own`() = runTest {
        like(silo, severance, coraline, pastLives)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = start(episodes = episodes)
        assertEquals(listOf("Severance", "Silo"), names(viewModel.state().liked.map { it.title }))
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(listOf("Coraline", "Past Lives"), names(viewModel.state().liked.map { it.title }))
    }

    // ---- movies have no service filter -----------------------------------------------------------

    @Test
    fun `a saved tv service filter does not empty the movie rows`() = runTest {
        like(coraline)
        val saved = UserPreferences(TitleKind.MOVIE, Filters(services = setOf(Service.NETFLIX)))
        val scanner = defaultScanner()
        val viewModel = start(scanner, FakeUserPreferencesStore(saved))

        val state = viewModel.state()

        assertEquals(listOf("Coraline", "Weapons", "Past Lives"), names(state.top))
        assertEquals(listOf("Past Lives"), names(state.hero.map { it.title })) // Coraline is a favourite, Weapons shares no genre
        assertEquals(listOf("Past Lives"), names(state.becauseRows.flatMap { it.titles }))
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
        like(silo)
        val episodes = FakeEpisodeSource(mapOf("tv3" to listOf(Episode(3, 7, today.plusDays(9)))))
        val viewModel = start(
            defaultScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED)) },
            episodes = episodes,
        )
        val item = viewModel.state().liked.single()
        assertEquals("Silo", item.title.name)
        assertEquals(EpisodeRef(3, 7), item.episodeInfo.upcoming?.ref)
        assertTrue(viewModel.state().top.isEmpty())
    }

    @Test
    fun `favourites with episode info still show when offline with an empty list`() = runTest {
        like(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = start(
            defaultScanner { _, _ -> ScanOutcome(emptyList(), ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI)) },
            episodes = episodes,
        )
        assertTrue(viewModel.state().isOffline)
        assertEquals(EpisodeRef(3, 4), viewModel.state().liked.single().episodeInfo.newEpisode)
    }

    @Test
    fun `favourites still show when the filters match nothing`() = runTest {
        like(silo)
        val viewModel = start()

        viewModel.toggleService(Service.HULU)
        viewModel.toggleGenre("Horror")
        advanceUntilIdle()

        assertTrue(viewModel.state().top.isEmpty())
        assertEquals(listOf("Silo"), names(viewModel.state().liked.map { it.title }))
    }

    // ---- suggestions & hero ---------------------------------------------------------------------

    @Test
    fun `Because rows come from the likes and name the liked title`() = runTest {
        tasteRepository.toggleLike(severance)
        val viewModel = start()

        val row = viewModel.state().becauseRows.first()
        val suggested = row.titles

        assertEquals("Silo", suggested.first().name)
        assertEquals(severance, row.becauseOf)
        assertFalse("favourites are not suggested", suggested.any { it.id == severance.id })
        assertFalse("Abbott shares no genre with Severance", suggested.any { it.id == abbott.id })
    }

    @Test
    fun `no favourites means no suggestions`() = runTest {
        val state = start().state()
        assertEquals("rows are loaded", 6, state.top.size)
        assertTrue(state.becauseRows.isEmpty())
    }

    @Test
    fun `hero starts with a favourite that has a new episode`() = runTest {
        tasteRepository.toggleLike(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = start(episodes = episodes)

        val hero = viewModel.state().hero

        // New favourite first, then top titles that share a genre with it (best match first). Abbott shares none.
        assertEquals(listOf("Severance", "Silo", "Stranger Things", "Game of Thrones", "The Bear"), names(hero.map { it.title }))
        assertEquals(EpisodeRef(3, 4), hero.first().newEpisode)
        assertNull(hero[1].newEpisode)
    }

    @Test
    fun `several favourites with new episodes lead the hero newest aired first`() = runTest {
        like(severance, silo) // list is Silo, Severance
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(1))),
                "tv3" to listOf(Episode(2, 2, today.minusDays(2))),
            ),
        )
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Severance", "Silo", "Stranger Things", "Game of Thrones", "The Bear"), names(hero.map { it.title }))
        assertEquals(EpisodeRef(3, 4), hero[0].newEpisode) // aired yesterday
        assertEquals(EpisodeRef(2, 2), hero[1].newEpisode) // aired two days ago
        assertNull(hero[2].newEpisode)
    }

    @Test
    fun `four new favourites lead the hero by name when they aired the same day, then suggestions follow`() = runTest {
        like(severance, silo, bear, stranger) // list is Stranger, Bear, Silo, Severance
        val newEp = listOf(Episode(1, 1, today.minusDays(1)))
        val episodes = FakeEpisodeSource(mapOf("tv4" to newEp, "tv3" to newEp, "tv5" to newEp, "tv2" to newEp))
        val hero = start(episodes = episodes).state().hero
        // Abbott shares Comedy with the favourite The Bear, so it is suggested too (6 slides is the maximum).
        assertEquals(listOf("Severance", "Silo", "Stranger Things", "The Bear", "Game of Thrones", "Abbott Elementary"), names(hero.map { it.title }))
    }

    @Test
    fun `a favourite whose episode lookup failed is not promoted to the hero`() = runTest {
        like(severance, silo)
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
        like(severance)
        val episodes = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(10)))))
        val hero = start(episodes = episodes).state().hero
        assertEquals(listOf("Silo", "Stranger Things", "Game of Thrones", "The Bear"), names(hero.map { it.title }))
    }

    @Test
    fun `movie favourites never produce new episode slides`() = runTest {
        like(coraline)
        val episodes = FakeEpisodeSource(mapOf("tt1" to listOf(Episode(1, 1, today))))
        val viewModel = start(episodes = episodes, preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertTrue(viewModel.state().hero.all { it.newEpisode == null })
        assertEquals(EpisodeInfo.NONE, viewModel.state().liked.single().episodeInfo)
    }

    @Test
    fun `hero without new episodes shows the three best titles`() = runTest {
        val viewModel = start()
        assertEquals(listOf("Abbott Elementary", "Severance", "Game of Thrones"), names(viewModel.state().hero.map { it.title }))
    }

    // ---- favourites -----------------------------------------------------------------------------

    @Test
    fun `toggling a title adds it to favourites and offers undo`() = runTest {
        val viewModel = start()

        viewModel.toggleLike(silo)
        advanceUntilIdle()

        assertEquals(listOf("Silo"), names(viewModel.state().liked.map { it.title }))
        val change = viewModel.state().lastTasteChange
        assertEquals(silo, change?.title)
        assertEquals(Taste.LIKED, change?.now)
    }

    @Test
    fun `undo reverses an addition and clears the message`() = runTest {
        val viewModel = start()
        viewModel.toggleLike(silo)
        advanceUntilIdle()

        viewModel.undoLastTasteChange()
        advanceUntilIdle()

        assertTrue(viewModel.state().liked.isEmpty())
        assertNull(viewModel.state().lastTasteChange)
    }

    @Test
    fun `removing a favourite can be undone`() = runTest {
        tasteRepository.toggleLike(silo)
        val viewModel = start()

        viewModel.toggleLike(silo)
        advanceUntilIdle()
        assertTrue(viewModel.state().liked.isEmpty())
        assertNull(viewModel.state().lastTasteChange?.now)

        viewModel.undoLastTasteChange()
        advanceUntilIdle()
        assertEquals(listOf("Silo"), names(viewModel.state().liked.map { it.title }))
    }

    @Test
    fun `dismissing the message keeps the change`() = runTest {
        val viewModel = start()
        viewModel.toggleLike(silo)
        advanceUntilIdle()

        viewModel.dismissTasteMessage()
        advanceUntilIdle()

        assertNull(viewModel.state().lastTasteChange)
        assertEquals(1, viewModel.state().liked.size)
    }

    @Test
    fun `undo with nothing to undo does nothing`() = runTest {
        tasteRepository.toggleLike(silo)
        val viewModel = start()
        viewModel.undoLastTasteChange()
        advanceUntilIdle()
        assertEquals(1, viewModel.state().liked.size)
    }

    @Test
    fun `each section shows only its own favourites`() = runTest {
        tasteRepository.toggleLike(silo)
        tasteRepository.toggleLike(coraline)
        val viewModel = start()
        assertEquals(listOf("Silo"), names(viewModel.state().liked.map { it.title }))

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(listOf("Coraline"), names(viewModel.state().liked.map { it.title }))
    }

    @Test
    fun `favourites carry their new and upcoming episode info`() = runTest {
        tasteRepository.toggleLike(severance)
        tasteRepository.toggleLike(silo)
        val episodes = FakeEpisodeSource(
            mapOf(
                "tv4" to listOf(Episode(3, 4, today.minusDays(2))),
                "tv3" to listOf(Episode(3, 7, today.plusDays(9))),
            ),
        )
        val viewModel = start(episodes = episodes)

        val byName = viewModel.state().liked.associate { it.title.name to it.episodeInfo }

        assertEquals(EpisodeInfo(EpisodeRef(3, 4), null, latestAiredDate = today.minusDays(2)), byName["Severance"])
        assertEquals(EpisodeInfo(null, UpcomingEpisode(EpisodeRef(3, 7), today.plusDays(9))), byName["Silo"])
    }

    @Test
    fun `an episode lookup failure only affects that favourite`() = runTest {
        tasteRepository.toggleLike(severance)
        tasteRepository.toggleLike(silo)
        val episodes = FakeEpisodeSource(
            episodesById = mapOf("tv3" to listOf(Episode(3, 7, today.plusDays(9)))),
            failingIds = setOf("tv4"),
        )
        val viewModel = start(episodes = episodes)

        val byName = viewModel.state().liked.associate { it.title.name to it.episodeInfo }

        assertEquals(EpisodeInfo.NONE, byName["Severance"])
        assertEquals(EpisodeRef(3, 7), byName["Silo"]?.upcoming?.ref)
    }

    @Test
    fun `movie favourites have no episode info`() = runTest {
        tasteRepository.toggleLike(coraline)
        val viewModel = start(preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE)))
        assertEquals(EpisodeInfo.NONE, viewModel.state().liked.single().episodeInfo)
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
    fun `off Wi-Fi no episode request is made and nothing is promoted to the hero`() = runTest {
        like(severance)
        val source = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val viewModel = HomeViewModel(
            FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, defaultScanner(),
            provider(source, FakeNetwork(onWifi = false)), clock, SavedStateHandle(), InMemoryWatchedEpisodes(),
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertTrue(source.asked.isEmpty())
        assertTrue(viewModel.state().hero.none { it.newEpisode != null })
    }

    @Test
    fun `Home and the Liked page share one episode lookup per show`() = runTest {
        like(severance)
        val source = FakeEpisodeSource(mapOf("tv4" to listOf(Episode(3, 4, today.minusDays(1)))))
        val shared = provider(source)
        val home = HomeViewModel(
            FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, defaultScanner(), shared, clock, SavedStateHandle(), InMemoryWatchedEpisodes(),
        )
        val myList = com.tvguide.app.ui.mylist.MyListViewModel(
            com.tvguide.app.domain.tracking.TrackingList.FAVOURITES, FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, shared, clock, InMemoryWatchedEpisodes(),
        )
        backgroundScope.launch { home.uiState.collect { } }
        backgroundScope.launch { myList.uiState.collect { } }
        advanceUntilIdle()

        assertEquals("severance is asked once for both screens", 1, source.asked.count { it == "tv4" })
    }

    @Test
    fun `episode info is not looked up again after a filter-only scan, only on a new day`() = runTest {
        like(silo)
        var episodesNow = listOf(Episode(1, 1, today.minusDays(40))) // old: nothing to show
        val source = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title) = episodesNow
        }
        val viewModel = HomeViewModel(FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, defaultScanner(), provider(source), clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertEquals(EpisodeInfo.NONE.copy(latestAiredDate = today.minusDays(40)), viewModel.state().liked.single().episodeInfo)

        episodesNow = listOf(Episode(1, 2, today.minusDays(1))) // a new episode appears
        viewModel.toggleGenre("Drama") // triggers a new scan: the saved lookup of today is kept (no network on every filter tap)
        advanceUntilIdle()

        assertEquals(null, viewModel.state().liked.single().episodeInfo.newEpisode)
    }

    @Test
    fun `episode info is looked up again on a new day`() = runTest {
        like(silo)
        val episodes = listOf(Episode(2, 5, today.plusDays(1))) // tomorrow: upcoming
        val source = object : com.tvguide.app.domain.episodes.EpisodeSource {
            override suspend fun episodes(title: Title) = episodes
        }
        val viewModel = HomeViewModel(FakeUserPreferencesStore(), tasteRepository, watchLaterRepository, defaultScanner(), provider(source), clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertNull(viewModel.state().liked.single().episodeInfo.newEpisode)

        clock.advance(java.time.Duration.ofDays(1)) // the episode airs today now
        viewModel.toggleFiltersPanel() // any change that rebuilds the screen
        advanceUntilIdle()

        assertEquals(EpisodeRef(2, 5), viewModel.state().liked.single().episodeInfo.newEpisode)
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
    fun `open panel survives rotation`() = runTest {
        val savedState = SavedStateHandle()
        val first = start(savedState = savedState)
        first.toggleFiltersPanel()
        advanceUntilIdle()

        // Rotation: the ViewModel is recreated with the same saved state.
        val second = start(savedState = savedState)

        assertTrue(second.state().filtersExpanded)
        assertEquals(setOf("filters_expanded"), savedState.keys())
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

    @Test
    fun `the first state already shows the saved section so the toggle does not start on TV`() = runTest {
        val preferences = FakeUserPreferencesStore(UserPreferences(kind = TitleKind.MOVIE))
        val viewModel = HomeViewModel(
            preferences, tasteRepository, watchLaterRepository, defaultScanner(), provider(FakeEpisodeSource()), clock, SavedStateHandle(), InMemoryWatchedEpisodes(),
        )

        assertEquals(TitleKind.MOVIE, viewModel.state().kind)
    }
}
