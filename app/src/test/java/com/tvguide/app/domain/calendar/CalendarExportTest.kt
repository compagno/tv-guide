package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.episodesOn
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * Which releases go into the calendar file. "Today" is 2026-11-17 and the shown month is a separate input, because
 * "This month" means the month on screen. "Next 3 months" starts today and ends before today plus 3 months
 * (2027-02-17 is NOT included; the design's sample count uses the same boundary).
 */
class CalendarExportTest {
    private val today = LocalDate.of(2026, 11, 17)
    private val november = YearMonth.of(2026, 11)

    private val silo = title("silo", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"))
    private val fallout = title("fallout", "Fallout", service = Service.PRIME_VIDEO, genres = listOf("Action"))

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /** Silo (Liked): 29 Oct, 1 Nov, 30 Nov, 1 Dec, 16 Feb, 17 Feb. Fallout (not liked): 21 Nov, 5 Dec. */
    private val releases = ReleaseCalendar.releases(
        listOf(
            CalendarSource(silo, true, episodesOn(d(2026, 10, 29), d(2026, 11, 1), d(2026, 11, 30), d(2026, 12, 1), d(2027, 2, 16), d(2027, 2, 17))),
            CalendarSource(fallout, false, episodesOn(d(2026, 11, 21), d(2026, 12, 5))),
        ),
        TitleKind.TV,
    )

    private fun select(
        scope: ExportScope = ExportScope.LIKED_ONLY,
        period: ExportPeriod = ExportPeriod.SHOWN_MONTH,
        month: YearMonth = november,
        filters: Filters = Filters.NONE,
    ) = CalendarExport.select(releases, scope, period, month, today, filters)

    @Test
    fun `the defaults are Liked only and the shown month`() {
        assertEquals(ExportScope.LIKED_ONLY, ExportScope.DEFAULT)
        assertEquals(ExportPeriod.SHOWN_MONTH, ExportPeriod.DEFAULT)
    }

    @Test
    fun `Liked only for this month gives the Liked releases of the whole shown month, past days and both edges included`() {
        assertEquals(listOf(d(2026, 11, 1), d(2026, 11, 30)), select().map { it.date })
    }

    @Test
    fun `this month follows the month on screen, not today's month`() {
        assertEquals(listOf(d(2026, 12, 1)), select(month = YearMonth.of(2026, 12)).map { it.date })
    }

    @Test
    fun `everything shown adds the other titles`() {
        assertEquals(
            listOf("silo", "fallout", "silo"),
            select(ExportScope.EVERYTHING_SHOWN).sortedBy { it.date }.map { it.title.id },
        )
    }

    @Test
    fun `everything shown applies the filters to other titles but keeps Liked ones`() {
        val onlyHulu = Filters(services = setOf(Service.HULU))
        assertEquals(listOf("silo", "silo"), select(ExportScope.EVERYTHING_SHOWN, filters = onlyHulu).map { it.title.id })
    }

    @Test
    fun `Liked only ignores the filters completely`() {
        assertEquals(2, select(filters = Filters(services = setOf(Service.HULU))).size)
    }

    @Test
    fun `next 3 months starts today so earlier days are left out`() {
        val dates = select(period = ExportPeriod.NEXT_THREE_MONTHS).map { it.date }
        assertEquals(listOf(d(2026, 11, 30), d(2026, 12, 1), d(2027, 2, 16)), dates)
    }

    @Test
    fun `next 3 months does not include the day exactly three months from today`() {
        assertFalse(d(2027, 2, 17) in select(period = ExportPeriod.NEXT_THREE_MONTHS).map { it.date })
    }

    @Test
    fun `next 3 months includes today itself`() {
        val withToday = ReleaseCalendar.releases(listOf(CalendarSource(silo, true, episodesOn(today))), TitleKind.TV)
        val chosen = CalendarExport.select(withToday, ExportScope.LIKED_ONLY, ExportPeriod.NEXT_THREE_MONTHS, november, today, Filters.NONE)
        assertEquals(1, chosen.size)
    }

    @Test
    fun `the event count equals the size of the selection and is zero for an empty choice`() {
        assertEquals(2, CalendarExport.count(releases, ExportScope.LIKED_ONLY, ExportPeriod.SHOWN_MONTH, november, today, Filters.NONE))
        assertEquals(0, CalendarExport.count(releases, ExportScope.LIKED_ONLY, ExportPeriod.SHOWN_MONTH, YearMonth.of(2027, 1), today, Filters.NONE))
        assertEquals(0, CalendarExport.count(emptyList(), ExportScope.EVERYTHING_SHOWN, ExportPeriod.NEXT_THREE_MONTHS, november, today, Filters.NONE))
    }
}
