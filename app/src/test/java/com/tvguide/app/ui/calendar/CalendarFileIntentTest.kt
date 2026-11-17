package com.tvguide.app.ui.calendar

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opening the exported file: a view intent for text/calendar that lets the calendar app read the file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarFileIntentTest {
    private val location = Uri.parse("content://com.tvguide.app.exports/exports/Nudge-releases.ics")
    private val intent = CalendarFileIntent.create(location, "Nudge-releases.ics")

    @Test
    fun `it views the file as a calendar`() {
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(location, intent.data)
        assertEquals("text/calendar", intent.type)
    }

    @Test
    fun `it grants the receiving app read access to the file`() {
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(location, intent.clipData!!.getItemAt(0).uri)
    }
}
