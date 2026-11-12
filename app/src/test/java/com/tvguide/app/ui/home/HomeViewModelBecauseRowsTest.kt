package com.tvguide.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Home "Because you liked" rows (replace the single Suggested row). Real repositories and the real row logic;
 * fakes only at the edges. Likes are given one second apart so "most recent" is well defined.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelBecauseRowsTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)

    private val scifiLike = title("l1", "Silo", genres = listOf("Sci-Fi", "Mystery"))
    private val comedyLike = title("l2", "The Bear", genres = listOf("Comedy"))
    private val westernLike = title("l3", "Deadwood", genres = listOf("Western"))
    private val warLike = title("l4", "Band of Brothers", genres = listOf("War"))

    private fun TestScope.start(
        catalog: List<Title>,
        preferences: FakeUserPreferencesStore = FakeUserPreferencesStore(),
    ): HomeViewModel {
        val scanner = FakeTitleScanner { _, _ -> ScanOutcome(catalog, ScanStatus.Fresh) }
        val provider = EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock)
        val viewModel = HomeViewModel(preferences, taste, watchLater, scanner, provider, clock, SavedStateHandle(), InMemoryWatchedEpisodes())
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private suspend fun like(vararg titles: Title) = titles.forEach {
        taste.toggleLike(it)
        clock.advance(Duration.ofSeconds(1))
    }

    private fun show(id: String, vararg genres: String) = title(id, id, genres = genres.toList())

    @Test
    fun `no likes means no rows`() = runTest {
        assertTrue(start(listOf(show("c1", "Sci-Fi"))).uiState.value.becauseRows.isEmpty())
    }

    @Test
    fun `rows are built from the most recent likes, newest first`() = runTest {
        like(scifiLike, comedyLike, westernLike, warLike) // war is the newest
        val catalog = listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"), show("c3", "Western"), show("c4", "War"))

        val rows = start(catalog).uiState.value.becauseRows

        assertEquals(listOf("l4", "l3", "l2"), rows.map { it.becauseOf.id }) // the oldest like (Silo) gets no row
        assertEquals(listOf("c4"), rows[0].titles.map { it.id })
    }

    @Test
    fun `a row without titles is not shown`() = runTest {
        like(scifiLike, comedyLike)
        val rows = start(listOf(show("c2", "Comedy"))).uiState.value.becauseRows

        assertEquals(listOf("l2"), rows.map { it.becauseOf.id })
    }

    @Test
    fun `a disliked show is left out of every row`() = runTest {
        like(scifiLike)
        val bad = show("c1", "Sci-Fi")
        taste.toggleDislike(bad)

        val rows = start(listOf(bad, show("c2", "Sci-Fi"))).uiState.value.becauseRows

        assertEquals(listOf("c2"), rows.single().titles.map { it.id })
    }

    @Test
    fun `Show disliked brings a disliked show back into its row`() = runTest {
        like(scifiLike)
        val bad = show("c1", "Sci-Fi")
        taste.toggleDislike(bad)
        val preferences = FakeUserPreferencesStore(UserPreferences(filters = Filters(showDisliked = true)))

        val rows = start(listOf(bad), preferences).uiState.value.becauseRows

        assertEquals(listOf("c1"), rows.single().titles.map { it.id })
    }

    @Test
    fun `TV shows that have ended or not premiered yet are left out`() = runTest {
        like(scifiLike)
        val ended = title("c1", "Ended", genres = listOf("Sci-Fi"), isEnded = true)
        val future = title("c2", "Future", genres = listOf("Sci-Fi"), premiered = "2027-01-22")
        val good = show("c3", "Sci-Fi")

        val rows = start(listOf(ended, future, good)).uiState.value.becauseRows

        assertEquals(listOf("c3"), rows.single().titles.map { it.id })
    }

    @Test
    fun `only likes of the current section make rows`() = runTest {
        val movieLike = title("m1", "Beetlejuice", kind = TitleKind.MOVIE, genres = listOf("Sci-Fi"))
        like(movieLike)
        val rows = start(listOf(show("c1", "Sci-Fi"))).uiState.value.becauseRows // section = TV

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `the Home preview caps each row at 12 titles while the full row keeps everything`() = runTest {
        like(scifiLike)
        val catalog = (1..15).map { show("c%02d".format(it), "Sci-Fi") }

        val state = start(catalog).uiState.value

        assertEquals(15, state.becauseRows.single().titles.size)
        assertEquals(12, state.becauseRowsPreview.single().titles.size)
    }

    @Test
    fun `a row can be found again by its liked title for the See all page`() = runTest {
        like(scifiLike, comedyLike)
        val state = start(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"))).uiState.value

        assertEquals(listOf("c1"), state.becauseRow("l1")!!.titles.map { it.id })
        assertNull(state.becauseRow("unknown"))
    }

    // ---- exactly at the preview cap ----

    @Test
    fun `a row of exactly 12 titles shows all 12 in the preview`() = runTest {
        like(scifiLike)
        val state = start((1..CAROUSEL_MAX_ITEMS).map { show("c%02d".format(it), "Sci-Fi") }).uiState.value
        assertEquals(CAROUSEL_MAX_ITEMS, state.becauseRowsPreview.single().titles.size)
        assertEquals(CAROUSEL_MAX_ITEMS, state.becauseRows.single().titles.size)
    }

    @Test
    fun `a row of 13 titles shows 12 in the preview and keeps 13 for See all`() = runTest {
        like(scifiLike)
        val state = start((1..CAROUSEL_MAX_ITEMS + 1).map { show("c%02d".format(it), "Sci-Fi") }).uiState.value
        assertEquals(CAROUSEL_MAX_ITEMS, state.becauseRowsPreview.single().titles.size)
        assertEquals(CAROUSEL_MAX_ITEMS + 1, state.becauseRows.single().titles.size)
    }

    // ---- the old single Suggested row is gone ----

    @Test
    fun `Home no longer exposes the old single Suggested row`() {
        val members = HomeUiState::class.java.declaredMethods.map { it.name } + HomeUiState::class.java.declaredFields.map { it.name }
        assertTrue("found: " + members.filter { it.contains("uggest", ignoreCase = true) }, members.none { it.contains("uggest", ignoreCase = true) })
    }

    // ---- Watch later and dislikes ----

    @Test
    fun `Watch later titles do not shape rows, only likes do`() = runTest {
        watchLater.toggle(comedyLike) // on Watch later, not liked
        like(scifiLike)

        val rows = start(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"))).uiState.value.becauseRows

        assertEquals(listOf("l1"), rows.map { it.becauseOf.id })
        assertEquals(listOf("c1"), rows.single().titles.map { it.id })
    }

    @Test
    fun `a Watch later title related to a disliked title is still allowed in a row`() = runTest {
        like(scifiLike)
        val disliked = show("x", "Sci-Fi", "Drama", "Thriller")
        val related = show("c1", "Sci-Fi", "Drama", "Thriller")
        val relatedNotSaved = show("c2", "Sci-Fi", "Drama", "Thriller")
        taste.toggleDislike(disliked)
        watchLater.toggle(related)

        val rows = start(listOf(related, relatedNotSaved)).uiState.value.becauseRows

        assertEquals(listOf("c1"), rows.single().titles.map { it.id })
    }

    // ---- reactivity ----

    @Test
    fun `liking a show while Home is open makes its row appear`() = runTest {
        val viewModel = start(listOf(show("c1", "Sci-Fi")))
        assertTrue(viewModel.uiState.value.becauseRows.isEmpty())

        like(scifiLike)
        advanceUntilIdle()

        assertEquals(listOf("l1"), viewModel.uiState.value.becauseRows.map { it.becauseOf.id })
    }

    @Test
    fun `removing the like makes the row vanish`() = runTest {
        like(scifiLike)
        val viewModel = start(listOf(show("c1", "Sci-Fi")))
        assertEquals(1, viewModel.uiState.value.becauseRows.size)

        taste.toggleLike(scifiLike) // tapping the thumb again removes the like
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.becauseRows.isEmpty())
    }

    @Test
    fun `disliking a liked show removes its row`() = runTest {
        like(scifiLike)
        val viewModel = start(listOf(show("c1", "Sci-Fi")))
        assertEquals(1, viewModel.uiState.value.becauseRows.size)

        taste.toggleDislike(scifiLike) // a dislike clears the like
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.becauseRows.isEmpty())
    }

    @Test
    fun `a newer like moves to the front and pushes the oldest row out`() = runTest {
        like(scifiLike, comedyLike, westernLike)
        val catalog = listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"), show("c3", "Western"), show("c4", "War"))
        val viewModel = start(catalog)
        assertEquals(listOf("l3", "l2", "l1"), viewModel.uiState.value.becauseRows.map { it.becauseOf.id })

        like(warLike)
        advanceUntilIdle()

        assertEquals(listOf("l4", "l3", "l2"), viewModel.uiState.value.becauseRows.map { it.becauseOf.id })
    }

    // ---- sections ----

    @Test
    fun `switching to Movies shows rows built from movie likes and movie titles`() = runTest {
        val movieLike = title("m1", "Beetlejuice", kind = TitleKind.MOVIE, genres = listOf("Comedy", "Fantasy"))
        val movieCandidate = title("m2", "Ghostbusters", kind = TitleKind.MOVIE, genres = listOf("Comedy"))
        like(scifiLike, movieLike)
        val scanner = FakeTitleScanner { kind, _ ->
            ScanOutcome(if (kind == TitleKind.TV) listOf(show("c1", "Sci-Fi")) else listOf(movieCandidate), ScanStatus.Fresh)
        }
        val viewModel = HomeViewModel(
            FakeUserPreferencesStore(), taste, watchLater, scanner,
            EpisodeInfoProvider(FakeEpisodeSource(), FakeNetwork(), clock), clock, SavedStateHandle(), InMemoryWatchedEpisodes(),
        )
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertEquals(listOf("l1"), viewModel.uiState.value.becauseRows.map { it.becauseOf.id })

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        val rows = viewModel.uiState.value.becauseRows
        assertEquals(listOf("m1"), rows.map { it.becauseOf.id })
        assertEquals(listOf("m2"), rows.single().titles.map { it.id })
    }
}
