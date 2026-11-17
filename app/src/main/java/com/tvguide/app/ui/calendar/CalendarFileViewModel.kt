package com.tvguide.app.ui.calendar

import androidx.lifecycle.ViewModel
import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.ExportedFile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Writes the .ics text to the app's cache (the same folder and FileProvider as the lists export) so a calendar app can open it. */
@HiltViewModel
class CalendarFileViewModel @Inject constructor(private val writer: ExportFileWriter) : ViewModel() {
    /** Saves [text] as a file and returns where it is. */
    suspend fun write(text: String): ExportedFile = writer.write(FILE_NAME, text)

    private companion object {
        const val FILE_NAME = "Nudge-releases.ics"
    }
}
