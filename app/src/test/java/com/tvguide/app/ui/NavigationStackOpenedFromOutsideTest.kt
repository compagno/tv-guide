package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A title opened from the home widget: Home underneath, the detail on top, Back goes Home and then leaves the app. */
class NavigationStackOpenedFromOutsideTest {
    private val ref = TitleRef("tt1", TitleKind.TV)

    @Test
    fun `the stack is Home then the detail`() {
        val stack = NavigationStack.openedFromOutside(ref, openId = 7)
        assertEquals(listOf(AppDestination.Home, AppDestination.Detail(ref, 7)), stack.entries)
    }

    @Test
    fun `Back from the detail goes Home and Back again leaves the app`() {
        val home = NavigationStack.openedFromOutside(ref, openId = 1).back()
        assertEquals(AppDestination.Home, home?.current)
        assertNull(home?.back())
    }
}
