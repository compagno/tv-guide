package com.tvguide.app.ui.collections

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.domain.collections.PickerFilter
import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.exchange.ListsTransfer
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.InMemoryLastExportStore
import com.tvguide.app.testutil.RecordingFileWriter
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** One collection's page: TV Shows | Movies, remove with Undo, rename, and the "Add titles" picker. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionDetailViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val collections = CollectionRepository(InMemoryCollectionStore(), clock)
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val preferences = FakeUserPreferencesStore()

    private val andor = title("tt1", "Andor")
    private val silo = title("tt2", "Silo")
    private val dune = title("tt3", "Dune", kind = TitleKind.MOVIE)
    private val heat = title("tt4", "Heat", kind = TitleKind.MOVIE)

    private suspend fun make(name: String, vararg titles: Title): Long {
        val id = (collections.create(name) as CollectionResult.Saved).collection.id
        collections.addTitles(id, titles.toList())
        clock.advance(Duration.ofSeconds(1))
        return id
    }

    private val writer = RecordingFileWriter()
    private val exporter = ListsExporter(ListsTransfer(taste, watchLater, collections, clock), writer, InMemoryLastExportStore(), clock)

    private fun TestScope.start(id: Long, handle: SavedStateHandle = SavedStateHandle()): CollectionDetailViewModel {
        val viewModel = CollectionDetailViewModel(id, preferences, collections, taste, watchLater, exporter, handle)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun CollectionDetailViewModel.titleNames() = uiState.value.titles.map { it.name }

    // --- content and toggle ---

    @Test
    fun `the page shows the titles of the selected section`() = runTest {
        val id = make("Sunday", andor, silo, dune)
        val viewModel = start(id)
        assertEquals(setOf("Andor", "Silo"), viewModel.titleNames().toSet())
        assertEquals(1, viewModel.uiState.value.movieCount)
        assertEquals(2, viewModel.uiState.value.tvCount)
    }

    @Test
    fun `selecting Movies shows only movies and the choice is shared with the other pages`() = runTest {
        val id = make("Sunday", andor, dune, heat)
        val viewModel = start(id)
        viewModel.onSelectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertEquals(setOf("Dune", "Heat"), viewModel.titleNames().toSet())
        assertEquals(TitleKind.MOVIE, preferences.current.kind)
    }

    @Test
    fun `a section with no titles gives an empty list but the counts stay`() = runTest {
        val id = make("Shows only", andor)
        val viewModel = start(id)
        viewModel.onSelectKind(TitleKind.MOVIE)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.titles.isEmpty())
        assertEquals(1, viewModel.uiState.value.tvCount)
    }

    @Test
    fun `a collection that does not exist gives a loaded state with no collection`() = runTest {
        val viewModel = start(404L)
        assertTrue(viewModel.uiState.value.loaded)
        assertNull(viewModel.uiState.value.collection)
    }

    @Test
    fun `an empty collection is loaded with no titles`() = runTest {
        val viewModel = start(make("Someday"))
        assertTrue(viewModel.uiState.value.loaded)
        assertTrue(viewModel.uiState.value.titles.isEmpty())
        assertEquals("Someday", viewModel.uiState.value.collection?.name)
    }

    // --- remove with undo ---

    @Test
    fun `removing a title takes it out and offers Undo`() = runTest {
        val id = make("Sunday", andor, silo)
        val viewModel = start(id)
        viewModel.onRemove("tt2")
        advanceUntilIdle()
        assertEquals(listOf("Andor"), viewModel.titleNames())
        assertEquals(UiMessage("Silo removed from Sunday", canUndo = true), viewModel.uiState.value.message)
    }

    @Test
    fun `removing leaves the title in other collections`() = runTest {
        val other = make("Other", silo)
        val id = make("Sunday", silo)
        start(id).onRemove("tt2")
        advanceUntilIdle()
        assertEquals(listOf("tt2"), collections.observeAll().first().first { it.id == other }.titles.map { it.id })
    }

    @Test
    fun `undo puts the title back and says so`() = runTest {
        val id = make("Sunday", andor, silo)
        val viewModel = start(id)
        viewModel.onRemove("tt2")
        advanceUntilIdle()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(setOf("Andor", "Silo"), viewModel.titleNames().toSet())
        assertEquals(UiMessage("\"Silo\" is back in Sunday", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `removing a title that is not inside gives no message`() = runTest {
        val id = make("Sunday", andor)
        val viewModel = start(id)
        viewModel.onRemove("nope")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.message)
    }

    // --- rename ---

    @Test
    fun `rename shows the new name`() = runTest {
        val id = make("Old", andor)
        val viewModel = start(id)
        viewModel.rename("New")
        advanceUntilIdle()
        assertEquals("New", viewModel.uiState.value.collection?.name)
    }

    // --- picker ---

    private suspend fun saveSomething() {
        taste.toggleLike(andor)
        taste.toggleLike(dune)
        watchLater.toggle(silo)
        watchLater.toggle(heat)
        taste.toggleDislike(title("tt9", "Disliked one"))
    }

    @Test
    fun `the picker is closed until opened`() = runTest {
        val viewModel = start(make("Sunday"))
        assertNull(viewModel.uiState.value.picker)
    }

    @Test
    fun `the picker lists liked and Watch later titles and marks the ones already inside`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday", andor))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        val rows = viewModel.uiState.value.picker!!.rows
        assertEquals(setOf("Andor", "Dune", "Silo", "Heat"), rows.map { it.title.name }.toSet())
        assertTrue(rows.first { it.title.name == "Andor" }.alreadyInside)
        assertFalse(rows.first { it.title.name == "Dune" }.alreadyInside)
    }

    @Test
    fun `ticking titles raises the count on the confirm button`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        assertEquals("Select titles to add", viewModel.uiState.value.picker!!.confirmLabel)
        viewModel.onPickerToggle("tt3")
        viewModel.onPickerToggle("tt2")
        assertEquals("Add 2 titles", viewModel.uiState.value.picker!!.confirmLabel)
        viewModel.onPickerToggle("tt3")
        assertEquals("Add 1 title", viewModel.uiState.value.picker!!.confirmLabel)
    }

    @Test
    fun `a title already inside cannot be ticked`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday", andor))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerToggle("tt1")
        assertEquals(0, viewModel.uiState.value.picker!!.tickedCount)
    }

    @Test
    fun `search and filter narrow the rows`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerFilter(PickerFilter.WATCH_LATER)
        assertEquals(setOf("Silo", "Heat"), viewModel.uiState.value.picker!!.rows.map { it.title.name }.toSet())
        viewModel.onPickerQuery("sil")
        assertEquals(listOf("Silo"), viewModel.uiState.value.picker!!.rows.map { it.title.name })
    }

    @Test
    fun `ticks stay when the search changes`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerToggle("tt3")
        viewModel.onPickerQuery("sil")
        assertEquals(1, viewModel.uiState.value.picker!!.tickedCount)
    }

    @Test
    fun `confirming adds the ticked titles, closes the picker and says how many`() = runTest {
        saveSomething()
        val id = make("Sunday")
        val viewModel = start(id)
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerToggle("tt3")
        viewModel.onPickerToggle("tt2")
        viewModel.onPickerConfirm()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.picker)
        assertEquals(setOf("Silo"), viewModel.titleNames().toSet()) // section TV is selected
        assertEquals(1, viewModel.uiState.value.movieCount)
        assertEquals(UiMessage("2 titles added to Sunday", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `confirming with nothing ticked does nothing`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerConfirm()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.picker != null)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `closing the picker throws the ticks away`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        viewModel.onPickerToggle("tt3")
        viewModel.onClosePicker()
        viewModel.onOpenPicker()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.picker!!.tickedCount)
    }

    @Test
    fun `disliked titles are not offered`() = runTest {
        saveSomething()
        val viewModel = start(make("Sunday"))
        viewModel.onOpenPicker()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.picker!!.rows.none { it.title.name == "Disliked one" })
    }

    // --- quick share of this collection ---

    @Test
    fun `sharing writes this collection's file and asks the screen to open the share sheet`() = runTest {
        val id = make("Sunday night", andor)
        val viewModel = start(id)
        viewModel.onShare()
        advanceUntilIdle()
        assertEquals("tv-guide-collection-sunday-night-2026-11-07.json", viewModel.uiState.value.shareRequest?.fileName)
        viewModel.onShareHandled()
        assertNull(viewModel.uiState.value.shareRequest)
    }

    @Test
    fun `sharing an empty collection gives a clear message and no share`() = runTest {
        val viewModel = start(make("Someday"))
        viewModel.onShare()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals(UiMessage("Nothing to share: this collection is empty", canUndo = false), viewModel.uiState.value.message)
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `a file that cannot be written gives an error message and no share`() = runTest {
        val viewModel = start(make("Sunday", andor))
        writer.failWith = IOException("disk full")
        viewModel.onShare()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals(UiMessage("The file could not be created. Try again.", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `a second tap while sharing is ignored`() = runTest {
        val viewModel = start(make("Sunday", andor))
        writer.gate = CompletableDeferred()
        viewModel.onShare()
        viewModel.onShare()
        advanceUntilIdle()
        writer.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, writer.written.size)
    }

    // --- rotation ---

    @Test
    fun `picker ticks, search, filter and the open picker survive rotation`() = runTest {
        saveSomething()
        val id = make("Sunday")
        val handle = SavedStateHandle()
        val first = start(id, handle)
        first.onOpenPicker()
        advanceUntilIdle()
        first.onPickerToggle("tt3")
        first.onPickerFilter(PickerFilter.LIKED)
        first.onPickerQuery("du")

        val afterRotation = start(id, handle)
        val picker = afterRotation.uiState.value.picker!!
        assertEquals(1, picker.tickedCount)
        assertEquals(PickerFilter.LIKED, picker.filter)
        assertEquals("du", picker.query)
        assertEquals(listOf("Dune"), picker.rows.map { it.title.name })
    }

    @Test
    fun `a closed picker stays closed after rotation`() = runTest {
        saveSomething()
        val id = make("Sunday")
        val handle = SavedStateHandle()
        val first = start(id, handle)
        first.onOpenPicker()
        advanceUntilIdle()
        first.onClosePicker()
        assertNull(start(id, handle).uiState.value.picker)
    }

    @Test
    fun `the rename dialog and its text survive rotation`() = runTest {
        val id = make("Sunday", andor)
        val handle = SavedStateHandle()
        val first = start(id, handle)
        first.onOpenRenameDialog()
        first.onDialogNameChanged("Monday")
        val dialog = start(id, handle).uiState.value.dialog!!
        assertEquals(DialogMode.RENAME, dialog.mode)
        assertEquals("Monday", dialog.name)
    }

    @Test
    fun `renaming to another collection's name shows the duplicate problem`() = runTest {
        make("Other")
        val id = make("Sunday")
        val viewModel = start(id)
        viewModel.onOpenRenameDialog()
        viewModel.onDialogNameChanged("OTHER")
        assertEquals(NameProblem.DUPLICATE, viewModel.uiState.value.dialog!!.problem)
        assertEquals("Other", viewModel.uiState.value.dialog!!.existingName)
        assertFalse(viewModel.uiState.value.dialog!!.canConfirm)
    }
}
