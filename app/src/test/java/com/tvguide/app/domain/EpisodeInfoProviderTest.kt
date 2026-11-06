package com.tvguide.app.domain

import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * One shared place that works out "new / recent / upcoming" per show: one TVmaze request per show and day,
 * and no request at all when the device is not on Wi-Fi (Wi-Fi-only rule). "Today" is 2026-11-05.
 */
class EpisodeInfoProviderTest {
    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val network = FakeNetwork(onWifi = true)
    private val show = title("tt1", "Silo")
    private val newEpisode = listOf(Episode(1, 3, LocalDate.of(2026, 11, 3)))

    private fun provider(source: FakeEpisodeSource) = EpisodeInfoProvider(source, network, clock)

    @Test
    fun `a new episode is worked out from the episode list`() = runTest {
        val info = provider(FakeEpisodeSource(mapOf("tt1" to newEpisode))).infoFor(show)
        assertEquals(EpisodeRef(1, 3), info.newEpisode)
    }

    @Test
    fun `the same show on the same day is requested once`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))
        val provider = provider(source)
        provider.infoFor(show)
        provider.infoFor(show)
        assertEquals(listOf("tt1"), source.asked)
    }

    @Test
    fun `a new day asks again because upcoming can turn into new`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))
        val provider = provider(source)
        provider.infoFor(show)
        clock.advance(Duration.ofDays(1))
        provider.infoFor(show)
        assertEquals(listOf("tt1", "tt1"), source.asked)
    }

    @Test
    fun `off Wi-Fi nothing is requested and unknown shows have no episode info`() = runTest {
        network.onWifi = false
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))

        assertEquals(EpisodeInfo.NONE, provider(source).infoFor(show))

        assertEquals(emptyList<String>(), source.asked)
    }

    @Test
    fun `off Wi-Fi the info found earlier today is still used`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))
        val provider = provider(source)
        provider.infoFor(show)

        network.onWifi = false

        assertEquals(EpisodeRef(1, 3), provider.infoFor(show).newEpisode)
        assertEquals(listOf("tt1"), source.asked)
    }

    @Test
    fun `an answer given off Wi-Fi is not remembered, so Wi-Fi coming back fetches`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))
        val provider = provider(source)
        network.onWifi = false
        provider.infoFor(show)

        network.onWifi = true

        assertEquals(EpisodeRef(1, 3), provider.infoFor(show).newEpisode)
    }

    @Test
    fun `a failed request gives no info, is not remembered and is tried again`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode), failingIds = setOf("tt1"))
        val provider = provider(source)

        assertEquals(EpisodeInfo.NONE, provider.infoFor(show))
        assertEquals(EpisodeInfo.NONE, provider.infoFor(show))

        assertEquals(listOf("tt1", "tt1"), source.asked)
    }

    @Test
    fun `movies are never requested`() = runTest {
        val source = FakeEpisodeSource()
        val info = provider(source).infoFor(title("tt9", kind = TitleKind.MOVIE))
        assertEquals(EpisodeInfo.NONE, info)
        assertEquals(emptyList<String>(), source.asked)
    }

    @Test
    fun `clearing forgets everything so the next ask fetches again`() = runTest {
        val source = FakeEpisodeSource(mapOf("tt1" to newEpisode))
        val provider = provider(source)
        provider.infoFor(show)

        provider.clear()
        val info = provider.infoFor(show)

        assertEquals(2, source.asked.size)
        assertNotEquals(EpisodeInfo.NONE, info)
    }
}
