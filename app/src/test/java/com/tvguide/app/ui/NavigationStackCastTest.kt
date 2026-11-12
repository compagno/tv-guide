package com.tvguide.app.ui

import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Back stack rules of the Cast page: Home > Detail > Cast > Detail, Similar, and a person already in the stack. */
class NavigationStackCastTest {
    private val showA = AppDestination.Detail(TitleRef("tt1", TitleKind.TV), openId = 1)
    private val showB = AppDestination.Detail(TitleRef("tt2", TitleKind.TV), openId = 2)
    private val showC = AppDestination.Detail(TitleRef("tt3", TitleKind.TV), openId = 3)
    private val emilia = PersonRef("Emilia Clarke", tvMazeId = 14079L, photoUrl = "https://x/e.jpg")
    private val peter = PersonRef("Peter Dinklage", tvMazeId = 14072L)
    private val castOfEmilia = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV))
    private val castOfPeter = AppDestination.Cast(peter, TitleRef("tt2", TitleKind.TV))

    private fun stackOf(vararg destinations: AppDestination) =
        destinations.fold(NavigationStack()) { stack, destination -> stack.open(destination) }

    @Test
    fun `the Cast page hides the bottom bar and rail like the detail screen`() {
        assertFalse(stackOf(showA, castOfEmilia).showsNavigation)
    }

    @Test
    fun `Back walks Cast then Detail then Home`() {
        val stack = stackOf(showA, castOfEmilia, showB)
        val afterOne = stack.back()!!
        assertEquals(castOfEmilia, afterOne.current)
        val afterTwo = afterOne.back()!!
        assertEquals(showA, afterTwo.current)
        assertEquals(AppDestination.Home, afterTwo.back()!!.current)
        assertNull(afterTwo.back()!!.back())
    }

    @Test
    fun `a title opened from the Cast page is pushed on top of it`() {
        val stack = stackOf(showA, castOfEmilia, showB)
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia, showB), stack.entries)
    }

    @Test
    fun `a Similar tap on the top detail replaces only that detail and keeps the Cast page`() {
        val stack = stackOf(showA, castOfEmilia, showB).open(showC)
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia, showC), stack.entries)
    }

    @Test
    fun `a title opened from the Cast page does not replace the detail under the Cast page`() {
        val stack = stackOf(showA, castOfEmilia).open(showA.copy(openId = 9))
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia, showA.copy(openId = 9)), stack.entries)
    }

    @Test
    fun `a cast member opened from the top detail is pushed`() {
        val stack = stackOf(showA, castOfEmilia, showB).open(castOfPeter)
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia, showB, castOfPeter), stack.entries)
    }

    @Test
    fun `a cast member already in the stack pops back to that page instead of stacking again`() {
        val stack = stackOf(showA, castOfEmilia, showB, castOfPeter, showC).open(castOfEmilia)
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia), stack.entries)
    }

    @Test
    fun `the person is the same when only the origin title differs`() {
        val sameEmiliaFromElsewhere = AppDestination.Cast(emilia, TitleRef("tt99", TitleKind.MOVIE))
        val stack = stackOf(showA, castOfEmilia, showB).open(sameEmiliaFromElsewhere)
        assertEquals(listOf(AppDestination.Home, showA, castOfEmilia), stack.entries)
    }

    @Test
    fun `a person known only by name matches by name ignoring case`() {
        val byName = AppDestination.Cast(PersonRef("Ann Actor"), TitleRef("tt1", TitleKind.TV))
        val again = AppDestination.Cast(PersonRef("ann actor"), TitleRef("tt2", TitleKind.TV))
        val stack = stackOf(showA, byName, showB).open(again)
        assertEquals(listOf(AppDestination.Home, showA, byName), stack.entries)
    }

    @Test
    fun `a name only person and a TVmaze person of the same name are different pages`() {
        val byName = AppDestination.Cast(PersonRef("Emilia Clarke"), TitleRef("tt1", TitleKind.TV))
        val stack = stackOf(showA, castOfEmilia, showB).open(byName)
        assertEquals(5, stack.entries.size)
    }

    @Test
    fun `opening the Cast page that is already on top does nothing`() {
        val stack = stackOf(showA, castOfEmilia)
        assertSame(stack, stack.open(castOfEmilia))
    }

    @Test
    fun `the Cast page survives rotation and process death as saved text`() {
        val withPhoto = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV))
        val nameOnlyWithOddName = AppDestination.Cast(PersonRef("Zoe | Saldana: \"Z\" #1", null, null), TitleRef("tt5", TitleKind.MOVIE))
        val stack = stackOf(showA, withPhoto, showB, nameOnlyWithOddName)

        assertEquals(stack, NavigationStack.fromSaved(stack.toSaved()))
    }

    @Test
    fun `an unreadable saved Cast entry is dropped and the rest is kept`() {
        val restored = NavigationStack.fromSaved(listOf("home", "cast:garbage", showA.let { NavigationStack(listOf(AppDestination.Home, it)).toSaved().last() }))
        assertEquals(listOf(AppDestination.Home, showA), restored.entries)
    }

    @Test
    fun `tapping the already open title on a detail above a Cast page is ignored`() {
        val stack = stackOf(showA, castOfEmilia, showB)
        assertSame(stack, stack.open(showB.copy(openId = 99)))
    }

    @Test
    fun `Back after a Similar tap above a Cast page lands on the Cast page`() {
        val stack = stackOf(showA, castOfEmilia, showB).open(showC).back()!!
        assertEquals(castOfEmilia, stack.current)
    }

    @Test
    fun `each opening of a Cast page has its own ViewModel key and the id survives saved text`() {
        val first = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV), openId = 3)
        val second = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV), openId = 4)
        assertNotEquals(first.viewModelKey, second.viewModelKey)
        val restored = NavigationStack.fromSaved(stackOf(showA, first).toSaved()).current as AppDestination.Cast
        assertEquals(3, restored.openId)
        assertEquals(first.viewModelKey, restored.viewModelKey)
    }

    @Test
    fun `a Cast page opened again after Back is a new opening with a new key`() {
        val first = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV), openId = 1)
        val again = AppDestination.Cast(emilia, TitleRef("tt1", TitleKind.TV), openId = 2)
        val stack = stackOf(showA, first).back()!!.open(again)
        assertEquals(again, stack.current)
    }
}
