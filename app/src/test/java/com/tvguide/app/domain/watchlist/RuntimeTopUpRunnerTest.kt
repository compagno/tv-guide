package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRemote
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one-off top-up: Wi-Fi only, runs once, fetches only what is missing, retries only after a total failure. */
class RuntimeTopUpRunnerTest {
    private class FakeRemote(val runtimes: Map<String, Int?>, val fail: Boolean = false) : TitleDetailsRemote {
        val fetched = mutableListOf<String>()
        override suspend fun fetch(ref: TitleRef): TitleDetails? {
            fetched += ref.id
            if (fail) error("offline")
            val minutes = runtimes[ref.id]
            return TitleDetails(title(ref.id), overview = null, runtimeMinutes = minutes)
        }
    }

    private class FakeSink : RuntimeSink {
        val filled = mutableMapOf<String, Int>()
        override suspend fun fill(id: String, minutes: Int) {
            filled[id] = minutes
        }
    }

    private class FakeState(var done: Boolean = false) : RuntimeTopUpState {
        override suspend fun isDone() = done
        override suspend fun markDone() {
            done = true
        }
    }

    private val network = FakeNetwork(onWifi = true)
    private val sink = FakeSink()
    private val state = FakeState()

    private fun runner(remote: FakeRemote, tracked: List<Title>, cached: List<Title> = emptyList()) =
        RuntimeTopUpRunner({ tracked }, { cached }, remote, sink, state, network)

    @Test
    fun `fetches only titles without a runtime, saves what it learns and marks itself done`() = runTest {
        val remote = FakeRemote(mapOf("a" to 50, "b" to null))
        runner(remote, tracked = listOf(title("a"), title("b"), title("c", runtimeMinutes = 40))).runIfNeeded()
        assertEquals(listOf("a", "b"), remote.fetched)
        assertEquals(mapOf("a" to 50), sink.filled)
        assertTrue(state.done)
    }

    @Test
    fun `does nothing off Wi-Fi and is not marked done`() = runTest {
        network.onWifi = false
        val remote = FakeRemote(mapOf("a" to 50))
        runner(remote, tracked = listOf(title("a"))).runIfNeeded()
        assertTrue(remote.fetched.isEmpty())
        assertFalse(state.done)
    }

    @Test
    fun `runs only once`() = runTest {
        val remote = FakeRemote(mapOf("a" to 50))
        val runner = runner(remote, tracked = listOf(title("a")))
        runner.runIfNeeded()
        runner.runIfNeeded()
        assertEquals(listOf("a"), remote.fetched)
    }

    @Test
    fun `when every fetch fails it is not marked done, so a later visit tries again`() = runTest {
        val remote = FakeRemote(emptyMap(), fail = true)
        runner(remote, tracked = listOf(title("a"), title("b"))).runIfNeeded()
        assertFalse(state.done)
        assertTrue(sink.filled.isEmpty())
    }

    @Test
    fun `with nothing to fetch it is marked done without any request`() = runTest {
        val remote = FakeRemote(emptyMap())
        runner(remote, tracked = listOf(title("a", runtimeMinutes = 30))).runIfNeeded()
        assertTrue(remote.fetched.isEmpty())
        assertTrue(state.done)
    }
}
