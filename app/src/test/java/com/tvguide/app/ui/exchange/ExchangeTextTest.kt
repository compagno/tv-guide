package com.tvguide.app.ui.exchange

import com.tvguide.app.domain.exchange.LastExport
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The date wording of the Export and import page. */
class ExchangeTextTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val now = Instant.parse("2026-11-06T18:00:00Z")

    @Test
    fun `an export made today says today with the time`() {
        val last = LastExport(Instant.parse("2026-11-06T14:32:00Z"), 17)
        assertEquals("Last export: today 14:32 - 17 titles", ExchangeText.lastExport(last, now, zone))
    }

    @Test
    fun `an export made yesterday says yesterday`() {
        val last = LastExport(Instant.parse("2026-11-05T23:59:00Z"), 1)
        assertEquals("Last export: yesterday 23:59 - 1 title", ExchangeText.lastExport(last, now, zone))
    }

    @Test
    fun `an older export shows the date`() {
        val last = LastExport(Instant.parse("2026-10-01T09:05:00Z"), 3)
        assertEquals("Last export: 1 Oct 2026 09:05 - 3 titles", ExchangeText.lastExport(last, now, zone))
    }

    @Test
    fun `today is decided in the phone time zone not in UTC`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val last = LastExport(Instant.parse("2026-11-06T16:00:00Z"), 2) // 7 Nov 01:00 in Tokyo
        val laterNow = Instant.parse("2026-11-06T17:00:00Z") // 7 Nov 02:00 in Tokyo
        assertEquals("Last export: today 01:00 - 2 titles", ExchangeText.lastExport(last, laterNow, tokyo))
    }

    @Test
    fun `file details show the export date and the count`() {
        assertEquals("Exported 6 Nov 2026 - 10 titles", ExchangeText.fileDetails(Instant.parse("2026-11-06T10:00:00Z"), 10, zone))
    }

    @Test
    fun `file details of a file without a date show only the count`() {
        assertEquals("1 title", ExchangeText.fileDetails(null, 1, zone))
    }
}
