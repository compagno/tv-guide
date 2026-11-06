package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

        val fromMyList = NavigationStack().selectTopLevel(AppDestination.MyList).open(silo).back()!!
        assertEquals(AppDestination.MyList, fromMyList.current)

        val fromSeeAll = NavigationStack().open(AppDestination.SeeAllTop).open(silo).back()!!
        assertEquals(AppDestination.SeeAllTop, fromSeeAll.current)
    }

    @Test
    fun `a similar title opens on top and back returns to the first detail`() {
        val stack = NavigationStack().open(silo).open(coraline)
        assertEquals(coraline, stack.current)
        assertEquals(silo, stack.back()!!.current)
    }

    @Test
    fun `opening the same detail twice in a row does not stack it twice`() {
        val stack = NavigationStack().open(silo).open(silo)
        assertEquals(AppDestination.Home, stack.back()!!.current) // one Back is enough
    }

    @Test
    fun `opening a title that is already in the stack goes back to it instead of growing the stack`() {
        val stack = NavigationStack().open(silo).open(coraline).open(AppDestination.Detail(silo.ref, openId = 7))
        assertEquals(listOf<AppDestination>(AppDestination.Home, silo), stack.entries)
        assertEquals(silo, stack.current) // the original entry (and its state) is kept
    }

    @Test
    fun `opening a title that is not in the stack still pushes it`() {
        val stack = NavigationStack().open(silo).open(coraline)
        assertEquals(listOf<AppDestination>(AppDestination.Home, silo, coraline), stack.entries)
    }

    @Test
    fun `a title seen only on another tab is pushed normally`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.MyList).open(silo)
        assertEquals(listOf<AppDestination>(AppDestination.Home, AppDestination.MyList, silo), stack.entries)
    }

    @Test
    fun `My List tab keeps Home underneath so back goes to Home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.MyList)
        assertEquals(AppDestination.MyList, stack.current)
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
        val stack = NavigationStack().selectTopLevel(AppDestination.MyList).open(silo).open(coraline)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `every kind of screen survives saving`() {
        val stack = NavigationStack().open(AppDestination.SeeAllSuggested).open(AppDestination.SeeAllTop).open(silo)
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
}
