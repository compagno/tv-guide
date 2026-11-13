package com.tvguide.app.domain.widget

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanStatus
import com.tvguide.app.domain.scan.TitleScanner
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.testutil.FakeEpisodeSource
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** A fresh scan saves the episodes of Liked shows and redraws the widget; a scan that used saved data does neither. */
class WidgetRefreshingScannerTest {
    private val clock = MutableClock(Instant.parse("2026-11-13T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val store = InMemoryTitleDetailsStore()
    private val episodes = listOf(Episode(1, 1, LocalDate.of(2026, 11, 12)))
    private var redraws = 0
    private val updater = object : WidgetUpdater {
        override suspend fun updateAll() {
            redraws++
        }
    }

    private fun scannerReturning(status: ScanStatus, scope: kotlinx.coroutines.CoroutineScope) = WidgetRefreshingScanner(
        delegate = object : TitleScanner {
            override suspend fun scan(kind: TitleKind, filters: Filters) = ScanOutcome(listOf(title("tt1")), status)
        },
        saver = LikedEpisodesSaver(taste, FakeEpisodeSource(mapOf("tt1" to episodes)), store, clock, FakeNetwork()),
        updater = updater,
        scope = scope,
    )

    @Test
    fun `a fresh scan returns its titles, saves liked episodes and redraws`() = runTest {
        taste.toggleLike(title("tt1"))
        val outcome = scannerReturning(ScanStatus.Fresh, backgroundScope).scan(TitleKind.TV, Filters())
        runCurrent()

        assertEquals(listOf("tt1"), outcome.titles.map { it.id })
        assertEquals(episodes, store.load("tt1")?.details?.episodes)
        assertEquals(1, redraws)
    }

    @Test
    fun `a scan that used saved data touches nothing`() = runTest {
        taste.toggleLike(title("tt1"))
        scannerReturning(ScanStatus.UsedSavedData(SavedDataReason.NOT_ON_WIFI), backgroundScope).scan(TitleKind.TV, Filters())
        runCurrent()

        assertNull(store.load("tt1"))
        assertEquals(0, redraws)
    }

    @Test
    fun `a fresh movie scan touches nothing`() = runTest {
        taste.toggleLike(title("tt1"))
        scannerReturning(ScanStatus.Fresh, backgroundScope).scan(TitleKind.MOVIE, Filters())
        runCurrent()

        assertNull(store.load("tt1"))
        assertEquals(0, redraws)
    }
}
