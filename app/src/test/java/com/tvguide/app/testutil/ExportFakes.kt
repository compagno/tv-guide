package com.tvguide.app.testutil

import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.LastExport
import com.tvguide.app.domain.exchange.LastExportStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** File writer that remembers what it wrote; can fail, and can be held back until [gate] is completed. */
class RecordingFileWriter : ExportFileWriter {
    var failWith: Exception? = null
    var gate: CompletableDeferred<Unit>? = null
    val written = mutableListOf<Pair<String, String>>()

    override suspend fun write(fileName: String, text: String): ExportedFile {
        gate?.await()
        failWith?.let { throw it }
        written += fileName to text
        return ExportedFile(fileName, "content://exports/$fileName")
    }
}

/** "Last export" in memory, optionally seeded with an earlier export. */
class InMemoryLastExportStore(initial: LastExport? = null) : LastExportStore {
    private val state = MutableStateFlow(initial)
    override val lastExport: Flow<LastExport?> = state
    override suspend fun record(export: LastExport) {
        state.value = export
    }
}
