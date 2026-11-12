package com.tvguide.app.ui.cast

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.cast.CastCreditsRepository
import com.tvguide.app.domain.cast.CreditsState
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.cast.SavedCredits
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakePersonCreditsSource
import com.tvguide.app.testutil.InMemoryCreditsStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.movieCredit
import com.tvguide.app.testutil.tvCredit
import kotlinx.coroutines.CompletableDeferred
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
import java.io.IOException
import java.time.Instant

/**
 * Cast page state holder. Real repositories and list rules; fakes at the edges (source, stores, network).
 * The person, the origin title and the chosen section are in the SavedStateHandle.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CastViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val now = Instant.parse("2026-11-12T10:00:00Z")
    private val clock = MutableClock(now)
    private val network = FakeNetwork(onWifi = true)
    private val source = FakePersonCreditsSource()
    private val creditsStore = InMemoryCreditsStore()
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val repository = CastCreditsRepository(source, creditsStore, network, clock)

    private val person = PersonRef("Ann Actor", tvMazeId = 5L, photoUrl = "https://x/ann.jpg")
    private val shows = listOf(
        tvCredit("tv-old", "Old Show", year = 2005, role = "Mum"),
        tvCredit("tv-new", "New Show", year = 2024, role = "Boss"),
        tvCredit("tv-none", "Undated Show", year = null),
    )
    private val films = listOf(movieCredit("m-a", "Film A", year = 2010), movieCredit("m-b", "Film B", year = 2019))

    private fun handle(
        who: PersonRef = person,
        originKind: TitleKind = TitleKind.TV,
        extra: Map<String, Any?> = emptyMap(),
    ): SavedStateHandle {
        val values = mutableMapOf<String, Any?>(
            CastViewModel.KEY_NAME to who.name,
            CastViewModel.KEY_ORIGIN_ID to "tt1",
            CastViewModel.KEY_ORIGIN_KIND to originKind.name,
        )
        who.tvMazeId?.let { values[CastViewModel.KEY_TV_MAZE_ID] = it }
        who.photoUrl?.let { values[CastViewModel.KEY_PHOTO] = it }
        values += extra
        return SavedStateHandle(values)
    }

    private fun TestScope.start(handle: SavedStateHandle = handle()): CastViewModel {
        val viewModel = CastViewModel(handle, repository, taste, watchLater)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun CastViewModel.shownIds() = uiState.value.entries.map { it.credit.title.id }

    @Test
    fun `the person and the origin title are read from the saved state and passed to the source`() = runTest {
        source.answer = PersonCredits(shows, films)
        val viewModel = start()
        assertEquals(person, viewModel.uiState.value.person)
        assertEquals(listOf(person to TitleRef("tt1", TitleKind.TV)), source.asked)
    }

    @Test
    fun `a TV origin opens on TV shows`() = runTest {
        source.answer = PersonCredits(shows, films)
        assertEquals(TitleKind.TV, start().uiState.value.kind)
    }

    @Test
    fun `a movie origin opens on movies`() = runTest {
        source.answer = PersonCredits(shows, films)
        val viewModel = start(handle(originKind = TitleKind.MOVIE))
        assertEquals(TitleKind.MOVIE, viewModel.uiState.value.kind)
        assertEquals(listOf("m-b", "m-a"), viewModel.shownIds())
    }

    @Test
    fun `the section shows its credits newest first with unknown year last`() = runTest {
        source.answer = PersonCredits(shows, films)
        assertEquals(listOf("tv-new", "tv-old", "tv-none"), start().shownIds())
    }

    @Test
    fun `choosing the other section switches the list and is kept in the saved state`() = runTest {
        source.answer = PersonCredits(shows, films)
        val saved = handle()
        val viewModel = start(saved)

        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()

        assertEquals(TitleKind.MOVIE, viewModel.uiState.value.kind)
        assertEquals(listOf("m-b", "m-a"), viewModel.shownIds())
        // A new ViewModel on the same saved state (rotation, process death) opens on the chosen section.
        assertEquals(TitleKind.MOVIE, start(saved).uiState.value.kind)
    }

    @Test
    fun `switching the section does not load again`() = runTest {
        source.answer = PersonCredits(shows, films)
        val viewModel = start()
        viewModel.selectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `the count line covers both sections`() = runTest {
        source.answer = PersonCredits(shows, films)
        assertEquals("3 TV shows - 2 movies", start().uiState.value.countLine)
    }

    @Test
    fun `the other section count is offered for an empty section`() = runTest {
        source.answer = PersonCredits(emptyList(), films)
        val viewModel = start()
        assertTrue(viewModel.uiState.value.entries.isEmpty())
        assertEquals(2, viewModel.uiState.value.otherSectionCount)
    }

    @Test
    fun `the page stays on the chosen section when it is empty`() = runTest {
        source.answer = PersonCredits(emptyList(), films)
        assertEquals(TitleKind.TV, start().uiState.value.kind)
    }

    // ---- markers ----

    @Test
    fun `liked, watch later and disliked titles carry a marker and the others none`() = runTest {
        source.answer = PersonCredits(shows, films)
        taste.toggleLike(shows[0].title)
        taste.toggleDislike(shows[1].title)
        watchLater.toggle(shows[2].title)
        val viewModel = start()

        val markers = viewModel.uiState.value.entries.associate { it.credit.title.id to it.marker }
        assertEquals(CreditMarker.LIKED, markers["tv-old"])
        assertEquals(CreditMarker.DISLIKED, markers["tv-new"])
        assertEquals(CreditMarker.WATCH_LATER, markers["tv-none"])
    }

    @Test
    fun `a title that is not tracked has no marker`() = runTest {
        source.answer = PersonCredits(shows, films)
        assertNull(start().uiState.value.entries.first().marker)
    }

    @Test
    fun `a disliked title stays in the list because Show disliked does not apply here`() = runTest {
        source.answer = PersonCredits(shows, films)
        taste.toggleDislike(shows[1].title)
        assertEquals(listOf("tv-new", "tv-old", "tv-none"), start().shownIds())
    }

    @Test
    fun `a liked and watch later title shows Liked`() = runTest {
        source.answer = PersonCredits(shows, films)
        taste.toggleLike(shows[1].title)
        watchLater.toggle(shows[1].title)
        val marker = start().uiState.value.entries.first { it.credit.title.id == "tv-new" }.marker
        assertEquals(CreditMarker.LIKED, marker)
    }

    @Test
    fun `a marker appears at once when the owner likes a title elsewhere`() = runTest {
        source.answer = PersonCredits(shows, films)
        val viewModel = start()
        taste.toggleLike(shows[0].title)
        advanceUntilIdle()
        assertEquals(CreditMarker.LIKED, viewModel.uiState.value.entries.first { it.credit.title.id == "tv-old" }.marker)
    }

    // ---- loading states ----

    @Test
    fun `while loading with nothing saved the page is loading and has no count`() = runTest {
        source.gate = CompletableDeferred()
        val viewModel = start()
        assertEquals(CreditsState.Loading(null), viewModel.uiState.value.load)
        assertNull(viewModel.uiState.value.countLine)
        assertTrue(viewModel.uiState.value.entries.isEmpty())
    }

    @Test
    fun `while loading the saved credits are already shown`() = runTest {
        val savedAt = Instant.parse("2026-11-01T10:00:00Z")
        creditsStore.saved[person.key] = SavedCredits(PersonCredits(shows, films), savedAt)
        source.gate = CompletableDeferred()
        val viewModel = start()
        assertEquals(listOf("tv-new", "tv-old", "tv-none"), viewModel.shownIds())
    }

    @Test
    fun `off Wi-Fi the saved credits are shown with the offline time and nothing is requested`() = runTest {
        val savedAt = Instant.parse("2026-11-01T10:00:00Z")
        creditsStore.saved[person.key] = SavedCredits(PersonCredits(shows, films), savedAt)
        network.onWifi = false

        val viewModel = start()

        assertEquals(CreditsState.Loaded(PersonCredits(shows, films), offlineSavedAt = savedAt), viewModel.uiState.value.load)
        assertEquals(listOf("tv-new", "tv-old", "tv-none"), viewModel.shownIds())
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `off Wi-Fi without saved credits asks first and loads once after the owner agrees`() = runTest {
        network.onWifi = false
        source.answer = PersonCredits(shows, films)
        val viewModel = start()
        assertEquals(CreditsState.NeedsMobileData, viewModel.uiState.value.load)
        assertTrue(source.asked.isEmpty())

        viewModel.loadWithMobileData()
        advanceUntilIdle()

        assertEquals(1, source.asked.size)
        assertEquals(CreditsState.Loaded(PersonCredits(shows, films)), viewModel.uiState.value.load)
    }

    @Test
    fun `a new page asks again, the permission is not remembered`() = runTest {
        network.onWifi = false
        source.answer = PersonCredits(emptyList(), emptyList()) // nothing saved afterwards
        start().loadWithMobileData()
        advanceUntilIdle()

        val second = start()
        assertEquals(CreditsState.NeedsMobileData, second.uiState.value.load)
    }

    @Test
    fun `a failed load shows Failed and Retry loads again`() = runTest {
        source.failWith = IOException("down")
        val viewModel = start()
        assertEquals(CreditsState.Failed(null), viewModel.uiState.value.load)

        source.failWith = null
        source.answer = PersonCredits(shows, films)
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(CreditsState.Loaded(PersonCredits(shows, films)), viewModel.uiState.value.load)
        assertEquals(2, source.asked.size)
    }

    @Test
    fun `a person known only by name is loaded without a TVmaze id`() = runTest {
        val nameOnly = PersonRef("Zoe Name")
        source.answer = PersonCredits(emptyList(), films, tvFound = false)
        val viewModel = start(handle(who = nameOnly))
        assertNull(source.asked.single().first.tvMazeId)
        assertEquals("Movies only, TV credits not found", viewModel.uiState.value.countLine)
    }

    @Test
    fun `Retry after a failed mobile data load keeps the permission for this page`() = runTest {
        network.onWifi = false
        source.failWith = IOException("down")
        val viewModel = start()
        viewModel.loadWithMobileData()
        advanceUntilIdle()
        assertEquals(CreditsState.Failed(null), viewModel.uiState.value.load)

        source.failWith = null
        source.answer = PersonCredits(shows, films)
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(CreditsState.Loaded(PersonCredits(shows, films)), viewModel.uiState.value.load)
    }
}
