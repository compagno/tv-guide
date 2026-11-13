package com.tvguide.app.domain.detail

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleDetailsRemote
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Episodes saved only for the home widget are not a saved copy of the detail screen. */
class TitleDetailsEpisodesOnlyTest {
    private val now = Instant.parse("2026-11-05T10:00:00Z")
    private val ref = TitleRef("tt1", TitleKind.TV)
    private val fresh = TitleDetails(title("tt1", "Silo"), overview = "New text", runtimeMinutes = 50)
    private val episodesOnly = SavedTitleDetails(
        TitleDetails(title("tt1", "Silo"), overview = null, runtimeMinutes = null, episodes = listOf(Episode(1, 1, LocalDate.of(2026, 11, 4)))),
        SavedTitleDetails.EPISODES_ONLY_SAVED_AT,
    )

    private val remote = FakeTitleDetailsRemote().apply { answer("tt1", fresh) }
    private val store = InMemoryTitleDetailsStore().apply { saved["tt1"] = episodesOnly }
    private val network = FakeNetwork(onWifi = true)
    private val repository = TitleDetailsRepository(remote, store, network, MutableClock(now))

    @Test
    fun `off Wi-Fi an episodes-only row still asks about mobile data`() = runTest {
        network.onWifi = false
        assertEquals(listOf(DetailsState.NeedsMobileData), repository.load(ref).toList())
        assertTrue(remote.requested.isEmpty())
    }

    @Test
    fun `on Wi-Fi an episodes-only row is not shown as a saved copy`() = runTest {
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Loaded(fresh)), repository.load(ref).toList())
    }

    @Test
    fun `loading the screen replaces the row with a real copy`() = runTest {
        repository.load(ref).toList()
        assertEquals(SavedTitleDetails(fresh, now), store.saved["tt1"])
        assertFalse(store.saved["tt1"]!!.isEpisodesOnly)
    }

    @Test
    fun `a normal save time is not episodes-only`() {
        assertFalse(SavedTitleDetails(fresh, now).isEpisodesOnly)
        assertTrue(episodesOnly.isEpisodesOnly)
    }
}
