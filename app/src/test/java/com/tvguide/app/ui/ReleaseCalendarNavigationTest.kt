package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Release calendar page: reached from More only, highlights More, Back goes home, survives process death. */
class ReleaseCalendarNavigationTest {
    @Test
    fun `the page belongs to More`() {
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.ReleaseCalendar))
    }

    @Test
    fun `More keeps Home underneath the page so Back goes home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.ReleaseCalendar)
        assertEquals(listOf(AppDestination.Home, AppDestination.ReleaseCalendar), stack.entries)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `a title opened from the calendar returns to the calendar`() {
        val silo = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))
        val stack = NavigationStack().selectTopLevel(AppDestination.ReleaseCalendar).open(silo)
        assertEquals(AppDestination.ReleaseCalendar, stack.back()!!.current)
    }

    @Test
    fun `the saved text is release_calendar and restores to the same stack`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.ReleaseCalendar)
        assertEquals(listOf("home", "release_calendar"), stack.toSaved())
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }
}
