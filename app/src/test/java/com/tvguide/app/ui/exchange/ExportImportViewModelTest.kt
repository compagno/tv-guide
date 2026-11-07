package com.tvguide.app.ui.exchange

import com.tvguide.app.data.system.PickedFile
import com.tvguide.app.data.system.PickedFileReader
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.ImportMode
import com.tvguide.app.domain.exchange.LastExport
import com.tvguide.app.domain.exchange.LastExportStore
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.exchange.ListsFile
import com.tvguide.app.domain.exchange.ListsFileCodec
import com.tvguide.app.domain.exchange.ListsTransfer
import com.tvguide.app.domain.exchange.TransferList
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.taste.TasteStore
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.InMemoryLastExportStore
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.exchange.CollectionFile
import com.tvguide.app.domain.exchange.CollectionImportResult
import com.tvguide.app.domain.exchange.TickState
import kotlinx.coroutines.flow.first
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MainDispatcherRule
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** The glue between the screen and the rules: what the Import sheet shows for good and bad files, and its guards. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportImportViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-06T10:00:00Z"))
    private val tasteStore = CountingTasteStore(InMemoryTasteStore())
    private val taste = TasteRepository(tasteStore, clock)
    private val collections = CollectionRepository(InMemoryCollectionStore(), clock)
    private val transfer = ListsTransfer(taste, WatchLaterRepository(InMemoryWatchLaterStore(), clock), collections, clock)
    private val earlierExport = LastExport(Instant.parse("2026-11-01T08:00:00Z"), 4)
    private val lastExportStore = InMemoryLastExportStore(earlierExport)
    private val reader = FakeReader()

    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val old = title("tt9", "Old")
    private val c = title("tt3", "C")

    private class FakeReader : PickedFileReader {
        var text: String = ""
        var failure: Exception? = null
        override suspend fun read(location: String): PickedFile {
            failure?.let { throw it }
            return PickedFile("lists.json", text)
        }
    }

    /** Counts writes, and can be told to fail, to see how often and whether an import writes. */
    private class CountingTasteStore(private val inner: InMemoryTasteStore) : TasteStore by inner {
        var upserts = 0
        var failUpserts = false
        override suspend fun upsert(entry: TasteEntry) {
            if (failUpserts) throw IOException("disk full")
            upserts++
            inner.upsert(entry)
        }
    }

    private class NoWriter : ExportFileWriter {
        override suspend fun write(fileName: String, text: String) = ExportedFile(fileName, "content://x")
    }

    private fun viewModel() = ExportImportViewModel(
        transfer, ListsExporter(transfer, NoWriter(), lastExportStore, clock), lastExportStore, reader, mainRule.dispatcher,
    )

    private fun fileText(liked: List<Title>) =
        ListsFileCodec.encode(ListsFile(ListsFile.CURRENT_VERSION, mapOf(TransferList.LIKED to liked)))

    private suspend fun ExportImportViewModel.pick(): ImportUi {
        onFilePicked("content://file")
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        return uiState.value.import
    }

    private suspend fun likedIds() = transfer.currentLists().getValue(TransferList.LIKED).map { it.id }

    @Test
    fun `a file that cannot be read is shown as invalid`() = runTest {
        reader.failure = IOException("gone")
        assertEquals(ImportUi.Problem(ImportProblem.INVALID), viewModel().pick())
    }

    @Test
    fun `a file that is too big is shown as invalid`() = runTest {
        reader.failure = IOException("File is too big")
        assertEquals(ImportUi.Problem(ImportProblem.INVALID), viewModel().pick())
    }

    @Test
    fun `text that is not a lists file is shown as invalid`() = runTest {
        reader.text = "hello"
        assertEquals(ImportUi.Problem(ImportProblem.INVALID), viewModel().pick())
    }

    @Test
    fun `a file from a newer version is refused`() = runTest {
        reader.text = """{"version": 99}"""
        assertEquals(ImportUi.Problem(ImportProblem.NEWER_VERSION), viewModel().pick())
    }

    @Test
    fun `a file without titles is reported as empty`() = runTest {
        reader.text = fileText(emptyList())
        assertEquals(ImportUi.Problem(ImportProblem.EMPTY), viewModel().pick())
    }

    @Test
    fun `a good file opens the review with the file name and everything ticked`() = runTest {
        reader.text = fileText(listOf(a, b))
        val review = viewModel().pick() as ImportUi.Review
        assertEquals("lists.json", review.fileName)
        assertEquals(2, review.session.addCount)
    }

    @Test
    fun `confirming twice quickly imports only once`() = runTest {
        taste.toggleLike(old)
        tasteStore.upserts = 0
        reader.text = fileText(listOf(a, b))
        val vm = viewModel()
        vm.pick()
        vm.updateSession { it.setMode(TransferList.LIKED, ImportMode.REPLACE) } // replace rewrites every file title
        vm.confirmImport()
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, tasteStore.upserts)
        assertTrue(vm.uiState.value.import is ImportUi.Result)
    }

    @Test
    fun `a failing import closes the sheet and says so`() = runTest {
        reader.text = fileText(listOf(a))
        val vm = viewModel()
        vm.pick()
        tasteStore.failUpserts = true
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(ImportUi.None, vm.uiState.value.import)
        assertEquals(ExportImportViewModel.IMPORT_FAILED_MESSAGE, vm.uiState.value.message?.text)
    }

    @Test
    fun `undo puts the lists back and reports it`() = runTest {
        taste.toggleLike(old)
        reader.text = fileText(listOf(a))
        val vm = viewModel()
        vm.pick()
        vm.updateSession { it.setMode(TransferList.LIKED, ImportMode.REPLACE) }
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("tt1"), likedIds())

        vm.undoImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("tt9"), likedIds())
        assertEquals(ImportUi.None, vm.uiState.value.import)
        assertEquals(ExportImportViewModel.UNDONE_MESSAGE, vm.uiState.value.message?.text)
    }

    @Test
    fun `undo with nothing to undo does nothing`() = runTest {
        taste.toggleLike(old)
        val vm = viewModel()
        vm.undoImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("tt9"), likedIds())
        assertEquals(null, vm.uiState.value.message)
    }

    @Test
    fun `closing the result sheet offers Undo in the snackbar`() = runTest {
        reader.text = fileText(listOf(a))
        val vm = viewModel()
        vm.pick()
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        vm.closeImport()
        assertEquals(ExchangeMessage(ExportImportViewModel.IMPORTED_MESSAGE, canUndo = true), vm.uiState.value.message)
        assertEquals(Taste.LIKED, taste.snapshot().single().taste)
    }

    // --- Disliked and collections (feature collections) ---

    private suspend fun makeCollection(name: String, vararg titles: Title): Long {
        val id = (collections.create(name) as CollectionResult.Saved).collection.id
        collections.addTitles(id, titles.toList())
        return id
    }

    private fun mixedFileText(
        disliked: List<Title> = emptyList(),
        liked: List<Title> = emptyList(),
        cols: List<CollectionFile> = emptyList(),
        version: Int = ListsFile.CURRENT_VERSION,
    ) = ListsFileCodec.encode(
        ListsFile(version, mapOf(TransferList.LIKED to liked, TransferList.DISLIKED to disliked), collections = cols),
    )

    private suspend fun collectionIds(name: String) =
        collections.observeAll().first().first { it.name == name }.titles.map { it.id }

    @Test
    fun `export ticks start with Disliked and every collection that has titles, but not empty collections`() = runTest {
        taste.toggleDislike(a)
        val full = makeCollection("Full", b)
        val empty = makeCollection("Empty")
        val vm = viewModel()
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        val selection = vm.uiState.value.selection
        assertTrue(selection.isTicked(TransferList.DISLIKED))
        assertTrue(selection.isCollectionTicked(full))
        assertFalse(selection.canTickCollection(empty))
        assertFalse(selection.isCollectionTicked(empty))
    }

    @Test
    fun `collection ticks the user switched off stay off when the page reopens after rotation`() = runTest {
        val first = makeCollection("First", a)
        val second = makeCollection("Second", b)
        val vm = viewModel()
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        vm.toggleExportCollection(first)
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        val selection = vm.uiState.value.selection
        assertFalse(selection.isCollectionTicked(first))
        assertTrue(selection.isCollectionTicked(second))
        assertEquals(TickState.SOME, selection.collectionsState)
    }

    @Test
    fun `the parent tick switches all collections off and on`() = runTest {
        makeCollection("First", a)
        makeCollection("Second", b)
        val vm = viewModel()
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        vm.toggleAllExportCollections()
        assertEquals(TickState.NONE, vm.uiState.value.selection.collectionsState)
        vm.toggleAllExportCollections()
        assertEquals(TickState.ALL, vm.uiState.value.selection.collectionsState)
    }

    @Test
    fun `a collection created after the page was opened is ticked when the page refreshes`() = runTest {
        val vm = viewModel()
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        val later = makeCollection("Later", a)
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.selection.isCollectionTicked(later))
    }

    @Test
    fun `the open Import sheet keeps collection switches, modes and title ticks when the page reopens`() = runTest {
        makeCollection("Sunday night", old)
        reader.text = mixedFileText(cols = listOf(
            CollectionFile("Sunday night", listOf(a, b)), CollectionFile("Road trip", listOf(a, b)),
        ))
        val vm = viewModel()
        vm.pick()
        vm.updateSession {
            it.setCollectionMode("Sunday night", ImportMode.REPLACE)
                .setCollectionEnabled("Road trip", false)
                .toggleCollectionTitle("Sunday night", "tt2")
        }
        val before = (vm.uiState.value.import as ImportUi.Review).session
        vm.refresh()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        val after = (vm.uiState.value.import as ImportUi.Review).session
        assertEquals(before, after)
        assertEquals(ImportMode.REPLACE, after.collectionModeOf("Sunday night"))
        assertFalse(after.isCollectionEnabled("Road trip"))
        assertFalse(after.isCollectionTitleTicked("Sunday night", "tt2"))
    }

    @Test
    fun `the result lists Disliked and the collections with created, added and removed counts`() = runTest {
        taste.toggleLike(a)
        makeCollection("Sunday night", old, b)
        reader.text = mixedFileText(
            disliked = listOf(a),
            cols = listOf(CollectionFile("sunday night", listOf(b, c)), CollectionFile("Road trip", listOf(a, c))),
        )
        val vm = viewModel()
        vm.pick()
        vm.updateSession { it.setCollectionMode("sunday night", ImportMode.REPLACE) }
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        val result = vm.uiState.value.import as ImportUi.Result
        assertEquals(listOf(ResultLine(TransferList.DISLIKED, ImportMode.MERGE, added = 1, removed = 0)), result.lines)
        assertEquals(
            listOf(
                CollectionImportResult("sunday night", created = false, added = 1, removed = 1),
                CollectionImportResult("Road trip", created = true, added = 2, removed = 0),
            ),
            result.collections,
        )
        assertEquals(setOf("tt2", "tt3"), collectionIds("Sunday night").toSet())
        assertEquals(setOf("tt1", "tt3"), collectionIds("Road trip").toSet())
    }

    @Test
    fun `undo brings back the collections and the likes the import changed`() = runTest {
        taste.toggleLike(a)
        makeCollection("Sunday night", old)
        val before = collections.observeAll().first().toSet()
        reader.text = mixedFileText(
            disliked = listOf(a),
            cols = listOf(CollectionFile("Sunday night", listOf(b)), CollectionFile("Road trip", listOf(c))),
        )
        val vm = viewModel()
        vm.pick()
        vm.updateSession { it.setCollectionMode("Sunday night", ImportMode.REPLACE) }
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        vm.undoImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(before, collections.observeAll().first().toSet())
        assertEquals(listOf("tt1"), likedIds())
        assertEquals(ImportUi.None, vm.uiState.value.import)
    }

    @Test
    fun `a file with collections from a newer version is refused`() = runTest {
        reader.text = mixedFileText(cols = listOf(CollectionFile("A", listOf(a))), version = 2)
        assertEquals(ImportUi.Problem(ImportProblem.NEWER_VERSION), viewModel().pick())
    }

    @Test
    fun `a file with only collections opens the review with the parent`() = runTest {
        reader.text = mixedFileText(cols = listOf(CollectionFile("A", listOf(a)), CollectionFile("B", listOf(b))))
        val review = viewModel().pick() as ImportUi.Review
        assertEquals(2, review.session.preview.collections.size)
        assertEquals(TickState.ALL, review.session.collectionsState)
        assertEquals(2, review.session.addCount)
    }

    @Test
    fun `a single collection file still has the parent with one child`() = runTest {
        reader.text = mixedFileText(cols = listOf(CollectionFile("Solo", listOf(a))))
        val review = viewModel().pick() as ImportUi.Review
        assertEquals(1, review.session.preview.collections.size)
        assertEquals(TickState.ALL, review.session.collectionsState)
    }

    @Test
    fun `a file whose collections have no titles is reported as empty`() = runTest {
        reader.text = mixedFileText(cols = listOf(CollectionFile("A", emptyList())))
        assertEquals(ImportUi.Problem(ImportProblem.EMPTY), viewModel().pick())
    }

    @Test
    fun `an import does not change Last export`() = runTest {
        reader.text = mixedFileText(disliked = listOf(a), cols = listOf(CollectionFile("A", listOf(b))))
        val vm = viewModel()
        vm.pick()
        vm.confirmImport()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(earlierExport, lastExportStore.lastExport.first())
        assertEquals(earlierExport, vm.uiState.value.lastExport)
    }
}
