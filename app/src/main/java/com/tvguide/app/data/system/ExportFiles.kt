package com.tvguide.app.data.system

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.ExportedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Writes the export file into the app's cache folder and returns a content address for the share sheet. */
class CacheExportFileWriter(private val context: Context) : ExportFileWriter {
    override suspend fun write(fileName: String, text: String): ExportedFile = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        // Only the newest export is needed; older ones just take space.
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, fileName)
        file.writeText(text, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
        ExportedFile(fileName, uri.toString())
    }
}

/** A file the user picked: its name (for the Import sheet) and its text. */
data class PickedFile(val name: String, val text: String)

/** Reads the file the user picked in the system file picker. */
interface PickedFileReader {
    /** Reads [location] (a content address). Throws when it cannot be read or is far too big to be a lists file. */
    suspend fun read(location: String): PickedFile
}

/** [PickedFileReader] on top of the content resolver. */
class ContentResolverFileReader(private val context: Context) : PickedFileReader {
    override suspend fun read(location: String): PickedFile = withContext(Dispatchers.IO) {
        val uri = Uri.parse(location)
        val bytes = context.contentResolver.openInputStream(uri)?.use { readAtMost(it, MAX_BYTES) }
            ?: throw IOException("Cannot open $location")
        PickedFile(displayName(uri), bytes.toString(Charsets.UTF_8))
    }

    /** Reads [input] completely, but gives up with an exception as soon as it holds more than [limit] bytes. */
    private fun readAtMost(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return output.toByteArray()
            output.write(buffer, 0, count)
            if (output.size() > limit) throw IOException("File is too big")
        }
    }

    private fun displayName(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()

    private companion object {
        /** A list of a few thousand titles is well under 5 MB. */
        const val MAX_BYTES = 5 * 1024 * 1024
        const val BUFFER_BYTES = 8 * 1024
    }
}
