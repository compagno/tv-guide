package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Export and import page is reached from the More item; the bottom bar / rail stays visible on it. */
class ExportImportNavigationTest {
    @Test
    fun `the page keeps the navigation visible`() {
        assertTrue(NavigationStack().selectTopLevel(AppDestination.ExportImport).showsNavigation)
    }

    @Test
    fun `back from the page returns to Home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.ExportImport)
        assertEquals(AppDestination.ExportImport, stack.current)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `choosing another item from the page replaces it instead of stacking`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.ExportImport).selectTopLevel(AppDestination.Liked)
        assertEquals(listOf(AppDestination.Home, AppDestination.Liked), stack.entries)
    }

    @Test
    fun `the page survives being saved and restored`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.ExportImport)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `an unknown saved entry still restores the rest`() {
        val restored = NavigationStack.fromSaved(listOf("home", "export_import", "from_the_future"))
        assertEquals(listOf(AppDestination.Home, AppDestination.ExportImport), restored.entries)
    }

    @Test
    fun `More is the highlighted item on the page`() {
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.ExportImport))
        assertEquals(TopLevelItem.HOME, TopLevelItem.of(AppDestination.Home))
        assertEquals(TopLevelItem.LIKED, TopLevelItem.of(AppDestination.Liked))
        assertEquals(TopLevelItem.WATCH_LATER, TopLevelItem.of(AppDestination.WatchLater))
    }

    @Test
    fun `detail and see all screens have no highlighted item of their own`() {
        assertEquals(null, TopLevelItem.of(AppDestination.Detail(TitleRef("tt1", TitleKind.TV))))
    }
}
