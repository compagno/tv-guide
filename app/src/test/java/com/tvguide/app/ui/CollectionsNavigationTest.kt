package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Navigation for collections: the Collections page and one collection's details page belong to More, are saved as
 * text, and a details page of a collection that no longer exists is dropped.
 */
class CollectionsNavigationTest {
    private val silo = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))

    @Test
    fun `the Collections page and a collection page highlight More`() {
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.Collections))
        assertEquals(TopLevelItem.MORE, TopLevelItem.of(AppDestination.CollectionDetail(5L)))
    }

    @Test
    fun `More keeps Home underneath the Collections page so Back goes home`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections)
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections), stack.entries)
    }

    @Test
    fun `opening a collection stacks it on the Collections page and Back returns to the list`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(5L))
        assertEquals(AppDestination.CollectionDetail(5L), stack.current)
        assertEquals(AppDestination.Collections, stack.back()!!.current)
    }

    @Test
    fun `a title opened from a collection returns to that collection`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections)
            .open(AppDestination.CollectionDetail(5L)).open(silo)
        assertEquals(AppDestination.CollectionDetail(5L), stack.back()!!.current)
    }

    @Test
    fun `the bottom navigation is still shown on both collection pages`() {
        assertTrue(NavigationStack().open(AppDestination.Collections).showsNavigation)
        assertTrue(NavigationStack().open(AppDestination.Collections).open(AppDestination.CollectionDetail(1L)).showsNavigation)
    }

    @Test
    fun `different collections are different destinations`() {
        val stack = NavigationStack().open(AppDestination.CollectionDetail(1L)).open(AppDestination.CollectionDetail(2L))
        assertEquals(3, stack.entries.size)
    }

    @Test
    fun `saving and restoring keeps the collection pages and their ids`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections)
            .open(AppDestination.CollectionDetail(42L)).open(silo)
        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `the saved texts are collections and collection colon id`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(42L))
        assertEquals(listOf("home", "collections", "collection:42"), stack.toSaved())
    }

    @Test
    fun `a saved collection entry with an unreadable id is dropped`() {
        val restored = NavigationStack.fromSaved(listOf("home", "collections", "collection:abc", "collection:"))
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections), restored.entries)
    }

    // --- collection no longer exists ---

    @Test
    fun `a details page of a collection that is gone is removed and the rest stays`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(5L))
        val result = stack.dropMissingCollections(existingIds = setOf(1L, 2L))
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections), result.entries)
    }

    @Test
    fun `a title opened on a deleted collection page stays open`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections)
            .open(AppDestination.CollectionDetail(5L)).open(silo)
        val result = stack.dropMissingCollections(existingIds = emptySet())
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections, silo), result.entries)
    }

    @Test
    fun `a collection that still exists is kept and the same stack is returned`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(5L))
        assertSame(stack, stack.dropMissingCollections(existingIds = setOf(5L)))
    }

    @Test
    fun `while the collections are still loading nothing is removed`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(5L))
        assertSame(stack, stack.dropMissingCollections(existingIds = null))
    }
}
