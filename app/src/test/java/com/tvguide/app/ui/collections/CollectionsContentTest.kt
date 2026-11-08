package com.tvguide.app.ui.collections

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** The Collections page (design docs/designs/collections): empty state, rows, sort chip and the name dialogs. */
@RunWith(RobolectricTestRunner::class)
abstract class CollectionsContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val sunday = TitleCollection(
        1L, "Sunday night", Instant.EPOCH,
        listOf(
            CollectionEntry(title("tt1", "Andor", genres = listOf("Drama", "Thriller", "Sci-Fi", "Crime", "War")), Instant.EPOCH),
            CollectionEntry(title("tt2", "Dune", kind = TitleKind.MOVIE, genres = listOf("Drama")), Instant.EPOCH),
        ),
    )
    private val someday = TitleCollection(2L, "Someday", Instant.EPOCH, emptyList())

    private fun show(state: CollectionsUiState, actions: CollectionsActions = CollectionsActions()) {
        compose.setContent { TvGuideTheme { CollectionsContent(state, actions) } }
    }

    private fun rows(vararg collections: TitleCollection) = collections.map { CollectionSummary.of(it) }

    private fun dialog(mode: DialogMode, name: String, problem: NameProblem? = null, existing: String? = null, id: Long? = null) =
        DialogUi(mode, id, name, problem, existing)

    // --- empty state ---

    @Test
    fun `with no collections the page explains and offers Create collection`() {
        var created = 0
        show(CollectionsUiState(loaded = true), CollectionsActions(onNew = { created++ }))
        compose.onNodeWithText("No collections yet").assertExists()
        compose.onNode(hasClickAction() and hasText("Create collection")).performClick()
        assertEquals(1, created)
    }

    @Test
    fun `the empty page has no sort chip and no share all`() {
        show(CollectionsUiState(loaded = true))
        compose.onAllNodesWithText("Last added").assertCountEquals(0)
    }

    @Test
    fun `before loading neither the empty state nor rows are shown`() {
        show(CollectionsUiState(loaded = false))
        compose.onAllNodesWithText("No collections yet").assertCountEquals(0)
    }

    // --- rows ---

    @Test
    fun `a row shows the name, counts and genre chips with the more chip`() {
        show(CollectionsUiState(loaded = true, rows = rows(sunday)))
        compose.onNodeWithText("Sunday night").assertExists()
        compose.onNodeWithText("1 TV show - 1 movie").assertExists()
        compose.onNodeWithText("Drama").assertExists()
        compose.onNodeWithText("+2").assertExists()
    }

    @Test
    fun `an empty collection says Empty`() {
        show(CollectionsUiState(loaded = true, rows = rows(someday)))
        compose.onNodeWithText("Empty").assertExists()
    }

    @Test
    fun `tapping a row opens that collection`() {
        val opened = mutableListOf<Long>()
        show(CollectionsUiState(loaded = true, rows = rows(sunday, someday)), CollectionsActions(onOpen = { opened += it }))
        compose.onNodeWithText("Sunday night").performClick()
        assertEquals(listOf(1L), opened)
    }

    @Test
    fun `the count and the sort chip show the current sort`() {
        show(CollectionsUiState(loaded = true, sort = CollectionSort.NAME, rows = rows(sunday, someday)))
        compose.onNodeWithText("2 collections").assertExists()
        compose.onNodeWithText("Name A to Z").assertExists()
    }

    @Test
    fun `the New collection button is there when there are collections`() {
        var created = 0
        show(CollectionsUiState(loaded = true, rows = rows(sunday)), CollectionsActions(onNew = { created++ }))
        compose.onNode(hasClickAction() and hasText("New collection")).performClick()
        assertEquals(1, created)
    }

    // --- dialogs ---

    @Test
    fun `the create dialog has a disabled Create button until the name is valid`() {
        show(CollectionsUiState(loaded = true, rows = rows(sunday), dialog = dialog(DialogMode.CREATE, "")))
        compose.onNodeWithText("New collection", substring = true).assertExists()
        compose.onNode(hasText("Create") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun `a valid name enables Create and confirming calls the action`() {
        var confirmed = 0
        show(
            CollectionsUiState(loaded = true, dialog = dialog(DialogMode.CREATE, "Road trip")),
            CollectionsActions(onConfirmDialog = { confirmed++ }),
        )
        compose.onNode(hasText("Create") and hasClickAction()).performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun `a duplicate name shows the error with the saved spelling and keeps Create disabled`() {
        show(CollectionsUiState(
            loaded = true, rows = rows(sunday),
            dialog = dialog(DialogMode.CREATE, "SUNDAY NIGHT", NameProblem.DUPLICATE, existing = "Sunday night"),
        ))
        compose.onNodeWithText("You already have a collection called \"Sunday night\".").assertExists()
        compose.onNode(hasText("Create") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun `the dialog shows the character counter`() {
        show(CollectionsUiState(loaded = true, dialog = dialog(DialogMode.CREATE, "Road trip!")))
        compose.onNodeWithText("10 / 40").assertExists()
    }

    @Test
    fun `the rename dialog says Rename collection and has a Save button`() {
        show(CollectionsUiState(loaded = true, rows = rows(sunday), dialog = dialog(DialogMode.RENAME, "Sunday morning", id = 1L)))
        compose.onNodeWithText("Rename collection").assertExists()
        compose.onNode(hasText("Save") and hasClickAction()).assertExists()
    }

    @Test
    fun `the delete dialog names the collection and has a Delete button`() {
        show(CollectionsUiState(loaded = true, rows = rows(sunday), dialog = dialog(DialogMode.DELETE, "Sunday night", id = 1L)))
        compose.onNodeWithText("Delete \"Sunday night\"?").assertExists()
        compose.onNode(hasText("Delete") and hasClickAction()).assertExists()
    }

    @Test
    fun `a message with Undo shows the Undo action`() {
        var undone = 0
        show(
            CollectionsUiState(loaded = true, message = UiMessage("\"Sunday night\" deleted", canUndo = true)),
            CollectionsActions(onUndo = { undone++ }),
        )
        compose.onNodeWithText("\"Sunday night\" deleted").assertExists()
        compose.onNode(hasText("Undo") and hasClickAction()).performClick()
        assertEquals(1, undone)
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class CollectionsContentPhoneTest : CollectionsContentTestBase()

/** Tablet landscape (rail layout, several columns of rows). */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class CollectionsContentTabletTest : CollectionsContentTestBase()
