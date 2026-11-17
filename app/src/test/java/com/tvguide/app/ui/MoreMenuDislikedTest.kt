package com.tvguide.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The "Disliked" entry of the More menu (design detail-disliked-liked-row, part 2): first in the list, thumb-down tile,
 * subtitle with the count, hidden when nothing is disliked. Run as bottom sheet (phone) and as popup (rail layouts).
 */
@RunWith(RobolectricTestRunner::class)
abstract class MoreMenuDislikedTestBase {
    @get:Rule
    val compose = createComposeRule()

    /** True for the layout that shows the menu as a popup beside the rail. */
    protected abstract val asPopup: Boolean

    private fun tap(text: String) = compose.tapItem(text)

    private fun showMenu(dislikedCount: Int, onOpenDisliked: () -> Unit = {}, onOpenExportImport: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                MoreMenu(
                    asPopup = asPopup, dislikedCount = dislikedCount, collectionCount = 0, onDismiss = {},
                    onOpenDisliked = onOpenDisliked, onOpenCollections = {}, onOpenExportImport = onOpenExportImport, onOpenSettings = {}, onOpenReleaseCalendar = {},
                )
            }
        }
    }

    private fun topOf(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `Disliked is listed first, above Export and import`() {
        showMenu(dislikedCount = 6)
        assertTrue(topOf("Disliked") < topOf("Export and import"))
    }

    @Test
    fun `the subtitle counts the disliked titles`() {
        showMenu(dislikedCount = 6)
        compose.onNodeWithText("6 titles").assertExists()
    }

    @Test
    fun `one disliked title says 1 title, not 1 titles`() {
        showMenu(dislikedCount = 1)
        compose.onNodeWithText("1 title").assertExists()
        compose.onAllNodesWithText("1 titles").assertCountEquals(0)
    }

    @Test
    fun `with nothing disliked the entry is not shown but Export and import still is`() {
        showMenu(dislikedCount = 0)
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
        compose.onNodeWithText("Export and import").assertExists()
    }

    @Test
    fun `tapping Disliked opens the page and not Export and import`() {
        var disliked = 0
        var export = 0
        showMenu(dislikedCount = 2, onOpenDisliked = { disliked++ }, onOpenExportImport = { export++ })
        tap("Disliked")
        assertEquals(1, disliked)
        assertEquals(0, export)
    }

    @Test
    fun `tapping Export and import still opens that page`() {
        var export = 0
        showMenu(dislikedCount = 2, onOpenExportImport = { export++ })
        tap("Export and import")
        assertEquals(1, export)
    }
}

/** Phone: the menu is a bottom sheet. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MoreMenuDislikedSheetTest : MoreMenuDislikedTestBase() {
    override val asPopup = false
}

/** Tablet landscape: the menu is a popup beside the rail. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class MoreMenuDislikedPopupTest : MoreMenuDislikedTestBase() {
    override val asPopup = true
}

/** The app frame passes the count to the menu and opens the page; More is highlighted on it. */
@RunWith(RobolectricTestRunner::class)
abstract class AppShellDislikedTestBase {
    @get:Rule
    val compose = createComposeRule()

    private fun show(stack: NavigationStack, dislikedCount: Int?, onChange: (NavigationStack) -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                AppShell(stack, onChange, dislikedCount = dislikedCount, collectionCount = 0, existingCollectionIds = null) { destination -> Text("showing ${destination::class.simpleName}") }
            }
        }
    }

    private fun tap(text: String) = compose.tapItem(text)

    private fun openMore() = compose.onAllNodesWithText("More").onFirst().performClick()

    @Test
    fun `the More menu lists Disliked with its count and opens the page`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack(), dislikedCount = 3) { changes += it }
        openMore()
        compose.onNodeWithText("3 titles").assertExists()
        tap("Disliked")
        assertEquals(listOf(AppDestination.Home, AppDestination.Disliked), changes.single().entries)
    }

    @Test
    fun `the More menu has no Disliked entry at zero`() {
        show(NavigationStack(), dislikedCount = 0)
        openMore()
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `while the count is still loading the entry is hidden`() {
        show(NavigationStack(), dislikedCount = null)
        openMore()
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
    }

    @Test
    fun `an unknown count on the Disliked page never leaves it`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack().selectTopLevel(AppDestination.Disliked), dislikedCount = null) { changes += it }
        compose.waitForIdle()
        assertTrue(changes.isEmpty())
        compose.onNodeWithText("showing Disliked").assertExists()
    }

    @Test
    fun `a count above zero on the Disliked page stays on it`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack().selectTopLevel(AppDestination.Disliked), dislikedCount = 1) { changes += it }
        compose.waitForIdle()
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `a count of zero on the Disliked page takes the shell back to Home`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack().selectTopLevel(AppDestination.Disliked), dislikedCount = 0) { changes += it }
        compose.waitForIdle()
        assertEquals(listOf(AppDestination.Home), changes.last().entries)
    }

    @Test
    fun `a count of zero with a detail open on the page keeps the detail and drops the page`() {
        val detail = AppDestination.Detail(com.tvguide.app.domain.detail.TitleRef("tt1", com.tvguide.app.domain.model.TitleKind.TV))
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack().selectTopLevel(AppDestination.Disliked).open(detail), dislikedCount = 0) { changes += it }
        compose.waitForIdle()
        assertEquals(listOf(AppDestination.Home, detail), changes.last().entries)
    }

    @Test
    fun `a count of zero elsewhere changes nothing`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack(), dislikedCount = 0) { changes += it }
        compose.waitForIdle()
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `on the Disliked page More is the selected item`() {
        show(NavigationStack().selectTopLevel(AppDestination.Disliked), dislikedCount = 2)
        compose.onNode(isSelectable() and hasText("More")).assertExists()
        compose.onAllNodes(isSelectable() and hasText("Home") and androidx.compose.ui.test.isNotSelected()).assertCountEquals(1)
    }
}

/** Phone portrait (bottom bar). */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class AppShellDislikedPhoneTest : AppShellDislikedTestBase()

/** Tablet landscape (rail). */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class AppShellDislikedTabletTest : AppShellDislikedTestBase()

/**
 * Activates the menu item through its click action. A real touch does not reach the bottom sheet's separate window
 * in the Robolectric test environment (the popup works), so the semantic click action is used for both menus.
 */
private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.tapItem(text: String) {
    onNodeWithText(text).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
}
