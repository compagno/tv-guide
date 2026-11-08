package com.tvguide.app.ui.collections

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * One collection's page: header, TV Shows | Movies toggle, empty states and the Add titles button. The toggle sits
 * under the counts on narrow windows and in the top bar next to the title on wide ones (width of 900dp and more).
 */
@RunWith(RobolectricTestRunner::class)
abstract class CollectionDetailContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    /** True on windows wide enough (900dp and more) to put the toggle in the top bar. */
    protected abstract val wide: Boolean

    private val andor = title("tt1", "Andor", genres = listOf("Drama"))
    private val dune = title("tt2", "Dune", kind = TitleKind.MOVIE, genres = listOf("Sci-Fi"))

    private fun collectionOf(vararg titles: com.tvguide.app.domain.model.Title) =
        TitleCollection(1L, "Sunday night", Instant.EPOCH, titles.map { CollectionEntry(it, Instant.EPOCH) })

    private fun stateOf(
        collection: TitleCollection,
        kind: TitleKind = TitleKind.TV,
        message: UiMessage? = null,
    ) = CollectionDetailUiState(
        loaded = true,
        collection = collection,
        kind = kind,
        titles = collection.titlesOf(kind),
        tvCount = collection.titlesOf(TitleKind.TV).size,
        movieCount = collection.titlesOf(TitleKind.MOVIE).size,
        message = message,
    )

    private fun show(state: CollectionDetailUiState, actions: CollectionDetailActions = CollectionDetailActions()) {
        compose.setContent { TvGuideTheme { CollectionDetailContent(state, actions) } }
    }

    private fun bounds(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    @Test
    fun `the header shows the name, the counts and the section toggle`() {
        show(stateOf(collectionOf(andor, dune)))
        compose.onNodeWithText("Sunday night").assertExists()
        compose.onNodeWithText("1 TV show - 1 movie").assertExists()
        compose.onNode(hasClickAction() and hasText("TV Shows")).assertExists()
        compose.onNode(hasClickAction() and hasText("Movies")).assertExists()
    }

    @Test
    fun `the list shows only the selected section`() {
        show(stateOf(collectionOf(andor, dune), kind = TitleKind.MOVIE))
        compose.onNodeWithText("Dune").assertExists()
        compose.onAllNodesWithText("Andor").assertCountEquals(0)
    }

    @Test
    fun `the toggle asks to select the section`() {
        val kinds = mutableListOf<TitleKind>()
        show(stateOf(collectionOf(andor, dune)), CollectionDetailActions(onSelectKind = { kinds += it }))
        compose.onNode(hasClickAction() and hasText("Movies")).performClick()
        assertEquals(listOf(TitleKind.MOVIE), kinds)
    }

    @Test
    fun `the toggle is in the top bar beside the title on wide windows and under the counts on narrow ones`() {
        show(stateOf(collectionOf(andor, dune)))
        val title = bounds("Sunday night")
        val toggle = bounds("TV Shows")
        val counts = bounds("1 TV show - 1 movie")
        if (wide) {
            assertTrue("toggle shares the title row", toggle.top < title.bottom && toggle.bottom > title.top)
            assertTrue("toggle is right of the title", toggle.left > title.left)
        } else {
            assertTrue("toggle is below the counts", toggle.top >= counts.bottom)
            assertTrue("toggle is below the title", toggle.top >= title.bottom)
        }
    }

    @Test
    fun `a tapped title opens its detail`() {
        val opened = mutableListOf<String>()
        show(stateOf(collectionOf(andor)), CollectionDetailActions(onOpenTitle = { opened += it.id }))
        compose.onNodeWithText("Andor").performClick()
        assertEquals(listOf("tt1"), opened)
    }

    @Test
    fun `a title has a remove button that asks to remove that title`() {
        val removed = mutableListOf<String>()
        show(stateOf(collectionOf(andor)), CollectionDetailActions(onRemove = { removed += it }))
        compose.onNode(hasClickAction() and androidx.compose.ui.test.hasContentDescription("Remove Andor from collection")).performClick()
        assertEquals(listOf("tt1"), removed)
    }

    @Test
    fun `an empty collection explains itself and offers Add titles`() {
        var added = 0
        show(stateOf(collectionOf()), CollectionDetailActions(onAddTitles = { added++ }))
        compose.onNodeWithText("This collection is empty").assertExists()
        compose.onNode(hasClickAction() and hasText("Add titles")).performClick()
        assertEquals(1, added)
    }

    @Test
    fun `an empty section says which section is empty and still offers Add titles`() {
        show(stateOf(collectionOf(andor), kind = TitleKind.MOVIE))
        compose.onNodeWithText("No movies in this collection").assertExists()
        compose.onNode(hasClickAction() and hasText("Add titles")).assertExists()
    }

    @Test
    fun `a collection that is gone shows nothing of it`() {
        show(CollectionDetailUiState(loaded = true, collection = null))
        compose.onAllNodesWithText("Add titles").assertCountEquals(0)
    }

    @Test
    fun `the picker sheet shows the search field, the filter chips and the count button`() {
        val state = stateOf(collectionOf(andor)).copy(
            picker = PickerUi(
                rows = listOf(com.tvguide.app.domain.collections.PickerRow(dune, alreadyInside = false)),
                tickedIds = setOf("tt2"),
                filter = com.tvguide.app.domain.collections.PickerFilter.ALL_SAVED,
                query = "",
            ),
        )
        show(state)
        compose.onNodeWithText("Add to Sunday night").assertExists()
        compose.onNodeWithText("All saved").assertExists()
        compose.onNodeWithText("Liked").assertExists()
        compose.onNodeWithText("Watch later").assertExists()
        compose.onNodeWithText("Add 1 title").assertExists()
    }

    @Test
    fun `rows already inside the collection are labelled`() {
        val state = stateOf(collectionOf(andor)).copy(
            picker = PickerUi(
                rows = listOf(com.tvguide.app.domain.collections.PickerRow(andor, alreadyInside = true)),
                tickedIds = emptySet(),
                filter = com.tvguide.app.domain.collections.PickerFilter.ALL_SAVED,
                query = "",
            ),
        )
        show(state)
        compose.onNodeWithText("In this collection").assertExists()
        compose.onNodeWithText("Select titles to add").assertExists()
    }
}

/** Phone portrait: the toggle is under the counts. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class CollectionDetailContentPhoneTest : CollectionDetailContentTestBase() {
    override val wide = false
}

/** Tablet landscape (wide): the toggle is in the top bar. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class CollectionDetailContentTabletTest : CollectionDetailContentTestBase() {
    override val wide = true
}
