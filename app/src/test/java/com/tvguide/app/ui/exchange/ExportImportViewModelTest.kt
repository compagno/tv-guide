package com.tvguide.app.ui.exchange

import com.tvguide.app.data.system.PickedFile
import com.tvguide.app.data.system.PickedFileReader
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
    private val transfer = ListsTransfer(taste, WatchLaterRepository(InMemoryWatchLaterStore(), clock), clock)
    private val reader = FakeReader()

    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val old = title("tt9", "Old")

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

    private class NoLastExport : LastExportStore {
        override val lastExport = MutableStateFlow<LastExport?>(null)
        override suspend fun record(export: LastExport) = Unit
    }

    private class NoWriter : ExportFileWriter {
        override suspend fun write(fileName: String, text: String) = ExportedFile(fileName, "content://x")
    }

    private fun viewModel() = ExportImportViewModel(
        transfer, ListsExporter(transfer, NoWriter(), NoLastExport(), clock), NoLastExport(), reader, mainRule.dispatcher,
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
}
