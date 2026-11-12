package com.tvguide.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleDetailsRemote
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.InMemoryWatchedEpisodes
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/**
 * Detail screen state holder. Real repositories, ranking and tile rules; fakes at the edges (remote, stores,
 * network, scan cache). "Today" is 2026-11-05.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TitleDetailViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val now = Instant.parse("2026-11-05T10:00:00Z")
    private val clock = MutableClock(now)
    private val network = FakeNetwork(onWifi = true)
    private val remote = FakeTitleDetailsRemote()
    private val detailsStore = InMemoryTitleDetailsStore()
    private val cache = InMemoryTitleCache()
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val repository = TitleDetailsRepository(remote, detailsStore, network, clock)
    private val watchedEpisodes = InMemoryWatchedEpisodes()

    private val cachedSilo = title("tt1", "Silo", genres = listOf("Drama", "Sci-Fi"))
    private val freshSilo = cachedSilo.copy(service = Service.APPLE_TV_PLUS)

    private fun detailsOf(title: Title, episodes: List<Episode> = emptyList(), trailerUrl: String? = null) =
        TitleDetails(title, overview = "Overview", runtimeMinutes = 50, episodes = episodes, trailerUrl = trailerUrl)

    private fun savedState(id: String = "tt1", kind: TitleKind = TitleKind.TV) =
        SavedStateHandle(mapOf(TitleDetailViewModel.KEY_ID to id, TitleDetailViewModel.KEY_KIND to kind.name))

    private fun TestScope.start(handle: SavedStateHandle = savedState()): TitleDetailViewModel {
        val viewModel = TitleDetailViewModel(handle, repository, taste, watchLater, cache, clock, network, watchedEpisodes)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `known data is shown at once while the details load`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(cachedSilo))
        remote.answer("tt1", detailsOf(freshSilo))
        remote.gate = CompletableDeferred()

        val viewModel = start()

        val loading = viewModel.uiState.value
        assertEquals(TitleRef("tt1", TitleKind.TV), loading.ref)
        assertEquals(cachedSilo, loading.title)
        assertEquals(DetailsState.Loading(null), loading.load)

        remote.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(freshSilo, viewModel.uiState.value.title)
        assertEquals(DetailsState.Loaded(detailsOf(freshSilo)), viewModel.uiState.value.load)
    }

    @Test
    fun `a title nobody knows yet has no title until the details arrive`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        remote.gate = CompletableDeferred()

        val viewModel = start()

        assertNull(viewModel.uiState.value.title)
        remote.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(freshSilo, viewModel.uiState.value.title)
    }

    @Test
    fun `off Wi-Fi a saved copy is shown with the offline time and nothing is requested`() = runTest {
        val savedAt = Instant.parse("2026-11-02T10:00:00Z")
        detailsStore.saved["tt1"] = SavedTitleDetails(detailsOf(freshSilo), savedAt)
        network.onWifi = false

        val viewModel = start()

        assertEquals(DetailsState.Loaded(detailsOf(freshSilo), offlineSavedAt = savedAt), viewModel.uiState.value.load)
        assertTrue(remote.requested.isEmpty())
    }

    @Test
    fun `off Wi-Fi without a copy asks first and loads once after the user agrees`() = runTest {
        network.onWifi = false
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()
        assertEquals(DetailsState.NeedsMobileData, viewModel.uiState.value.load)

        viewModel.loadWithMobileData()
        advanceUntilIdle()

        assertEquals(DetailsState.Loaded(detailsOf(freshSilo)), viewModel.uiState.value.load)
    }

    @Test
    fun `mobile data permission is not remembered by a new screen`() = runTest {
        network.onWifi = false
        remote.answer("tt1", detailsOf(freshSilo))
        remote.answer("tt2", detailsOf(title("tt2", "Other")))
        start().loadWithMobileData()
        advanceUntilIdle()

        val second = start(savedState("tt2"))

        assertEquals(DetailsState.NeedsMobileData, second.uiState.value.load)
    }

    @Test
    fun `retry loads again after a failure`() = runTest {
        remote.failWith = IOException("down")
        val viewModel = start()
        assertEquals(DetailsState.Failed(null), viewModel.uiState.value.load)

        remote.failWith = null
        remote.answer("tt1", detailsOf(freshSilo))
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(DetailsState.Loaded(detailsOf(freshSilo)), viewModel.uiState.value.load)
    }

    @Test
    fun `after a failure the saved copy is still what the screen shows`() = runTest {
        detailsStore.saved["tt1"] = SavedTitleDetails(detailsOf(freshSilo), Instant.parse("2026-11-02T10:00:00Z"))
        remote.failWith = IOException("down")

        val viewModel = start()

        assertTrue(viewModel.uiState.value.load is DetailsState.Failed)
        assertEquals(detailsOf(freshSilo), viewModel.uiState.value.details)
    }

    // ---- favourite and watch later ----

    @Test
    fun `favourite and watch later are independent and reported`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()
        assertFalse(viewModel.uiState.value.isLiked)
        assertFalse(viewModel.uiState.value.isWatchLater)

        viewModel.toggleWatchLater(freshSilo)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isWatchLater)
        assertFalse(viewModel.uiState.value.isLiked)
        assertEquals(TrackingList.WATCH_LATER, viewModel.uiState.value.lastChange?.list)
        assertEquals(true, viewModel.uiState.value.lastChange?.added)

        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLiked)
        assertTrue(viewModel.uiState.value.isWatchLater)

        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLiked)
        assertTrue("watch later is untouched", viewModel.uiState.value.isWatchLater)
    }

    @Test
    fun `disliking a liked title clears the like and leaves Watch later alone`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()
        viewModel.toggleWatchLater(freshSilo)
        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLiked)

        viewModel.toggleDislike(freshSilo)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isDisliked)
        assertFalse(viewModel.uiState.value.isLiked)
        assertTrue(viewModel.uiState.value.isWatchLater)
    }

    @Test
    fun `liking a disliked title clears the dislike`() = runTest {
        taste.toggleDislike(freshSilo)
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()
        assertTrue(viewModel.uiState.value.isDisliked)

        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isLiked)
        assertFalse(viewModel.uiState.value.isDisliked)
        assertEquals(setOf("tt1"), viewModel.uiState.value.likedIds)
        assertTrue(viewModel.uiState.value.dislikedIds.isEmpty())
    }

    @Test
    fun `undo of a dislike on a liked title brings the like back`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()
        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()

        viewModel.toggleDislike(freshSilo)
        advanceUntilIdle()
        viewModel.undoLastChange()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isLiked)
        assertFalse(viewModel.uiState.value.isDisliked)
    }

    @Test
    fun `undo reverses the last change and dismiss clears the message`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()

        viewModel.toggleLike(freshSilo)
        advanceUntilIdle()
        viewModel.undoLastChange()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLiked)

        viewModel.toggleWatchLater(freshSilo)
        advanceUntilIdle()
        viewModel.dismissChange()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.lastChange)
        assertTrue("dismissing keeps the change", viewModel.uiState.value.isWatchLater)
    }

    @Test
    fun `already favourite titles open as favourite`() = runTest {
        taste.toggleLike(freshSilo)
        remote.answer("tt1", detailsOf(freshSilo))
        assertTrue(start().uiState.value.isLiked)
    }

    // ---- overview state restore ----

    @Test
    fun `the expanded overview survives recreating the screen`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val handle = savedState()
        val first = start(handle)
        assertFalse(first.uiState.value.overviewExpanded)

        first.toggleOverview()
        advanceUntilIdle()
        assertTrue(first.uiState.value.overviewExpanded)

        assertTrue(start(handle).uiState.value.overviewExpanded)

        first.toggleOverview()
        advanceUntilIdle()
        assertFalse(first.uiState.value.overviewExpanded)
    }

    // ---- badge and tiles ----

    private fun showWithEpisodes(vararg episodes: Episode) = detailsOf(freshSilo, episodes.toList())

    @Test
    fun `an episode from the last 7 days gives the new episode badge and both tiles`() = runTest {
        remote.answer(
            "tt1",
            showWithEpisodes(Episode(1, 3, LocalDate.of(2026, 11, 2), "Cold Open"), Episode(1, 4, LocalDate.of(2026, 11, 12))),
        )
        val state = start().uiState.value

        assertEquals(DetailBadge.NEW_EPISODE, state.badge)
        assertEquals(1 to 3, state.episodeTiles?.lastAired?.ref?.let { it.season to it.number })
        assertEquals(LocalDate.of(2026, 11, 12), state.episodeTiles?.next?.date)
    }

    @Test
    fun `an episode 8 to 30 days old gives the recent badge`() = runTest {
        remote.answer("tt1", showWithEpisodes(Episode(1, 3, LocalDate.of(2026, 10, 20))))
        assertEquals(DetailBadge.RECENT_EPISODE, start().uiState.value.badge)
    }

    @Test
    fun `old episodes and upcoming-only shows have no badge`() = runTest {
        remote.answer("tt1", showWithEpisodes(Episode(1, 3, LocalDate.of(2026, 1, 1))))
        assertNull(start().uiState.value.badge)

        remote.answer("tt2", detailsOf(title("tt2", "Soon"), listOf(Episode(1, 1, LocalDate.of(2026, 12, 1)))))
        val upcomingOnly = start(savedState("tt2")).uiState.value
        assertNull(upcomingOnly.badge)
        assertEquals(LocalDate.of(2026, 12, 1), upcomingOnly.episodeTiles?.next?.date)
    }

    @Test
    fun `a show without episode information has no tiles`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        assertNull(start().uiState.value.episodeTiles)
    }

    @Test
    fun `a movie released in the last 30 days gets the new release badge and no tiles`() = runTest {
        val newMovie = title("tt5", "New film", kind = TitleKind.MOVIE, premiered = "2026-10-25")
        remote.answer("tt5", detailsOf(newMovie))
        val state = start(savedState("tt5", TitleKind.MOVIE)).uiState.value

        assertEquals(DetailBadge.NEW_RELEASE, state.badge)
        assertNull(state.episodeTiles)
    }

    @Test
    fun `a movie with only a year never gets the badge`() = runTest {
        val oldMovie = title("tt6", "Old film", kind = TitleKind.MOVIE, year = 2026, premiered = "2026")
        remote.answer("tt6", detailsOf(oldMovie))
        assertNull(start(savedState("tt6", TitleKind.MOVIE)).uiState.value.badge)
    }

    // ---- similar ----

    private suspend fun cacheTv(vararg titles: Title) = cache.replaceAll(TitleKind.TV, titles.toList())

    @Test
    fun `similar titles come from the scan cache of the same section, best overlap first`() = runTest {
        val both = title("tt2", "Both genres", genres = listOf("Drama", "Sci-Fi"))
        val one = title("tt3", "One genre", genres = listOf("Drama"))
        val none = title("tt4", "Unrelated", genres = listOf("Comedy"))
        val movie = title("tt7", "A movie", kind = TitleKind.MOVIE, genres = listOf("Drama", "Sci-Fi"))
        cacheTv(cachedSilo, one, none, both)
        cache.replaceAll(TitleKind.MOVIE, listOf(movie))
        remote.answer("tt1", detailsOf(freshSilo))

        val similar = start().uiState.value.similar

        assertEquals(listOf("tt2", "tt3"), similar.map { it.id })
    }

    @Test
    fun `the similar row is empty when the title has no genres`() = runTest {
        val bare = title("tt1", "Bare")
        cacheTv(bare, title("tt2", "Other", genres = listOf("Drama")))
        remote.answer("tt1", detailsOf(bare))
        assertTrue(start().uiState.value.similar.isEmpty())
    }

    @Test
    fun `similar is empty when the cache is empty`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        assertTrue(start().uiState.value.similar.isEmpty())
    }

    @Test
    fun `hearts on similar cards toggle that title`() = runTest {
        val other = title("tt2", "Other", genres = listOf("Drama"))
        cacheTv(cachedSilo, other)
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()

        viewModel.toggleLike(other)
        advanceUntilIdle()

        assertTrue("tt2" in viewModel.uiState.value.likedIds)
        assertFalse(viewModel.uiState.value.isLiked)
    }

    // ---- badge boundaries ----

    @Test
    fun `a show episode exactly 7 days old is new and 8 days old is recent`() = runTest {
        remote.answer("tt1", showWithEpisodes(Episode(1, 1, LocalDate.of(2026, 10, 29))))
        assertEquals(DetailBadge.NEW_EPISODE, start().uiState.value.badge)

        remote.answer("tt2", detailsOf(title("tt2", "Eight"), listOf(Episode(1, 1, LocalDate.of(2026, 10, 28)))))
        assertEquals(DetailBadge.RECENT_EPISODE, start(savedState("tt2")).uiState.value.badge)
    }

    @Test
    fun `a show episode exactly 30 days old is recent and 31 days old has no badge`() = runTest {
        remote.answer("tt1", showWithEpisodes(Episode(1, 1, LocalDate.of(2026, 10, 6))))
        assertEquals(DetailBadge.RECENT_EPISODE, start().uiState.value.badge)

        remote.answer("tt2", detailsOf(title("tt2", "Thirty-one"), listOf(Episode(1, 1, LocalDate.of(2026, 10, 5)))))
        assertNull(start(savedState("tt2")).uiState.value.badge)
    }

    @Test
    fun `a movie released exactly 30 days ago is a new release and 31 days ago is not`() = runTest {
        remote.answer("tt5", detailsOf(title("tt5", "Edge", kind = TitleKind.MOVIE, premiered = "2026-10-06")))
        assertEquals(DetailBadge.NEW_RELEASE, start(savedState("tt5", TitleKind.MOVIE)).uiState.value.badge)

        remote.answer("tt6", detailsOf(title("tt6", "Late", kind = TitleKind.MOVIE, premiered = "2026-10-05")))
        assertNull(start(savedState("tt6", TitleKind.MOVIE)).uiState.value.badge)
    }

    // ---- Wi-Fi drives the trailer button ----

    @Test
    fun `on Wi-Fi the trailer is enabled`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val state = start().uiState.value
        assertTrue(state.onWifi)
        assertTrue(state.trailerEnabled)
    }

    @Test
    fun `after a mobile data load the trailer is still disabled and Wi-Fi coming back enables it`() = runTest {
        network.onWifi = false
        remote.answer("tt1", detailsOf(freshSilo, trailerUrl = "https://www.youtube.com/watch?v=abc"))
        val viewModel = start()

        viewModel.loadWithMobileData()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.load is DetailsState.Loaded)
        assertFalse(viewModel.uiState.value.trailerEnabled)

        network.onWifi = true
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.trailerEnabled)

        network.onWifi = false
        advanceUntilIdle()
        assertFalse("Wi-Fi lost again", viewModel.uiState.value.trailerEnabled)
    }

    @Test
    fun `a saved copy shown offline has the trailer disabled`() = runTest {
        detailsStore.saved["tt1"] = SavedTitleDetails(detailsOf(freshSilo), Instant.parse("2026-11-02T10:00:00Z"))
        network.onWifi = false
        assertFalse(start().uiState.value.trailerEnabled)
    }

    @Test
    fun `a failed mobile data load keeps the trailer disabled`() = runTest {
        detailsStore.saved["tt1"] = SavedTitleDetails(detailsOf(freshSilo), Instant.parse("2026-11-02T10:00:00Z"))
        network.onWifi = false
        remote.failWith = IOException("down")
        val viewModel = start()

        viewModel.loadWithMobileData()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.load is DetailsState.Failed)
        assertFalse(viewModel.uiState.value.trailerEnabled)
    }

    // ---- buttons before anything is known ----

    @Test
    fun `with no cache and nothing loaded the toggles do nothing and save nothing`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        remote.gate = CompletableDeferred()
        val viewModel = start()
        assertNull(viewModel.uiState.value.title)

        viewModel.toggleShownLike()
        viewModel.toggleShownWatchLater()
        advanceUntilIdle()

        assertTrue(taste.observeIds(Taste.LIKED).first().isEmpty())
        assertTrue(watchLater.observeIds().first().isEmpty())
        assertNull(viewModel.uiState.value.lastChange)
    }

    @Test
    fun `the toggles work once the title is known`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        remote.gate = CompletableDeferred()
        val viewModel = start()
        remote.gate!!.complete(Unit)
        advanceUntilIdle()

        viewModel.toggleShownLike()
        viewModel.toggleShownWatchLater()
        advanceUntilIdle()

        assertEquals(setOf("tt1"), taste.observeIds(Taste.LIKED).first())
        assertEquals(setOf("tt1"), watchLater.observeIds().first())
    }

    @Test
    fun `a title known from the scan cache can be toggled while the details still load`() = runTest {
        cache.replaceAll(TitleKind.TV, listOf(cachedSilo))
        remote.answer("tt1", detailsOf(freshSilo))
        remote.gate = CompletableDeferred()
        val viewModel = start()

        viewModel.toggleShownLike()
        advanceUntilIdle()

        assertEquals(setOf("tt1"), taste.observeIds(Taste.LIKED).first())
    }

    @Test
    fun `ended and unaired shows in the cache are not suggested as similar`() = runTest {
        val ended = title("tt2", "Ended", genres = listOf("Drama"), isEnded = true)
        val unaired = title("tt3", "Unaired", genres = listOf("Drama"), premiered = "2027-01-01")
        val running = title("tt4", "Running", genres = listOf("Drama"))
        cacheTv(cachedSilo, ended, unaired, running)
        remote.answer("tt1", detailsOf(freshSilo))

        assertEquals(listOf("tt4"), start().uiState.value.similar.map { it.id })
    }

    @Test
    fun `an ended show being viewed still gets a similar row`() = runTest {
        val endedSilo = freshSilo.copy(isEnded = true)
        cacheTv(endedSilo, title("tt2", "Running", genres = listOf("Drama")))
        remote.answer("tt1", detailsOf(endedSilo))

        assertEquals(listOf("tt2"), start().uiState.value.similar.map { it.id })
    }

    // ---- mark the new episode as watched ----

    /** Season 1, episode 3 aired 3 days ago: the NEW episode. */
    private val newEpisode = Episode(1, 3, LocalDate.of(2026, 11, 2), "Cold Open")

    @Test
    fun `a new episode starts unwatched`() = runTest {
        remote.answer("tt1", showWithEpisodes(newEpisode))
        assertFalse(start().uiState.value.lastAiredWatched)
    }

    @Test
    fun `toggling marks the new episode watched and toggling again removes the mark`() = runTest {
        remote.answer("tt1", showWithEpisodes(newEpisode))
        val viewModel = start()

        viewModel.toggleLastAiredWatched()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.lastAiredWatched)
        assertEquals(mapOf("tt1" to EpisodeRef(1, 3)), watchedEpisodes.current)

        viewModel.toggleLastAiredWatched()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.lastAiredWatched)
        assertTrue(watchedEpisodes.current.isEmpty())
    }

    @Test
    fun `a mark that was saved earlier is shown as watched`() = runTest {
        watchedEpisodes.mark("tt1", EpisodeRef(1, 3))
        remote.answer("tt1", showWithEpisodes(newEpisode))
        assertTrue(start().uiState.value.lastAiredWatched)
    }

    @Test
    fun `a newer episode shows as unwatched even though an older one was marked`() = runTest {
        watchedEpisodes.mark("tt1", EpisodeRef(1, 2))
        remote.answer("tt1", showWithEpisodes(Episode(1, 2, LocalDate.of(2026, 10, 30)), newEpisode))
        assertFalse(start().uiState.value.lastAiredWatched)
    }

    @Test
    fun `the same episode number in another season is not the watched one`() = runTest {
        watchedEpisodes.mark("tt1", EpisodeRef(2, 3))
        remote.answer("tt1", showWithEpisodes(newEpisode))
        assertFalse(start().uiState.value.lastAiredWatched)
    }

    @Test
    fun `marking the newer episode replaces the mark of the older one`() = runTest {
        watchedEpisodes.mark("tt1", EpisodeRef(1, 2))
        remote.answer("tt1", showWithEpisodes(Episode(1, 2, LocalDate.of(2026, 10, 30)), newEpisode))
        val viewModel = start()

        viewModel.toggleLastAiredWatched()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.lastAiredWatched)
        assertEquals(mapOf("tt1" to EpisodeRef(1, 3)), watchedEpisodes.current)
    }

    @Test
    fun `a mark is ignored once the episode is no longer new`() = runTest {
        watchedEpisodes.mark("tt1", EpisodeRef(1, 3))
        remote.answer("tt1", showWithEpisodes(Episode(1, 3, LocalDate.of(2026, 10, 20)))) // 16 days old = RECENT
        assertFalse(start().uiState.value.lastAiredWatched)
    }

    @Test
    fun `toggling does nothing when the last aired episode is not new`() = runTest {
        remote.answer("tt1", showWithEpisodes(Episode(1, 3, LocalDate.of(2026, 10, 20))))
        val viewModel = start()

        viewModel.toggleLastAiredWatched()
        advanceUntilIdle()

        assertTrue(watchedEpisodes.current.isEmpty())
        assertFalse(viewModel.uiState.value.lastAiredWatched)
    }

    @Test
    fun `toggling does nothing for a show without episode information`() = runTest {
        remote.answer("tt1", detailsOf(freshSilo))
        val viewModel = start()

        viewModel.toggleLastAiredWatched()
        advanceUntilIdle()

        assertTrue(watchedEpisodes.current.isEmpty())
    }
}
