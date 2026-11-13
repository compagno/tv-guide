package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Settings page: belongs to More. Stack rules only: `open` stacks it on the current page. The shell itself opens it
 * with `selectTopLevel` (like Disliked), so there Back goes to Home.
 */
class NavigationStackSettingsTest {
    private val detail = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))

    @Test
    fun `opening Settings stacks it on the current page`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).open(AppDestination.Settings)
        assertEquals(listOf(AppDestination.Home, AppDestination.Liked, AppDestination.Settings), stack.entries)
    }

    @Test
    fun `Back from Settings returns to the page it was opened from`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Liked).open(AppDestination.Settings)
        assertEquals(AppDestination.Liked, stack.back()!!.current)
    }

    @Test
    fun `Settings opened from Home goes back to Home and then leaves the app`() {
        val stack = NavigationStack().open(AppDestination.Settings)
        assertEquals(AppDestination.Home, stack.back()!!.current)
        assertNull(stack.back()!!.back())
    }

    @Test
    fun `regression guard, already green - opening Settings twice does not stack it twice`() {
        val once = NavigationStack().open(AppDestination.Settings)
        assertEquals(once, once.open(AppDestination.Settings))
    }

    @Test
    fun `Settings highlights More`() {
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.Settings))
    }

    @Test
    fun `Settings survives being saved and restored`() {
        val stack = NavigationStack().open(AppDestination.Settings)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `tapping Home from deep in a stack pops straight to Home`() {
        val deep = NavigationStack().selectTopLevel(AppDestination.Liked).open(detail).open(AppDestination.Settings)
        assertEquals(listOf(AppDestination.Home), deep.selectTopLevel(AppDestination.Home).entries)
    }

    @Test
    fun `regression guard, already green - tapping the tab that is already open returns the same stack`() {
        val liked = NavigationStack().selectTopLevel(AppDestination.Liked)
        assertEquals(liked, liked.selectTopLevel(AppDestination.Liked))
        assertEquals(NavigationStack(), NavigationStack().selectTopLevel(AppDestination.Home))
    }
}
