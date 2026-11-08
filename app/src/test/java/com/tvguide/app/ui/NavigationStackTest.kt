package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Back stack rules, including the detail screen (hides navigation, Back returns where the user came from). */
class NavigationStackTest {
    private val silo = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))
    private val coraline = AppDestination.Detail(TitleRef("tt2", TitleKind.MOVIE))

    @Test
    fun `starts on Home with navigation visible`() {
        val stack = NavigationStack()
        assertEquals(AppDestination.Home, stack.current)
        assertTrue(stack.showsNavigation)
    }

    @Test
    fun `opening a title shows detail and hides navigation`() {
        val stack = NavigationStack().open(silo)
        assertEquals(silo, stack.current)
        assertFalse(stack.showsNavigation)
    }

    @Test
    fun `back from detail returns to the screen that opened it`() {
        val fromHome = NavigationStack().open(silo).back()!!
        assertEquals(AppDestination.Home, fromHome.current)

        val fromLiked = NavigationStack().selectTopLevel(AppDestination.Liked).open(silo).back()!!
        assertEquals(AppDestination.Liked, fromLiked.current)

        val fromSeeAll = NavigationStack().open(AppDestination.SeeAllTop).open(silo).back()!!
        assertEquals(AppDestination.SeeAllTop, fromSeeAll.current)
    }

    @Test
    fun `a similar title replaces the open detail so back skips it`() {
        val stack = NavigationStack().open(silo).open(coraline)
        assertEquals(listOf<AppDestination>(AppDestination.Home, coraline), stack.entries)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `a chain of similar titles still needs only one back to leave the detail screens`() {
        val stack = NavigationStack().open(silo).open(coraline).open(AppDestination.Detail(TitleRef("tt3", TitleKind.TV), 3))
        assertEquals(2, stack.entries.size)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `a similar title opened from Liked goes back to Liked`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).open(silo).open(coraline)
        assertEquals(coraline, stack.current)
        assertEquals(AppDestination.Liked, stack.back()!!.current)
    }

    @Test
    fun `a similar title opened from a see all list goes back to that list`() {
        val stack = NavigationStack().open(AppDestination.SeeAllTop).open(silo).open(coraline)
        assertEquals(AppDestination.SeeAllTop, stack.back()!!.current)
    }

    @Test
    fun `opening the same detail twice in a row does not stack it twice`() {
        val stack = NavigationStack().open(silo).open(silo)
        assertEquals(AppDestination.Home, stack.back()!!.current) // one Back is enough
    }

    @Test
    fun `a double tap on the same similar title keeps the first opening`() {
        val first = NavigationStack().open(silo).open(coraline)
        val doubleTap = first.open(AppDestination.Detail(coraline.ref, openId = 9))
        assertEquals(first, doubleTap) // the second tap does not restart the screen (new openId)
    }

    @Test
    fun `tapping the title that is already open does nothing`() {
        val stack = NavigationStack().open(silo)
        assertEquals(stack, stack.open(AppDestination.Detail(silo.ref, openId = 5)))
    }

    @Test
    fun `a replaced detail survives saving and restoring with its open id`() {
        val stack = NavigationStack().open(silo).open(AppDestination.Detail(coraline.ref, openId = 4))
        val restored = NavigationStack.fromSaved(stack.toSaved())
        assertEquals(stack, restored)
        assertEquals(AppDestination.Home, restored.back()!!.current)
    }

    @Test
    fun `a title seen only on another tab is pushed normally`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).open(silo)
        assertEquals(listOf<AppDestination>(AppDestination.Home, AppDestination.Liked, silo), stack.entries)
    }

    @Test
    fun `Liked tab keeps Home underneath so back goes to Home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked)
        assertEquals(AppDestination.Liked, stack.current)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `the Home tab clears everything above Home`() {
        val stack = NavigationStack().open(AppDestination.SeeAllTop).selectTopLevel(AppDestination.Home)
        assertEquals(listOf<AppDestination>(AppDestination.Home), stack.entries)
    }

    @Test
    fun `back on Home leaves the app`() {
        assertNull(NavigationStack().back())
    }

    @Test
    fun `saving and restoring gives the same stack`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).open(silo).open(coraline)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `every kind of screen survives saving`() {
        val stack = NavigationStack().open(AppDestination.SeeAllBecause("tt5")).open(AppDestination.SeeAllTop).open(silo)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `unreadable saved entries are dropped and an empty result is Home`() {
        val restored = NavigationStack.fromSaved(listOf("home", "garbage", "detail:NOT_A_KIND:tt1", "detail:TV:tt1"))
        assertEquals(listOf(AppDestination.Home, silo), restored.entries)

        assertEquals(NavigationStack(), NavigationStack.fromSaved(emptyList()))
        assertEquals(NavigationStack(), NavigationStack.fromSaved(listOf("garbage")))
    }

    @Test
    fun `a restored stack always starts with Home`() {
        val restored = NavigationStack.fromSaved(listOf("detail:TV:tt1"))
        assertEquals(AppDestination.Home, restored.entries.first())
        assertEquals(silo, restored.current)
    }

    // ---- Liked and Watch later pages (feature lists-and-polish) ----

    @Test
    fun `Watch later tab keeps Home underneath so back goes to Home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.WatchLater)
        assertEquals(AppDestination.WatchLater, stack.current)
        assertEquals(AppDestination.Home, stack.back()!!.current)
        assertTrue(stack.showsNavigation)
    }

    @Test
    fun `switching from Liked to Watch later replaces the page instead of stacking it`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).selectTopLevel(AppDestination.WatchLater)
        assertEquals(listOf<AppDestination>(AppDestination.Home, AppDestination.WatchLater), stack.entries)
    }

    @Test
    fun `a detail opened from Watch later goes back to Watch later`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.WatchLater).open(silo)
        assertEquals(AppDestination.WatchLater, stack.back()!!.current)
    }

    @Test
    fun `Liked and Watch later survive saving as different screens`() {
        val liked = NavigationStack().selectTopLevel(AppDestination.Liked)
        val later = NavigationStack().selectTopLevel(AppDestination.WatchLater)
        assertEquals(liked, NavigationStack.fromSaved(liked.toSaved()))
        assertEquals(later, NavigationStack.fromSaved(later.toSaved()))
        assertNotEquals(liked.toSaved(), later.toSaved())
    }

    @Test
    fun `a stack saved by the old app with my_list restores as Liked`() {
        // Old versions saved the Liked page as "my_list"; a restored stack must not lose it.
        val restored = NavigationStack.fromSaved(listOf("home", "my_list"))
        assertEquals(listOf<AppDestination>(AppDestination.Home, AppDestination.Liked), restored.entries)
    }

    @Test
    fun `the see all page of a Because you liked row remembers which liked title it belongs to`() {
        val stack = NavigationStack().open(AppDestination.SeeAllBecause("tt77")).open(silo)
        val restored = NavigationStack.fromSaved(stack.toSaved())
        assertEquals(stack, restored)
        assertEquals(AppDestination.SeeAllBecause("tt77"), restored.back()!!.current)
    }

    @Test
    fun `see all pages of two different liked titles are different screens`() {
        val stack = NavigationStack().open(AppDestination.SeeAllBecause("tt1")).open(AppDestination.SeeAllBecause("tt2"))
        assertEquals(3, stack.entries.size)
    }

    @Test
    fun `a saved see all because entry without an id is dropped and the rest is kept`() {
        val restored = NavigationStack.fromSaved(listOf("home", "see_all_because:", "see_all_because", "detail:TV:tt1"))
        assertEquals(listOf(AppDestination.Home, silo), restored.entries)
    }

    @Test
    fun `liked title ids containing a colon or a slash survive saving`() {
        val colon = AppDestination.SeeAllBecause("tv:123")
        val slash = AppDestination.SeeAllBecause("movie/a:b/c")
        val stack = NavigationStack().open(colon).open(slash)
        val restored = NavigationStack.fromSaved(stack.toSaved())
        assertEquals(listOf<AppDestination>(AppDestination.Home, colon, slash), restored.entries)
    }

    @Test
    fun `the For you see all page survives saving and restoring`() {
        val stack = NavigationStack().open(AppDestination.SeeAllForYou)
        assertEquals(listOf("home", "see_all_for_you"), stack.toSaved())
        assertEquals(listOf(AppDestination.Home, AppDestination.SeeAllForYou), NavigationStack.fromSaved(stack.toSaved()).entries)
    }
}
