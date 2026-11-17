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
 * The More menu with Collections (design docs/designs/collections): order Disliked (hidden at 0), Collections
 * (subtitle "N collections" or "None yet"), Export and import (subtitle "Lists and collections").
 */
@RunWith(RobolectricTestRunner::class)
abstract class MoreMenuCollectionsTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected abstract val asPopup: Boolean

    private fun showMenu(
        dislikedCount: Int = 0,
        collectionCount: Int = 0,
        onOpenCollections: () -> Unit = {},
        onOpenExportImport: () -> Unit = {},
    ) {
        compose.setContent {
            TvGuideTheme {
                MoreMenu(
                    asPopup = asPopup, dislikedCount = dislikedCount, collectionCount = collectionCount, onDismiss = {},
                    onOpenDisliked = {}, onOpenCollections = onOpenCollections, onOpenExportImport = onOpenExportImport, onOpenSettings = {}, onOpenReleaseCalendar = {},
                )
            }
        }
    }

    private fun topOf(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun tap(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }

    @Test
    fun `the order is Disliked, Collections, Export and import`() {
        showMenu(dislikedCount = 3, collectionCount = 2)
        assertTrue(topOf("Disliked") < topOf("Collections"))
        assertTrue(topOf("Collections") < topOf("Export and import"))
    }

    @Test
    fun `Collections is listed even when nothing is disliked`() {
        showMenu(dislikedCount = 0, collectionCount = 2)
        compose.onAllNodesWithText("Disliked").assertCountEquals(0)
        compose.onNodeWithText("Collections").assertExists()
        assertTrue(topOf("Collections") < topOf("Export and import"))
    }

    @Test
    fun `the subtitle counts the collections`() {
        showMenu(collectionCount = 4)
        compose.onNodeWithText("4 collections").assertExists()
    }

    @Test
    fun `one collection says 1 collection`() {
        showMenu(collectionCount = 1)
        compose.onNodeWithText("1 collection").assertExists()
        compose.onAllNodesWithText("1 collections").assertCountEquals(0)
    }

    @Test
    fun `no collections says None yet`() {
        showMenu(collectionCount = 0)
        compose.onNodeWithText("None yet").assertExists()
    }

    @Test
    fun `Export and import has the subtitle Lists and collections`() {
        showMenu()
        compose.onNodeWithText("Lists and collections").assertExists()
    }

    @Test
    fun `tapping Collections opens that page and not Export and import`() {
        var collections = 0
        var export = 0
        showMenu(collectionCount = 1, onOpenCollections = { collections++ }, onOpenExportImport = { export++ })
        tap("Collections")
        assertEquals(1, collections)
        assertEquals(0, export)
    }
}

/** Phone: bottom sheet. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MoreMenuCollectionsSheetTest : MoreMenuCollectionsTestBase() {
    override val asPopup = false
}

/** Tablet landscape: popup beside the rail. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class MoreMenuCollectionsPopupTest : MoreMenuCollectionsTestBase() {
    override val asPopup = true
}

/** The app frame passes the collection count to the menu, opens the pages and highlights More on them. */
@RunWith(RobolectricTestRunner::class)
abstract class AppShellCollectionsTestBase {
    @get:Rule
    val compose = createComposeRule()

    private fun show(stack: NavigationStack, collectionCount: Int, existingCollectionIds: Set<Long>? = null, onChange: (NavigationStack) -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                AppShell(
                    stack, onChange, dislikedCount = 0, collectionCount = collectionCount,
                    existingCollectionIds = existingCollectionIds,
                ) { destination -> Text("showing ${destination::class.simpleName}") }
            }
        }
    }

    @Test
    fun `the More menu shows the count and opens the Collections page`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack(), collectionCount = 3) { changes += it }
        compose.onAllNodesWithText("More").onFirst().performClick()
        compose.onNodeWithText("3 collections").assertExists()
        compose.onNodeWithText("Collections").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections), changes.single().entries)
    }

    @Test
    fun `on the Collections page More is the selected item`() {
        show(NavigationStack().selectTopLevel(AppDestination.Collections), collectionCount = 1)
        compose.onNode(isSelectable() and hasText("More")).assertExists()
    }

    @Test
    fun `a saved collection page of a deleted collection is dropped by the shell`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(9L))
        val changes = mutableListOf<NavigationStack>()
        show(stack, collectionCount = 0, existingCollectionIds = emptySet()) { changes += it }
        compose.waitForIdle()
        assertEquals(listOf(AppDestination.Home, AppDestination.Collections), changes.last().entries)
    }

    @Test
    fun `while the collections load the shell keeps the page`() {
        val stack = NavigationStack().selectTopLevel(AppDestination.Collections).open(AppDestination.CollectionDetail(9L))
        val changes = mutableListOf<NavigationStack>()
        show(stack, collectionCount = 0, existingCollectionIds = null) { changes += it }
        compose.waitForIdle()
        assertTrue(changes.isEmpty())
    }
}

/** Phone portrait (bottom bar). */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class AppShellCollectionsPhoneTest : AppShellCollectionsTestBase()

/** Tablet landscape (rail). */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class AppShellCollectionsTabletTest : AppShellCollectionsTestBase()
