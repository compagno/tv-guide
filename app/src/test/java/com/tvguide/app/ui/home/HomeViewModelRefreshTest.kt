package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.suggest.RefreshOutcome
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleScanner
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import com.tvguide.app.util.RandomSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Home: Top randomisation, the For you row and the refresh buttons. Real repositories and real row logic; fakes only
 * at the edges (scanner, network, random source). The random source is scripted so nothing here is flaky.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelRefreshTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val alwaysFirst = RandomSource { 0.0 }
    private val alwaysLast = RandomSource { 0.999999 }

    private class CountingRandom(private val value: Double) : RandomSource {
        var calls = 0
        override fun nextDouble(): Double {
            calls++
            return value
        }
    }

    private val preferences = FakeUserPreferencesStore()

    private fun TestScope.start(
        catalog: List<Title>,
        random: RandomSource = alwaysFirst,
        scanner: FakeTitleScanner = FakeTitleScanner { _, _ -> ScanOutcome(catalog, ScanStatus.Fresh) },
    ): HomeViewModel {
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val viewModel = HomeViewModel(
            preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes(), random,
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private suspend fun like(vararg titles: Title) = titles.forEach {
        taste.toggleLike(it)
        clock.advance(Duration.ofSeconds(1))
    }

    private fun ranked(count: Int, genre: String = "Horror") = (1..count).map { number ->
        title("r%02d".format(number), "Rank %02d".format(number), genres = listOf(genre))
    }

    private fun List<Title>.ids() = map { it.id }

    private fun HomeViewModel.state() = uiState.value

    private fun HomeViewModel.topFirstTenIds() = state().topPreview.take(10).ids().toSet()

    // ---- Top randomisation ----

    @Test
    fun `Top row starts with 10 titles picked from the best 30, the rest keep their rank`() = runTest {
        val viewModel = start(ranked(50), alwaysLast)

        val preview = viewModel.state().topPreview
        assertEquals((21..30).map { "r%02d".format(it) }.toSet(), preview.take(10).ids().toSet())
        assertEquals(12, preview.size)
        assertEquals(listOf("r01", "r02"), preview.drop(10).ids()) // the first not-picked titles in rank order
    }

    @Test
    fun `See all keeps the ranked order of the full Top list`() = runTest {
        val viewModel = start(ranked(50), alwaysLast)
        assertEquals(ranked(50).ids(), viewModel.state().top.ids())
    }

    @Test
    fun `the Top pick is stable, other changes on Home do not pick again`() = runTest {
        val random = CountingRandom(0.999999)
        val viewModel = start(ranked(50), random)
        val before = viewModel.state().topPreview.ids()
        val callsBefore = random.calls

        like(title("x1", genres = listOf("Comedy"))) // rebuilds every row
        advanceUntilIdle()

        assertEquals(before, viewModel.state().topPreview.ids())
        assertEquals(callsBefore, random.calls)
    }

    @Test
    fun `refreshing Top gives a different set of 10 and reports how many are new`() = runTest {
        val viewModel = start(ranked(50), alwaysFirst)
        val before = viewModel.state().topPreview

        val outcome = viewModel.refreshTop()
        advanceUntilIdle()

        val after = viewModel.state().topPreview
        assertTrue(after.take(10).ids().toSet() != before.take(10).ids().toSet())
        val newTitles = after.ids().toSet() - before.ids().toSet()
        assertEquals(RefreshOutcome.Updated(newTitles.size), outcome)
        assertEquals(ranked(50).ids(), viewModel.state().top.ids())
    }

    @Test
    fun `a refreshed Top survives a later rebuild without picking again`() = runTest {
        val random = CountingRandom(0.0)
        val viewModel = start(ranked(50), random)
        viewModel.refreshTop()
        advanceUntilIdle()
        val refreshed = viewModel.state().topPreview.ids()
        val callsAfterRefresh = random.calls

        like(title("x1", genres = listOf("Comedy"))) // rebuilds every row
        advanceUntilIdle()

        assertEquals(refreshed, viewModel.state().topPreview.ids())
        assertEquals(callsAfterRefresh, random.calls)
    }

    @Test
    fun `switching section never shows titles of the other section, and coming back keeps the pick`() = runTest {
        val tv = ranked(40)
        val movies = (1..40).map { title("m%02d".format(it), kind = TitleKind.MOVIE, genres = listOf("Horror")) }
        val scanner = FakeTitleScanner { kind, _ -> ScanOutcome(if (kind == TitleKind.TV) tv else movies, ScanStatus.Fresh) }
        val viewModel = start(tv, alwaysLast, scanner)
        viewModel.refreshTop()
        advanceUntilIdle()
        val tvPick = viewModel.state().topPreview.ids()

        preferences.setKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertTrue(viewModel.state().topPreview.isNotEmpty())
        assertTrue(viewModel.state().topPreview.all { it.id.startsWith("m") })

        preferences.setKind(TitleKind.TV)
        advanceUntilIdle()
        assertEquals(tvPick, viewModel.state().topPreview.ids())
    }

    @Test
    fun `a new scan result with different titles never leaves a stale refreshed list`() = runTest {
        var catalog = ranked(40)
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(catalog, ScanStatus.Fresh) }
        val viewModel = start(catalog, alwaysFirst, scanner)
        viewModel.refreshTop()
        advanceUntilIdle()

        catalog = (1..14).map { title("n%02d".format(it), genres = listOf("Horror")) } // none of the old ids
        preferences.setFilters(Filters(genres = setOf("Horror"))) // a filter change starts a new scan
        advanceUntilIdle()

        val preview = viewModel.state().topPreview
        assertEquals(12, preview.size)
        assertTrue(preview.all { it.id.startsWith("n") })
        assertEquals(catalog.map { it.id }, viewModel.state().top.ids())
    }

    @Test
    fun `a refreshed For you row falls back to the start when its pool changes`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        var catalog = (1..20).map { show("w%02d".format(it), "Western") }
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(catalog, ScanStatus.Fresh) }
        val viewModel = start(catalog, alwaysFirst, scanner)
        viewModel.refreshForYou()
        advanceUntilIdle()

        catalog = (1..15).map { show("v%02d".format(it), "Western") }
        preferences.setFilters(Filters(genres = setOf("Western")))
        advanceUntilIdle()

        assertEquals((1..12).map { "v%02d".format(it) }, viewModel.state().forYouPreview.ids())
    }

    @Test
    fun `disliking one Top title replaces only that one, the other 9 picks stay`() = runTest {
        val viewModel = start(ranked(50), alwaysLast) // picks r21..r30
        val before = viewModel.topFirstTenIds()
        val dislikedId = "r25"

        taste.toggleDislike(ranked(50).first { it.id == dislikedId })
        advanceUntilIdle()

        val after = viewModel.topFirstTenIds()
        assertTrue(dislikedId !in after)
        assertEquals(before - dislikedId, after - "r01")
        assertTrue("r01" in after) // the best ranked title left fills the gap
    }

    @Test
    fun `refreshing Top with 10 or fewer titles changes nothing and says so`() = runTest {
        val viewModel = start(ranked(8))
        val before = viewModel.state().topPreview.ids()

        val outcome = viewModel.refreshTop()
        advanceUntilIdle()

        assertEquals(RefreshOutcome.NoOtherSuggestions, outcome)
        assertEquals(before, viewModel.state().topPreview.ids())
    }

    @Test
    fun `a new app open picks again, the refresh is not kept`() = runTest {
        val first = start(ranked(50), alwaysFirst)
        first.refreshTop()
        advanceUntilIdle()

        val second = start(ranked(50), alwaysFirst)

        assertEquals((1..10).map { "r%02d".format(it) }.toSet(), second.topFirstTenIds())
    }

    // ---- For you ----

    private val westernLike = title("l1", "Deadwood", genres = listOf("Western")) // oldest: gets no Because row
    private val scifiLike = title("l2", "Silo", genres = listOf("Sci-Fi"))
    private val comedyLike = title("l3", "The Bear", genres = listOf("Comedy"))
    private val warLike = title("l4", "Band of Brothers", genres = listOf("War")) // newest

    private fun show(id: String, genre: String) = title(id, id, genres = listOf(genre))

    @Test
    fun `no For you row with fewer than 2 likes`() = runTest {
        like(scifiLike)
        val viewModel = start(listOf(show("c1", "Sci-Fi"), show("c2", "Western")))
        assertTrue(viewModel.state().forYou.isEmpty())
    }

    @Test
    fun `For you holds titles for ALL likes but nothing a Because row already shows`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val catalog = listOf(show("inBecause", "Sci-Fi"), show("onlyForYou", "Western"), show("noMatch", "Horror"))

        val state = start(catalog).state()

        assertEquals(listOf("inBecause"), state.becauseRows.first { it.becauseOf.id == "l2" }.titles.ids())
        assertEquals(listOf("onlyForYou"), state.forYou.ids())
    }

    @Test
    fun `For you leaves out liked, disliked and Watch later titles`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val disliked = show("bad", "Western")
        taste.toggleDislike(disliked)
        val later = show("later", "Western")
        watchLater.toggle(later)
        val catalog = listOf(disliked, later, westernLike, show("ok", "Western"))

        assertEquals(listOf("ok"), start(catalog).state().forYou.ids())
    }

    @Test
    fun `For you is empty when every suggestion is already in a Because row`() = runTest {
        like(scifiLike, comedyLike)
        val viewModel = start(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy")))
        assertTrue(viewModel.state().forYou.isEmpty())
    }

    @Test
    fun `For you only counts likes of the current section`() = runTest {
        like(
            title("m1", "Movie A", kind = TitleKind.MOVIE, genres = listOf("Western")),
            title("m2", "Movie B", kind = TitleKind.MOVIE, genres = listOf("Western")),
        )
        val viewModel = start(listOf(show("c1", "Western"))) // section = TV
        assertTrue(viewModel.state().forYou.isEmpty())
    }

    @Test
    fun `the For you row shows at most 12 cards`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val viewModel = start((1..20).map { show("w%02d".format(it), "Western") })

        assertEquals(20, viewModel.state().forYou.size)
        assertEquals(12, viewModel.state().forYouPreview.size)
    }

    // ---- refreshing For you and the Because rows ----

    @Test
    fun `refreshing For you shows the next titles and reports how many are new`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val viewModel = start((1..20).map { show("w%02d".format(it), "Western") })
        assertEquals((1..12).map { "w%02d".format(it) }, viewModel.state().forYouPreview.ids())

        val outcome = viewModel.refreshForYou()
        advanceUntilIdle()

        assertEquals(RefreshOutcome.Updated(8), outcome)
        assertEquals(((13..20) + (1..4)).map { "w%02d".format(it) }, viewModel.state().forYouPreview.ids())
        assertEquals(20, viewModel.state().forYou.size)
    }

    @Test
    fun `the refreshed For you row survives another rebuild of the screen state`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val viewModel = start((1..20).map { show("w%02d".format(it), "Western") })
        viewModel.refreshForYou()
        advanceUntilIdle()
        val refreshed = viewModel.state().forYouPreview.ids()

        watchLater.toggle(show("unrelated", "Horror")) // rebuilds the rows, changes nothing in For you
        advanceUntilIdle()

        assertEquals(refreshed, viewModel.state().forYouPreview.ids())
    }

    @Test
    fun `refreshing For you with 12 or fewer titles changes nothing and says so`() = runTest {
        like(westernLike, scifiLike, comedyLike, warLike)
        val viewModel = start((1..5).map { show("w%02d".format(it), "Western") })
        val before = viewModel.state().forYouPreview.ids()

        assertEquals(RefreshOutcome.NoOtherSuggestions, viewModel.refreshForYou())
        advanceUntilIdle()
        assertEquals(before, viewModel.state().forYouPreview.ids())
    }

    @Test
    fun `refreshing one Because row changes only that row`() = runTest {
        like(scifiLike, comedyLike)
        val catalog = (1..20).map { show("s%02d".format(it), "Sci-Fi") } + (1..3).map { show("c%02d".format(it), "Comedy") }
        val viewModel = start(catalog)
        val comedyBefore = viewModel.state().becauseRowsPreview.first { it.becauseOf.id == "l3" }.titles.ids()

        val outcome = viewModel.refreshBecause("l2")
        advanceUntilIdle()

        val rows = viewModel.state().becauseRowsPreview
        assertEquals(RefreshOutcome.Updated(8), outcome)
        assertEquals(((13..20) + (1..4)).map { "s%02d".format(it) }, rows.first { it.becauseOf.id == "l2" }.titles.ids())
        assertEquals(comedyBefore, rows.first { it.becauseOf.id == "l3" }.titles.ids())
    }

    @Test
    fun `refreshing a Because row with 12 or fewer titles says there is nothing else`() = runTest {
        like(comedyLike)
        val viewModel = start((1..3).map { show("c%02d".format(it), "Comedy") })
        assertEquals(RefreshOutcome.NoOtherSuggestions, viewModel.refreshBecause("l3"))
    }

    @Test
    fun `refreshing a Because row that no longer exists says there is nothing else`() = runTest {
        like(comedyLike)
        val viewModel = start((1..20).map { show("c%02d".format(it), "Comedy") })
        assertEquals(RefreshOutcome.NoOtherSuggestions, viewModel.refreshBecause("gone"))
    }
}
