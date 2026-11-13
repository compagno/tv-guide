package com.tvguide.app.ui

import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the bottom bar / rail is on screen. Default (auto-hide off): always, on every page including detail and Cast.
 * Auto-hide on: only on Home, elsewhere only while revealed. A reveal ends after 4 seconds untouched, on a tap outside
 * the bar, on scrolling down and on a page change. Time is passed in (milliseconds), so nothing here waits.
 */
class BottomBarVisibilityTest {
    private val detail = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))
    private val cast = AppDestination.Cast(PersonRef("Emilia Clarke", 1L, null), TitleRef("tt1", TitleKind.TV))
    private val everyPage = listOf(
        AppDestination.Home, AppDestination.Liked, AppDestination.WatchLater, AppDestination.Disliked,
        AppDestination.ExportImport, AppDestination.Collections, AppDestination.CollectionDetail(1L),
        AppDestination.SeeAllTop, AppDestination.SeeAllForYou, AppDestination.SeeAllBecause("tt9"),
        AppDestination.Settings, detail, cast,
    )

    private fun shown(autoHide: Boolean, page: AppDestination, reveal: BottomBarReveal = BottomBarReveal(), now: Long = 0L) =
        BottomBarVisibility.isShown(autoHide, page, reveal, now)

    @Test
    fun `with auto-hide off the bar is shown on every page`() {
        everyPage.forEach { page -> assertTrue("on $page", shown(autoHide = false, page = page)) }
    }

    @Test
    fun `with auto-hide off no handle is ever shown`() {
        everyPage.forEach { page -> assertFalse("on $page", BottomBarVisibility.showsHandle(false, page, BottomBarReveal(), 0L)) }
    }

    @Test
    fun `with auto-hide on the bar is shown on Home`() {
        assertTrue(shown(autoHide = true, page = AppDestination.Home))
    }

    @Test
    fun `with auto-hide on the bar is hidden on every other page until revealed`() {
        everyPage.filter { it != AppDestination.Home }.forEach { page ->
            assertFalse("on $page", shown(autoHide = true, page = page))
        }
    }

    @Test
    fun `with auto-hide on the handle shows exactly where the bar is hidden`() {
        assertFalse(BottomBarVisibility.showsHandle(true, AppDestination.Home, BottomBarReveal(), 0L))
        assertTrue(BottomBarVisibility.showsHandle(true, detail, BottomBarReveal(), 0L))
        assertTrue(BottomBarVisibility.showsHandle(true, AppDestination.Liked, BottomBarReveal(), 0L))
    }

    @Test
    fun `revealing shows the bar and hides the handle`() {
        val revealed = BottomBarReveal().reveal(nowMillis = 1_000L)
        assertTrue(shown(true, detail, revealed, now = 1_000L))
        assertFalse(BottomBarVisibility.showsHandle(true, detail, revealed, 1_000L))
    }

    @Test
    fun `a reveal lasts 4 seconds and then hides again`() {
        val revealed = BottomBarReveal().reveal(nowMillis = 1_000L)
        assertEquals(4_000L, BottomBarReveal.AUTO_HIDE_MILLIS)
        assertTrue(shown(true, detail, revealed, now = 4_999L))
        assertFalse(shown(true, detail, revealed, now = 5_000L))
    }

    @Test
    fun `touching the bar restarts the 4 seconds`() {
        val touched = BottomBarReveal().reveal(1_000L).touched(nowMillis = 4_000L)
        assertTrue(shown(true, detail, touched, now = 7_999L))
        assertFalse(shown(true, detail, touched, now = 8_000L))
    }

    @Test
    fun `touching a hidden bar does not reveal it`() {
        assertFalse(shown(true, detail, BottomBarReveal().touched(nowMillis = 1_000L), now = 1_000L))
    }

    @Test
    fun `a tap outside the bar or a scroll down (the shell calls hide for both) hides it`() {
        val hidden = BottomBarReveal().reveal(1_000L).hide()
        assertFalse(shown(true, detail, hidden, now = 1_500L))
    }

    @Test
    fun `hiding when nothing is revealed changes nothing`() {
        assertEquals(BottomBarReveal(), BottomBarReveal().hide())
    }

    @Test
    fun `a reveal never makes Home or the default mode different`() {
        val revealed = BottomBarReveal().reveal(0L)
        assertTrue(shown(true, AppDestination.Home, revealed, 0L))
        assertTrue(shown(false, detail, revealed, 0L))
    }

    @Test
    fun `a page change ends the reveal`() {
        assertFalse(BottomBarReveal().reveal(0L).onPageChanged().isRevealed(nowMillis = 1L))
    }

    @Test
    fun `touching the bar after the 4 seconds are over does not bring it back`() {
        val expired = BottomBarReveal().reveal(nowMillis = 1_000L)
        val touchedLate = expired.touched(nowMillis = 6_000L)
        assertFalse(shown(true, detail, touchedLate, now = 6_000L))
        assertFalse(shown(true, detail, touchedLate, now = 6_001L))
    }

    @Test
    fun `revealing twice restarts the 4 seconds`() {
        val twice = BottomBarReveal().reveal(nowMillis = 1_000L).reveal(nowMillis = 4_000L)
        assertTrue(shown(true, detail, twice, now = 7_999L))
        assertFalse(shown(true, detail, twice, now = 8_000L))
    }

    @Test
    fun `a page change on a state that was never revealed changes nothing`() {
        assertEquals(BottomBarReveal(), BottomBarReveal().onPageChanged())
    }
}
