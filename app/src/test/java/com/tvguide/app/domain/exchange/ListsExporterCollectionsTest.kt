package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.InMemoryLastExportStore
import com.tvguide.app.testutil.RecordingFileWriter
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Main export with collections, and the quick share of one or all collections (which never touches "Last export"). */
class ListsExporterCollectionsTest {
    private val clock = MutableClock(Instant.parse("2026-11-07T14:32:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val collections = CollectionRepository(InMemoryCollectionStore(), clock)
    private val transfer = ListsTransfer(taste, WatchLaterRepository(InMemoryWatchLaterStore(), clock), collections, clock)
    private val writer = RecordingFileWriter()
    private val earlierExport = LastExport(Instant.parse("2026-11-01T08:00:00Z"), 9)
    private val lastExportStore = InMemoryLastExportStore(earlierExport)
    private val exporter = ListsExporter(transfer, writer, lastExportStore, clock)

    private val a = title("tt1", "A")
    private val b = title("tt2", "B")

    private suspend fun makeCollection(name: String, vararg titles: Title): Long {
        val id = (collections.create(name) as CollectionResult.Saved).collection.id
        collections.addTitles(id, titles.toList())
        return id
    }

    private fun decoded() = (ListsFileCodec.decode(writer.written.single().second) as DecodeResult.Valid).file

    // --- main export ---

    @Test
    fun `the main export holds ticked collections and counts their titles`() = runTest {
        makeCollection("Road trip", a, b)
        val selection = ExportSelection.initial(transfer.counts(), transfer.collectionCounts())
        val result = exporter.export(selection) as ExportResult.Success
        assertEquals("tv-guide-export-2026-11-07.json", result.file.fileName)
        assertEquals(2, result.titleCount)
        assertEquals(listOf("Road trip"), decoded().collections.map { it.name })
    }

    @Test
    fun `the main export records Last export with the collection titles included`() = runTest {
        taste.toggleLike(a)
        makeCollection("Road trip", a, b)
        exporter.export(ExportSelection.initial(transfer.counts(), transfer.collectionCounts()))
        assertEquals(LastExport(clock.instant(), 3), lastExportStore.lastExport.first())
    }

    // --- quick share: one collection ---

    @Test
    fun `quick share of one collection writes a file named after it with just that collection`() = runTest {
        val id = makeCollection("Sunday night", a, b)
        makeCollection("Other", a)
        val result = exporter.exportCollection(id) as ExportResult.Success
        assertEquals("tv-guide-collection-sunday-night-2026-11-07.json", result.file.fileName)
        assertEquals(2, result.titleCount)
        val file = decoded()
        assertEquals(listOf("Sunday night"), file.collections.map { it.name })
        assertTrue(file.lists.values.all { it.isEmpty() })
    }

    @Test
    fun `quick share does not update Last export`() = runTest {
        val id = makeCollection("Sunday night", a)
        exporter.exportCollection(id)
        exporter.exportAllCollections()
        assertEquals(earlierExport, lastExportStore.lastExport.first())
    }

    @Test
    fun `quick share of an empty collection is blocked and writes nothing`() = runTest {
        val id = makeCollection("Empty")
        assertEquals(ExportResult.Blocked, exporter.exportCollection(id))
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `quick share of a collection that no longer exists is blocked`() = runTest {
        assertEquals(ExportResult.Blocked, exporter.exportCollection(42L))
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `quick share fails cleanly when the file cannot be written`() = runTest {
        val id = makeCollection("Sunday night", a)
        writer.failWith = IOException("disk full")
        assertEquals(ExportResult.Failed, exporter.exportCollection(id))
    }

    // --- quick share: all collections ---

    @Test
    fun `quick share of all collections writes the non-empty ones`() = runTest {
        makeCollection("One", a)
        makeCollection("Empty")
        makeCollection("Two", a, b)
        val result = exporter.exportAllCollections() as ExportResult.Success
        assertEquals("tv-guide-collections-2026-11-07.json", result.file.fileName)
        assertEquals(3, result.titleCount)
        assertEquals(setOf("One", "Two"), decoded().collections.map { it.name }.toSet())
    }

    @Test
    fun `quick share of all collections is blocked when there are none or all are empty`() = runTest {
        assertEquals(ExportResult.Blocked, exporter.exportAllCollections())
        makeCollection("Empty")
        assertEquals(ExportResult.Blocked, exporter.exportAllCollections())
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `quick share does not put liked or watch later titles in the file`() = runTest {
        taste.toggleLike(b)
        makeCollection("Sunday night", a)
        exporter.exportAllCollections()
        assertTrue(decoded().lists.values.all { it.isEmpty() })
    }
}
