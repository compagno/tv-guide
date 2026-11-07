package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant

/** Making the export file, handing it to the phone's storage, and remembering "Last export" only when it worked. */
class ListsExporterTest {
    private val clock = MutableClock(Instant.parse("2026-11-06T14:32:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val transfer = ListsTransfer(taste, watchLater, CollectionRepository(InMemoryCollectionStore(), clock), clock)
    private val writer = RecordingFileWriter()
    private val lastExportStore = InMemoryLastExportStore()
    private val exporter = ListsExporter(transfer, writer, lastExportStore, clock)

    private suspend fun fullSelection() = ExportSelection.initial(transfer.counts())

    private class RecordingFileWriter : ExportFileWriter {
        var failWith: Exception? = null
        val written = mutableListOf<Pair<String, String>>()

        override suspend fun write(fileName: String, text: String): ExportedFile {
            failWith?.let { throw it }
            written += fileName to text
            return ExportedFile(fileName, "content://exports/$fileName")
        }
    }

    private class InMemoryLastExportStore : LastExportStore {
        private val state = MutableStateFlow<LastExport?>(null)
        override val lastExport: Flow<LastExport?> = state
        override suspend fun record(export: LastExport) {
            state.value = export
        }
    }

    @Test
    fun `a successful export writes the file under the dated name and returns it`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        val result = exporter.export(fullSelection()) as ExportResult.Success
        assertEquals("tv-guide-export-2026-11-06.json", result.file.fileName)
        assertEquals("tv-guide-export-2026-11-06.json", writer.written.single().first)
        assertEquals(1, result.titleCount)
    }

    @Test
    fun `the written text is a file that can be read back`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        exporter.export(fullSelection())
        val decoded = ListsFileCodec.decode(writer.written.single().second) as DecodeResult.Valid
        assertEquals(listOf("tt1"), decoded.file.lists.getValue(TransferList.LIKED).map { it.id })
    }

    @Test
    fun `last export records the clock time and the number of titles actually written`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        watchLater.toggle(title("tt2", "B"))
        watchLater.toggle(title("tt3", "C"))
        val selection = fullSelection().toggle(TransferList.WATCH_LATER) // only Liked is written
        exporter.export(selection)
        assertEquals(LastExport(Instant.parse("2026-11-06T14:32:00Z"), titleCount = 1), lastExportStore.lastExport.first())
    }

    @Test
    fun `the count is of the titles in the file even if a list changed after it was ticked`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        watchLater.toggle(title("tt2", "B"))
        val selection = fullSelection()
        watchLater.toggle(title("tt2", "B")) // emptied after ticking
        exporter.export(selection)
        assertEquals(1, lastExportStore.lastExport.first()!!.titleCount)
    }

    @Test
    fun `nothing is written or recorded when nothing is ticked`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        val nothingTicked = fullSelection().toggle(TransferList.LIKED)
        assertEquals(ExportResult.Blocked, exporter.export(nothingTicked))
        assertTrue(writer.written.isEmpty())
        assertNull(lastExportStore.lastExport.first())
    }

    @Test
    fun `nothing is written or recorded when there are no titles`() = runTest {
        assertEquals(ExportResult.Blocked, exporter.export(fullSelection()))
        assertTrue(writer.written.isEmpty())
        assertNull(lastExportStore.lastExport.first())
    }

    @Test
    fun `nothing is written or recorded when every ticked list became empty`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        val selection = fullSelection()
        taste.toggleLike(title("tt1", "A")) // un-liked after ticking
        assertEquals(ExportResult.Blocked, exporter.export(selection))
        assertTrue(writer.written.isEmpty())
        assertNull(lastExportStore.lastExport.first())
    }

    @Test
    fun `a failure to write is reported and nothing is recorded`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        writer.failWith = IOException("disk full")
        assertEquals(ExportResult.Failed, exporter.export(fullSelection()))
        assertNull(lastExportStore.lastExport.first())
    }

    @Test
    fun `a failed export does not erase the previous last export`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        exporter.export(fullSelection())
        val before = lastExportStore.lastExport.first()
        clock.advance(Duration.ofHours(1))
        writer.failWith = IOException("disk full")
        exporter.export(fullSelection())
        assertEquals(before, lastExportStore.lastExport.first())
    }

    @Test
    fun `a second export replaces the first`() = runTest {
        taste.toggleLike(title("tt1", "A"))
        exporter.export(fullSelection())
        clock.advance(Duration.ofHours(2))
        taste.toggleLike(title("tt2", "B"))
        exporter.export(fullSelection())
        assertEquals(LastExport(Instant.parse("2026-11-06T16:32:00Z"), titleCount = 2), lastExportStore.lastExport.first())
    }
}
