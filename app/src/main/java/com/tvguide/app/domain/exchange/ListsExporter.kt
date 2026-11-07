package com.tvguide.app.domain.exchange

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** When the last export file was made and how many titles it held (shown as "Last export: ..."). */
data class LastExport(val at: Instant, val titleCount: Int)

/** Remembers the [LastExport] between app launches. */
interface LastExportStore {
    /** The last export, or null before the first one. */
    val lastExport: Flow<LastExport?>

    /** Replaces the remembered export. */
    suspend fun record(export: LastExport)
}

/** A file that was written for sharing: its name and where it is (a content address the share sheet can open). */
data class ExportedFile(val fileName: String, val location: String)

/** Puts the export text in a file the share sheet can hand to another app. Throws when it cannot. */
interface ExportFileWriter {
    suspend fun write(fileName: String, text: String): ExportedFile
}

/** What [ListsExporter.export] did. */
sealed interface ExportResult {
    /** The file exists and is ready to share; [titleCount] titles are in it. */
    data class Success(val file: ExportedFile, val titleCount: Int) : ExportResult

    /** Nothing to export (nothing ticked, or the ticked lists are empty). Nothing was written. */
    data object Blocked : ExportResult

    /** The file could not be made. Nothing was recorded. */
    data object Failed : ExportResult
}

/** Makes the export file and remembers "Last export" only when the file was really written. */
class ListsExporter(
    private val transfer: ListsTransfer,
    private val writer: ExportFileWriter,
    private val lastExportStore: LastExportStore,
    private val clock: Clock,
) {
    /** Writes the ticked lists and collections to a file and records "Last export". */
    suspend fun export(selection: ExportSelection): ExportResult {
        if (!selection.canExport) return ExportResult.Blocked
        val result = writeFile({ transfer.buildFile(selection) }, ExportFileName::forDate)
        if (result is ExportResult.Success) lastExportStore.record(LastExport(clock.instant(), result.titleCount))
        return result
    }

    /** Quick share of one collection. Never touches "Last export". Blocked when it is empty or gone. */
    suspend fun exportCollection(id: Long): ExportResult {
        val name = transfer.currentCollections().firstOrNull { it.id == id }?.name ?: return ExportResult.Blocked
        return writeFile({ transfer.buildCollectionsFile(id) }) { date -> ExportFileName.forCollection(name, date) }
    }

    /** Quick share of all collections that have titles. Never touches "Last export". */
    suspend fun exportAllCollections(): ExportResult =
        writeFile({ transfer.buildCollectionsFile(null) }, ExportFileName::forAllCollections)

    /** Builds the file, writes it, and turns every failure into a result. A file without titles is [ExportResult.Blocked]. */
    private suspend fun writeFile(build: suspend () -> ListsFile, fileName: (LocalDate) -> String): ExportResult {
        return try {
            val file = build()
            if (file.isEmpty) return ExportResult.Blocked // nothing ticked, or everything emptied meanwhile
            val name = fileName(LocalDate.ofInstant(clock.instant(), clock.zone))
            val written = writer.write(name, ListsFileCodec.encode(file))
            ExportResult.Success(written, file.titleCount)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ExportResult.Failed
        }
    }
}
