package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Disliked page is reached from the More menu, like the Export and import page (design detail-disliked-liked-row, part 2). */
class DislikedNavigationTest {
    private val detail = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))
    private val onPage = NavigationStack().selectTopLevel(AppDestination.Disliked)

    @Test
    fun `opening the page from More gives Home then Disliked`() {
        assertEquals(listOf(AppDestination.Home, AppDestination.Disliked), onPage.entries)
    }

    @Test
    fun `the bottom bar or rail stays visible on the page`() {
        assertTrue(onPage.showsNavigation)
    }

    @Test
    fun `More stays highlighted on the page`() {
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.Disliked))
    }

    @Test
    fun `back from the page returns to the previous screen`() {
        assertEquals(AppDestination.Home, onPage.back()!!.current)
    }

    @Test
    fun `choosing Liked from the page replaces it instead of stacking`() {
        assertEquals(listOf(AppDestination.Home, AppDestination.Liked), onPage.selectTopLevel(AppDestination.Liked).entries)
    }

    @Test
    fun `a title opened from the page returns to the page on back`() {
        assertEquals(AppDestination.Disliked, onPage.open(detail).back()!!.current)
    }

    @Test
    fun `the page survives being saved and restored as text`() {
        assertEquals(listOf("home", "disliked"), onPage.toSaved())
        assertEquals(onPage, NavigationStack.fromSaved(onPage.toSaved()))
    }

    @Test
    fun `a detail opened from the page is restored on top of it`() {
        val stack = onPage.open(detail)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    // ---- leaving the page when the last dislike is gone ----

    @Test
    fun `no disliked titles left while on the page goes back to the screen before it`() {
        assertEquals(listOf(AppDestination.Home), onPage.leaveDislikedPageIfNoneLeft(dislikedCount = 0).entries)
    }

    @Test
    fun `the detail opened on the page stays open and only the page is dropped from under it`() {
        val fromLiked = NavigationStack().selectTopLevel(AppDestination.Liked).open(AppDestination.Disliked).open(detail)
        assertEquals(
            listOf(AppDestination.Home, AppDestination.Liked, detail),
            fromLiked.leaveDislikedPageIfNoneLeft(dislikedCount = 0).entries,
        )
    }

    @Test
    fun `back from the kept detail goes to where the page was opened from`() {
        val fromLiked = NavigationStack().selectTopLevel(AppDestination.Liked).open(AppDestination.Disliked).open(detail)
        val afterLeaving = fromLiked.leaveDislikedPageIfNoneLeft(dislikedCount = 0)
        assertEquals(detail, afterLeaving.current)
        assertEquals(AppDestination.Liked, afterLeaving.back()!!.current)
    }

    @Test
    fun `the detail on the page opened from More keeps showing and back then goes Home`() {
        val stack = onPage.open(detail).leaveDislikedPageIfNoneLeft(dislikedCount = 0)
        assertEquals(listOf(AppDestination.Home, detail), stack.entries)
        assertEquals(AppDestination.Home, stack.back()!!.current)
    }

    @Test
    fun `while titles are left the stack is unchanged`() {
        assertSame(onPage, onPage.leaveDislikedPageIfNoneLeft(dislikedCount = 1))
    }

    @Test
    fun `an unknown count (still loading) never leaves the page`() {
        assertSame(onPage, onPage.leaveDislikedPageIfNoneLeft(dislikedCount = null))
    }

    @Test
    fun `without the page in the stack nothing changes even at zero`() {
        val stack = NavigationStack().open(detail)
        assertSame(stack, stack.leaveDislikedPageIfNoneLeft(dislikedCount = 0))
    }
}
