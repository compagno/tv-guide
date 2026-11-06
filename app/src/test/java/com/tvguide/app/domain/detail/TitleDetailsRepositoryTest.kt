package com.tvguide.app.domain.detail

import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleDetailsRemote
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Cached first, then refreshed; Wi-Fi only; one-time mobile data; failures keep the saved copy. */
class TitleDetailsRepositoryTest {
    private val now = Instant.parse("2026-11-05T10:00:00Z")
    private val savedAt = Instant.parse("2026-11-02T10:00:00Z")
    private val ref = TitleRef("tt1", TitleKind.TV)

    private val oldDetails = TitleDetails(title("tt1", "Silo", service = null), overview = "Old text", runtimeMinutes = 50)
    private val freshDetails = TitleDetails(title("tt1", "Silo", service = Service.APPLE_TV_PLUS), overview = "New text", runtimeMinutes = 50)

    private val remote = FakeTitleDetailsRemote().apply { answer("tt1", freshDetails) }
    private val store = InMemoryTitleDetailsStore()
    private val network = FakeNetwork(onWifi = true)
    private val repository = TitleDetailsRepository(remote, store, network, MutableClock(now))

    private fun saveOldCopy() = store.saved.put("tt1", SavedTitleDetails(oldDetails, savedAt))

    private suspend fun states(allowMobileData: Boolean = false) = repository.load(ref, allowMobileData).toList()

    @Test
    fun `on Wi-Fi with a saved copy it shows the copy first then the fresh details`() = runTest {
        saveOldCopy()

        val states = states()

        assertEquals(
            listOf(DetailsState.Loading(SavedTitleDetails(oldDetails, savedAt)), DetailsState.Loaded(freshDetails)),
            states,
        )
    }

    @Test
    fun `fresh details are saved with the current time`() = runTest {
        saveOldCopy()
        states()
        assertEquals(SavedTitleDetails(freshDetails, now), store.saved["tt1"])
    }

    @Test
    fun `on Wi-Fi without a saved copy loading starts empty`() = runTest {
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Loaded(freshDetails)), states())
    }

    @Test
    fun `a failed refresh keeps the saved copy on screen and does not overwrite it`() = runTest {
        saveOldCopy()
        remote.failWith = IOException("down")

        val states = states()

        val saved = SavedTitleDetails(oldDetails, savedAt)
        assertEquals(listOf(DetailsState.Loading(saved), DetailsState.Failed(saved)), states)
        assertEquals(saved, store.saved["tt1"])
    }

    @Test
    fun `a failed refresh without a saved copy is an error with nothing to show`() = runTest {
        remote.failWith = IOException("down")
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Failed(null)), states())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `an unknown title is a failure and nothing is saved`() = runTest {
        remote.answer("tt1", null)
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Failed(null)), states())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `off Wi-Fi a saved copy is shown with its save time and the network is not used`() = runTest {
        saveOldCopy()
        network.onWifi = false

        assertEquals(listOf(DetailsState.Loaded(oldDetails, offlineSavedAt = savedAt)), states())
        assertTrue(remote.requested.isEmpty())
    }

    @Test
    fun `off Wi-Fi and not saved asks about mobile data and does not use the network`() = runTest {
        network.onWifi = false

        assertEquals(listOf(DetailsState.NeedsMobileData), states())
        assertTrue(remote.requested.isEmpty())
    }

    @Test
    fun `with mobile data allowed it loads off Wi-Fi once`() = runTest {
        network.onWifi = false

        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Loaded(freshDetails)), states(allowMobileData = true))
        assertEquals(1, remote.requested.size)
        assertEquals(SavedTitleDetails(freshDetails, now), store.saved["tt1"])
    }

    @Test
    fun `mobile data permission does not carry over to the next load`() = runTest {
        network.onWifi = false
        remote.answer("tt2", TitleDetails(title("tt2", "Other"), null, null))
        repository.load(ref, allowMobileData = true).toList()

        val next = repository.load(TitleRef("tt2", TitleKind.TV)).toList()

        assertEquals(listOf(DetailsState.NeedsMobileData), next)
        assertEquals(1, remote.requested.size)
    }

    private class BrokenStore(var failLoad: Boolean = false, var failSave: Boolean = false) : TitleDetailsStore {
        val saved = mutableMapOf<String, SavedTitleDetails>()
        override suspend fun load(id: String): SavedTitleDetails? {
            if (failLoad) throw IllegalStateException("database unreadable")
            return saved[id]
        }

        override suspend fun save(saved: SavedTitleDetails) {
            if (failSave) throw IllegalStateException("disk full")
            this.saved[saved.details.title.id] = saved
        }
    }

    @Test
    fun `an unreadable saved copy counts as not saved and the fresh details still load`() = runTest {
        val repo = TitleDetailsRepository(remote, BrokenStore(failLoad = true), network, MutableClock(now))
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Loaded(freshDetails)), repo.load(ref).toList())
    }

    @Test
    fun `an unreadable saved copy off Wi-Fi asks about mobile data instead of crashing`() = runTest {
        network.onWifi = false
        val repo = TitleDetailsRepository(remote, BrokenStore(failLoad = true), network, MutableClock(now))
        assertEquals(listOf(DetailsState.NeedsMobileData), repo.load(ref).toList())
    }

    @Test
    fun `when saving fails the fresh details are still shown`() = runTest {
        val repo = TitleDetailsRepository(remote, BrokenStore(failSave = true), network, MutableClock(now))
        assertEquals(listOf(DetailsState.Loading(null), DetailsState.Loaded(freshDetails)), repo.load(ref).toList())
    }

    @Test
    fun `a saved copy of one title is never shown for another`() = runTest {
        saveOldCopy()
        network.onWifi = false

        assertEquals(listOf(DetailsState.NeedsMobileData), repository.load(TitleRef("tt2", TitleKind.TV)).toList())
        assertNull(store.saved["tt2"])
    }
}
