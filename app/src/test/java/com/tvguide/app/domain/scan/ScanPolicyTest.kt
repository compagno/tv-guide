package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Rules: Wi-Fi only; each request is skipped if fetched less than 24h ago (per request, owner
 * confirmation pending); not-on-Wi-Fi is reported even when data is recent.
 */
class ScanPolicyTest {
    private val now = Instant.parse("2026-11-05T10:00:00Z")
    private val netflix: ScanRequest = ScanRequest.Top(TitleKind.TV, "Drama")
    private val hbo: ScanRequest = ScanRequest.Top(TitleKind.TV, "Comedy")
    private val hulu: ScanRequest = ScanRequest.Top(TitleKind.TV, "Crime")

    private fun ago(duration: Duration) = now.minus(duration)

    @Test
    fun `never scanned on wifi fetches everything planned`() {
        val decision = ScanPolicy.decide(listOf(netflix, hbo), emptyMap(), now, onWifi = true)
        assertEquals(ScanDecision.Fetch(listOf(netflix, hbo)), decision)
    }

    @Test
    fun `scanned 23 hours 59 minutes ago is skipped`() {
        val last = mapOf(netflix to ago(Duration.ofHours(24).minusMinutes(1)))
        val decision = ScanPolicy.decide(listOf(netflix), last, now, onWifi = true)
        assertEquals(ScanDecision.UseSavedData(SavedDataReason.SCANNED_RECENTLY), decision)
    }

    @Test
    fun `scanned exactly 24 hours ago is fetched again`() {
        val last = mapOf(netflix to ago(Duration.ofHours(24)))
        assertEquals(
            ScanDecision.Fetch(listOf(netflix)),
            ScanPolicy.decide(listOf(netflix), last, now, onWifi = true),
        )
    }

    @Test
    fun `scanned two days ago is fetched again`() {
        val last = mapOf(netflix to ago(Duration.ofDays(2)))
        assertEquals(
            ScanDecision.Fetch(listOf(netflix)),
            ScanPolicy.decide(listOf(netflix), last, now, onWifi = true),
        )
    }

    @Test
    fun `only stale or never fetched requests are returned and order is kept`() {
        val last = mapOf(
            netflix to ago(Duration.ofHours(1)), // fresh
            hbo to ago(Duration.ofHours(30)), // stale
        )
        val decision = ScanPolicy.decide(listOf(netflix, hbo, hulu), last, now, onWifi = true)
        assertEquals(ScanDecision.Fetch(listOf(hbo, hulu)), decision)
    }

    @Test
    fun `an old scan of an unrelated request does not count`() {
        val last = mapOf(hbo to ago(Duration.ofMinutes(5)))
        assertEquals(
            ScanDecision.Fetch(listOf(netflix)),
            ScanPolicy.decide(listOf(netflix), last, now, onWifi = true),
        )
    }

    @Test
    fun `not on wifi never fetches even if nothing was scanned yet`() {
        val decision = ScanPolicy.decide(listOf(netflix), emptyMap(), now, onWifi = false)
        assertEquals(ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI), decision)
    }

    @Test
    fun `not on wifi never fetches even if data is stale`() {
        val last = mapOf(netflix to ago(Duration.ofDays(10)))
        assertEquals(
            ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI),
            ScanPolicy.decide(listOf(netflix), last, now, onWifi = false),
        )
    }

    @Test
    fun `not on wifi is reported even when data is also recent so the offline indicator shows`() {
        val last = mapOf(netflix to ago(Duration.ofMinutes(1)))
        assertEquals(
            ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI),
            ScanPolicy.decide(listOf(netflix), last, now, onWifi = false),
        )
    }

    @Test
    fun `an empty plan has nothing to fetch so it uses saved data`() {
        val decision = ScanPolicy.decide(emptyList(), emptyMap(), now, onWifi = true)
        assertTrue(decision is ScanDecision.UseSavedData)
    }

    @Test
    fun `a mixed plan with fresh and stale requests still fetches nothing when offline`() {
        val last = mapOf(netflix to ago(Duration.ofMinutes(5)), hbo to ago(Duration.ofDays(3)))
        assertEquals(
            ScanDecision.UseSavedData(SavedDataReason.NOT_ON_WIFI),
            ScanPolicy.decide(listOf(netflix, hbo, hulu), last, now, onWifi = false),
        )
    }
}
