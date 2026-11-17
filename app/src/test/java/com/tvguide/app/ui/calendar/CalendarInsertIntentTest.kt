package com.tvguide.app.ui.calendar

import android.content.Intent
import android.provider.CalendarContract
import com.tvguide.app.domain.calendar.CalendarEventData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The per-row button opens the calendar app's own "new event" screen: no permission, no reminder.
 * An all-day event wants its dates as UTC midnight, whatever the phone's time zone is.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarInsertIntentTest {
    private val data = CalendarEventData(
        title = "Silo - S3E1",
        description = "Season 3, Episode 1 - Apple TV+",
        firstDay = LocalDate.of(2026, 11, 21),
        dayAfterLast = LocalDate.of(2026, 11, 22),
        isAllDay = true,
    )

    private val intent = CalendarInsertIntent.create(data)

    @Test
    fun `it is an insert into the calendar events`() {
        assertEquals(Intent.ACTION_INSERT, intent.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, intent.data)
    }

    @Test
    fun `it carries the title and description`() {
        assertEquals("Silo - S3E1", intent.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals("Season 3, Episode 1 - Apple TV+", intent.getStringExtra(CalendarContract.Events.DESCRIPTION))
    }

    @Test
    fun `it is all day and its times are UTC midnight of the first day and the day after`() {
        assertTrue(intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false))
        assertEquals(1_795_219_200_000L, intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1)) // 2026-11-21T00:00Z
        assertEquals(1_795_305_600_000L, intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1)) // 2026-11-22T00:00Z
    }

    @Test
    fun `it sets no reminder`() {
        assertFalse(intent.hasExtra(CalendarContract.Events.HAS_ALARM))
    }
}
