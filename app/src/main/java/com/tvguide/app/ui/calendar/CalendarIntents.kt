package com.tvguide.app.ui.calendar

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.tvguide.app.domain.calendar.CalendarEventData
import java.time.ZoneOffset

/**
 * The per-row button: opens the calendar app's own "new event" screen filled in. No permission is needed and no
 * reminder is set (the calendar app's default applies).
 */
object CalendarInsertIntent {
    /** An insert intent for [event]. An all-day event wants its times as UTC midnight, whatever the phone's time zone. */
    fun create(event: CalendarEventData): Intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, event.title)
        .putExtra(CalendarContract.Events.DESCRIPTION, event.description)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.isAllDay)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.firstDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.dayAfterLast.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
}

/** Opens the exported .ics file in a calendar app (through the FileProvider address, no storage permission). */
object CalendarFileIntent {
    private const val MIME_TYPE = "text/calendar"

    /** A view intent for the file at [location]; the receiving app gets read access to this one file. */
    fun create(location: Uri, fileName: String): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(location, MIME_TYPE)
        clipData = ClipData.newRawUri(fileName, location) // lets the chosen app read the file
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
