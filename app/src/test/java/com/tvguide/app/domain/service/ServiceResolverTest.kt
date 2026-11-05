package com.tvguide.app.domain.service

import com.tvguide.app.domain.model.Service
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** TVmaze lookup double. [answers] by IMDb id; ids not in the map are "not found / no known service" (null). Records call times. */
@OptIn(ExperimentalCoroutinesApi::class)
private class FakeLookupApi(
    private val scope: TestScope,
    private val answers: Map<String, Service?> = emptyMap(),
    private val failingIds: Set<String> = emptySet(),
) : TvMazeLookupApi {
    val askedIds = mutableListOf<String>()
    val callTimesMillis = mutableListOf<Long>()
    override suspend fun serviceByImdb(imdbId: String): Service? {
        askedIds += imdbId
        callTimesMillis += scope.testScheduler.currentTime
        if (imdbId in failingIds) throw IOException("lookup failed")
        return answers[imdbId]
    }
}

private class InMemoryServiceCache(initial: Map<String, Service?> = emptyMap()) : ServiceCache {
    val saved = initial.toMutableMap()
    override suspend fun load(imdbIds: Collection<String>): Map<String, Service?> =
        saved.filterKeys { it in imdbIds }

    override suspend fun save(entries: Map<String, Service?>) {
        saved.putAll(entries)
    }
}


@OptIn(ExperimentalCoroutinesApi::class)
class ServiceResolverTest {
    @Test
    fun `finds the service from the web channel or the network`() = runTest {
        val api = FakeLookupApi(this, mapOf("tt1" to Service.NETFLIX, "tt2" to Service.HBO))
        val result = ServiceResolver(api, InMemoryServiceCache()).resolve(listOf("tt1", "tt2"))
        assertEquals(mapOf<String, Service?>("tt1" to Service.NETFLIX, "tt2" to Service.HBO), result)
    }

    @Test
    fun `a show on an unknown channel or unknown to TVmaze maps to null and is still answered`() = runTest {
        val api = FakeLookupApi(this, mapOf<String, Service?>("tt1" to null))
        val result = ServiceResolver(api, InMemoryServiceCache()).resolve(listOf("tt1", "tt404"))
        assertEquals(mapOf<String, Service?>("tt1" to null, "tt404" to null), result)
    }

    @Test
    fun `results are saved including the not-found ones so they are never asked again`() = runTest {
        val api = FakeLookupApi(this, mapOf("tt1" to Service.HULU))
        val cache = InMemoryServiceCache()
        val resolver = ServiceResolver(api, cache)

        resolver.resolve(listOf("tt1", "tt404"))
        assertEquals(mapOf<String, Service?>("tt1" to Service.HULU, "tt404" to null), cache.saved)

        api.askedIds.clear()
        val second = resolver.resolve(listOf("tt1", "tt404"))
        assertTrue("nothing asked the second time", api.askedIds.isEmpty())
        assertEquals(mapOf<String, Service?>("tt1" to Service.HULU, "tt404" to null), second)
    }

    @Test
    fun `only ids that are not saved yet are looked up`() = runTest {
        val api = FakeLookupApi(this, mapOf("tt2" to Service.DISNEY_PLUS))
        val cache = InMemoryServiceCache(mapOf("tt1" to Service.NETFLIX))
        val result = ServiceResolver(api, cache).resolve(listOf("tt1", "tt2"))
        assertEquals(listOf("tt2"), api.askedIds)
        assertEquals(mapOf<String, Service?>("tt1" to Service.NETFLIX, "tt2" to Service.DISNEY_PLUS), result)
    }

    @Test
    fun `a repeated id in the request is looked up once`() = runTest {
        val api = FakeLookupApi(this, mapOf("tt1" to Service.HULU))
        ServiceResolver(api, InMemoryServiceCache()).resolve(listOf("tt1", "tt1"))
        assertEquals(listOf("tt1"), api.askedIds)
    }

    @Test
    fun `no more than 5 lookups start within any second`() = runTest {
        val ids = (1..12).map { "tt$it" }
        val api = FakeLookupApi(this)
        ServiceResolver(api, InMemoryServiceCache()).resolve(ids)

        val times = api.callTimesMillis
        assertEquals(12, times.size)
        // The 6th call must start at least 1000 ms after the 1st, the 7th after the 2nd, and so on.
        for (index in 5 until times.size) {
            assertTrue("call ${index + 1} came too early: $times", times[index] - times[index - 5] >= 1_000)
        }
        assertTrue("12 lookups at 5 per second should take under 3 s, took ${times.last()} ms", times.last() < 3_000)
    }

    @Test
    fun `cancelling half way keeps the lookups that were already saved`() = runTest {
        val cache = InMemoryServiceCache()
        val api = FakeLookupApi(this, (1..12).associate { "tt$it" to Service.HULU })
        val job = launch { ServiceResolver(api, cache).resolve((1..12).map { "tt$it" }) }
        advanceTimeBy(1_500) // the first 10 lookups are done, the rest is still waiting for the rate limit
        job.cancelAndJoin()
        assertTrue("finished lookups are kept", cache.saved.size >= 5)
        assertTrue("unfinished lookups are not saved", cache.saved.size < 12)
        assertTrue(cache.saved.values.all { it == Service.HULU })
    }

    @Test
    fun `a failed lookup is left out and not saved so it is tried again next time`() = runTest {
        val api = FakeLookupApi(this, mapOf("tt2" to Service.HULU), failingIds = setOf("tt1"))
        val cache = InMemoryServiceCache()
        val result = ServiceResolver(api, cache).resolve(listOf("tt1", "tt2"))
        assertFalse("tt1" in result.keys)
        assertEquals(Service.HULU, result["tt2"])
        assertFalse("tt1" in cache.saved.keys)
        assertEquals(Service.HULU, cache.saved["tt2"])
    }

    @Test
    fun `asking for nothing does nothing`() = runTest {
        val api = FakeLookupApi(this)
        assertEquals(emptyMap<String, Service?>(), ServiceResolver(api, InMemoryServiceCache()).resolve(emptyList()))
        assertTrue(api.askedIds.isEmpty())
    }
}
