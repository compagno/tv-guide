package com.tvguide.app.ui.collections

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.collections.NameProblem
import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.exchange.ListsTransfer
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryLastExportStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.RecordingFileWriter
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException
import com.tvguide.app.testutil.FakeUserPreferencesStore
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** The Collections page: sorted rows, the remembered sort, create / rename / delete with Undo. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val repository = CollectionRepository(InMemoryCollectionStore(), clock)
    private val preferences = FakeUserPreferencesStore()

    private val show = title("tt1", "Severance")
    private val movie = title("tt2", "Dune", kind = TitleKind.MOVIE)

    private suspend fun make(name: String, vararg titles: Title): Long {
        val id = (repository.create(name) as CollectionResult.Saved).collection.id
        repository.addTitles(id, titles.toList())
        clock.advance(Duration.ofSeconds(1))
        return id
    }

    private val writer = RecordingFileWriter()
    private val exporter = ListsExporter(
        ListsTransfer(TasteRepository(InMemoryTasteStore(), clock), WatchLaterRepository(InMemoryWatchLaterStore(), clock), repository, clock),
        writer, InMemoryLastExportStore(), clock,
    )

    private fun TestScope.start(handle: SavedStateHandle = SavedStateHandle()): CollectionsViewModel {
        val viewModel = CollectionsViewModel(repository, preferences, exporter, handle)
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    private fun CollectionsViewModel.names() = uiState.value.rows.map { it.collection.name }

    // --- list ---

    @Test
    fun `before anything is read the page is not loaded`() = runTest {
        val viewModel = CollectionsViewModel(repository, preferences, exporter, SavedStateHandle())
        assertFalse(viewModel.uiState.value.loaded)
    }

    @Test
    fun `with no collections the page is loaded and empty`() = runTest {
        val viewModel = start()
        assertTrue(viewModel.uiState.value.loaded)
        assertTrue(viewModel.uiState.value.rows.isEmpty())
    }

    @Test
    fun `rows show the newest created collection first by default`() = runTest {
        make("First")
        make("Second")
        val viewModel = start()
        assertEquals(listOf("Second", "First"), viewModel.names())
        assertEquals(CollectionSort.LAST_ADDED, viewModel.uiState.value.sort)
    }

    @Test
    fun `a stored sort is used from the start`() = runTest {
        preferences.setCollectionSort(CollectionSort.NAME)
        make("Banana")
        make("apple")
        assertEquals(listOf("apple", "Banana"), start().names())
    }

    @Test
    fun `choosing a sort reorders the rows and remembers the choice`() = runTest {
        make("One", show)
        make("Two", show, movie)
        val viewModel = start()
        viewModel.onSortSelected(CollectionSort.MOST_TITLES)
        advanceUntilIdle()
        assertEquals(listOf("Two", "One"), viewModel.names())
        assertEquals(CollectionSort.MOST_TITLES, preferences.current.collectionSort)
    }

    @Test
    fun `each row carries the summary shown on the card`() = runTest {
        make("Mix", show, movie)
        val row = start().uiState.value.rows.single()
        assertEquals("1 TV show - 1 movie", row.countsText)
    }

    @Test
    fun `a new collection appears at once`() = runTest {
        val viewModel = start()
        viewModel.create("Road trip")
        advanceUntilIdle()
        assertEquals(listOf("Road trip"), viewModel.names())
    }

    // --- create and rename ---

    @Test
    fun `create returns the new collection so the app can open it`() = runTest {
        val viewModel = start()
        val result = viewModel.create("Road trip") as CollectionResult.Saved
        assertEquals("Road trip", result.collection.name)
    }

    @Test
    fun `create with a duplicate name is rejected`() = runTest {
        make("Road trip")
        val viewModel = start()
        assertEquals(CollectionResult.Rejected(NameProblem.DUPLICATE), viewModel.create("ROAD TRIP"))
        assertEquals(1, viewModel.uiState.value.rows.size)
    }

    @Test
    fun `the dialog can ask about a name before saving`() = runTest {
        val id = make("Sunday night")
        make("Sci-fi picks")
        val viewModel = start()
        assertEquals(NameProblem.DUPLICATE, viewModel.nameProblem("sci-fi PICKS", ignoringId = null))
        assertNull(viewModel.nameProblem("SUNDAY NIGHT", ignoringId = id)) // its own name
        assertNull(viewModel.nameProblem("Fresh", ignoringId = null))
        assertEquals("Sci-fi picks", viewModel.existingNameLike("sci-fi PICKS"))
    }

    @Test
    fun `rename changes the row`() = runTest {
        val id = make("Old")
        val viewModel = start()
        viewModel.rename(id, "New")
        advanceUntilIdle()
        assertEquals(listOf("New"), viewModel.names())
    }

    // --- delete and undo ---

    @Test
    fun `delete removes the collection and offers Undo`() = runTest {
        val id = make("Sunday night", show)
        val viewModel = start()
        viewModel.onDelete(id)
        advanceUntilIdle()
        assertTrue(viewModel.names().isEmpty())
        assertEquals(UiMessage("\"Sunday night\" deleted", canUndo = true), viewModel.uiState.value.message)
    }

    @Test
    fun `undo brings the collection back with its titles`() = runTest {
        val id = make("Sunday night", show, movie)
        val viewModel = start()
        viewModel.onDelete(id)
        advanceUntilIdle()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(listOf("Sunday night"), viewModel.names())
        assertEquals(2, viewModel.uiState.value.rows.single().collection.titles.size)
        assertEquals(UiMessage("\"Sunday night\" restored", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `undo without a delete does nothing`() = runTest {
        make("A")
        val viewModel = start()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(listOf("A"), viewModel.names())
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a second undo tap restores only once`() = runTest {
        val id = make("A")
        val viewModel = start()
        viewModel.onDelete(id)
        advanceUntilIdle()
        viewModel.onUndo()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(listOf("A"), viewModel.names())
    }

    @Test
    fun `a message that was shown is cleared`() = runTest {
        val id = make("A")
        val viewModel = start()
        viewModel.onDelete(id)
        advanceUntilIdle()
        viewModel.onMessageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `deleting a second collection replaces the undo of the first`() = runTest {
        val a = make("A")
        val b = make("B")
        val viewModel = start()
        viewModel.onDelete(a)
        advanceUntilIdle()
        viewModel.onDelete(b)
        advanceUntilIdle()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(listOf("B"), viewModel.names())
    }

    // --- quick share ---

    @Test
    fun `sharing one collection writes its file and asks the screen to open the share sheet`() = runTest {
        val id = make("Sunday night", show)
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        assertEquals("tv-guide-collection-sunday-night-2026-11-07.json", viewModel.uiState.value.shareRequest?.fileName)
        assertEquals(1, writer.written.size)
    }

    @Test
    fun `sharing all collections writes one file and asks to share it`() = runTest {
        make("A", show)
        make("B", movie)
        val viewModel = start()
        viewModel.onShareAll()
        advanceUntilIdle()
        assertEquals("tv-guide-collections-2026-11-07.json", viewModel.uiState.value.shareRequest?.fileName)
    }

    @Test
    fun `once the share sheet was opened the request is cleared`() = runTest {
        val id = make("A", show)
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        viewModel.onShareHandled()
        assertNull(viewModel.uiState.value.shareRequest)
    }

    @Test
    fun `sharing an empty collection gives a clear message and no share`() = runTest {
        val id = make("Empty")
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals(UiMessage("Nothing to share: this collection is empty", canUndo = false), viewModel.uiState.value.message)
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `sharing a collection that was just deleted gives the same message and no share`() = runTest {
        val viewModel = start()
        viewModel.onShareCollection(404L)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals("Nothing to share: this collection is empty", viewModel.uiState.value.message?.text)
    }

    @Test
    fun `sharing all when every collection is empty gives a message and no share`() = runTest {
        make("Empty")
        val viewModel = start()
        viewModel.onShareAll()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals(UiMessage("Nothing to share: no collection has titles yet", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `a file that cannot be written gives an error message and no share`() = runTest {
        val id = make("A", show)
        writer.failWith = IOException("disk full")
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.shareRequest)
        assertEquals(UiMessage("The file could not be created. Try again.", canUndo = false), viewModel.uiState.value.message)
    }

    @Test
    fun `sharing works with the writer alone, no network is involved`() = runTest {
        // The ViewModel gets no network status, so sharing cannot depend on Wi-Fi.
        val id = make("A", show)
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.shareRequest != null)
    }

    @Test
    fun `a second tap while a share is being prepared is ignored`() = runTest {
        val id = make("A", show)
        writer.gate = CompletableDeferred()
        val viewModel = start()
        viewModel.onShareCollection(id)
        viewModel.onShareCollection(id)
        viewModel.onShareAll()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSharing)
        writer.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, writer.written.size)
        assertFalse(viewModel.uiState.value.isSharing)
    }

    @Test
    fun `sharing works again after a failure`() = runTest {
        val id = make("A", show)
        writer.failWith = IOException("disk full")
        val viewModel = start()
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        writer.failWith = null
        viewModel.onShareCollection(id)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.shareRequest != null)
    }

    // --- dialogs and rotation ---

    @Test
    fun `no dialog is open at the start`() = runTest {
        assertNull(start().uiState.value.dialog)
    }

    @Test
    fun `the create dialog checks the typed name live`() = runTest {
        make("Sci-fi picks")
        val viewModel = start()
        viewModel.onOpenCreateDialog()
        viewModel.onDialogNameChanged("sci-fi PICKS")
        val dialog = viewModel.uiState.value.dialog!!
        assertEquals(DialogMode.CREATE, dialog.mode)
        assertEquals(NameProblem.DUPLICATE, dialog.problem)
        assertEquals("Sci-fi picks", dialog.existingName)
        assertFalse(dialog.canConfirm)
    }

    @Test
    fun `an empty name cannot be confirmed and a valid one can`() = runTest {
        val viewModel = start()
        viewModel.onOpenCreateDialog()
        assertFalse(viewModel.uiState.value.dialog!!.canConfirm)
        viewModel.onDialogNameChanged("Road trip")
        assertTrue(viewModel.uiState.value.dialog!!.canConfirm)
    }

    @Test
    fun `the rename dialog starts with the current name and allows keeping it`() = runTest {
        val id = make("Sunday night")
        val viewModel = start()
        viewModel.onOpenRenameDialog(id)
        val dialog = viewModel.uiState.value.dialog!!
        assertEquals("Sunday night", dialog.name)
        assertNull(dialog.problem)
        assertFalse(dialog.canConfirm) // Save stays off until the name differs
        viewModel.onDialogNameChanged("SUNDAY NIGHT")
        assertTrue(viewModel.uiState.value.dialog!!.canConfirm) // other letter case is a change
    }

    @Test
    fun `an open dialog and its text survive rotation`() = runTest {
        val id = make("Sunday night")
        val handle = SavedStateHandle()
        val first = start(handle)
        first.onOpenRenameDialog(id)
        first.onDialogNameChanged("Sunday morning")

        val afterRotation = start(handle) // a new ViewModel with the same saved state
        val dialog = afterRotation.uiState.value.dialog!!
        assertEquals(DialogMode.RENAME, dialog.mode)
        assertEquals(id, dialog.collectionId)
        assertEquals("Sunday morning", dialog.name)
    }

    @Test
    fun `the delete dialog survives rotation and dismissing closes it for good`() = runTest {
        val id = make("A")
        val handle = SavedStateHandle()
        start(handle).onOpenDeleteDialog(id)
        val again = start(handle)
        assertEquals(DialogMode.DELETE, again.uiState.value.dialog?.mode)
        again.onDismissDialog()
        assertNull(again.uiState.value.dialog)
        assertNull(start(handle).uiState.value.dialog)
    }

    @Test
    fun `a dialog for a collection that vanished is closed`() = runTest {
        val id = make("A")
        val viewModel = start()
        viewModel.onOpenRenameDialog(id)
        repository.delete(id)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
    }
}
