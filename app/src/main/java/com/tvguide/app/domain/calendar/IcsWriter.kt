package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.model.Service
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** The words of one release as a calendar event, shared by the .ics file and the per-row button. */
object ReleaseText {
    /** Shown when the saved data does not say where a title streams. No data provider is ever named. */
    const val UNKNOWN_SERVICE = "Streaming service"

    /** "Silo - S3E1" for an episode, just the name for a movie. */
    fun summary(release: Release): String {
        val episode = release.episode ?: return release.title.name
        return "${release.title.name} - S${episode.season}E${episode.number}"
    }

    /** "Season 3, Episode 1 - Apple TV+" or "Movie - Streaming service". Plain text. */
    fun description(release: Release): String {
        val what = release.episode?.let { "Season ${it.season}, Episode ${it.number}" } ?: "Movie"
        return "$what - ${serviceName(release.title.service)}"
    }

    /** The service name, or [UNKNOWN_SERVICE]. */
    fun serviceName(service: Service?): String = service?.displayName ?: UNKNOWN_SERVICE
}

/** Writes releases as an iCalendar (.ics) text (RFC 5545): all-day events, stable UIDs, no reminders. */
object IcsWriter {
    private const val LINE_BREAK = "\r\n"
    private const val MAX_LINE_BYTES = 75 // RFC 5545: longer lines are folded
    private val STAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    private val DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE

    /** The whole file. [stamp] is the creation time written into every event. */
    fun write(releases: List<Release>, stamp: Instant): String {
        val lines = mutableListOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Nudge//Release calendar//EN", "CALSCALE:GREGORIAN")
        releases.forEach { lines += eventLines(it, stamp) }
        lines += "END:VCALENDAR"
        return lines.joinToString(separator = "") { fold(it) + LINE_BREAK }
    }

    /**
     * The same episode always gets the same UID, even if its air date moves, so importing a newer file updates the
     * event instead of adding a second one.
     */
    fun uidOf(release: Release): String {
        val episode = release.episode
        val part = if (episode == null) "movie" else "s${episode.season}e${episode.number}"
        return "${release.title.id}-$part@nudge"
    }

    private fun eventLines(release: Release, stamp: Instant): List<String> {
        val event = CalendarEventData.of(release)
        return listOf(
            "BEGIN:VEVENT",
            "UID:${uidOf(release)}",
            "DTSTAMP:${STAMP_FORMAT.format(stamp)}",
            "DTSTART;VALUE=DATE:${dateText(event.firstDay)}",
            "DTEND;VALUE=DATE:${dateText(event.dayAfterLast)}", // the end of an all-day event is exclusive
            "SUMMARY:${escape(event.title)}",
            "DESCRIPTION:${escape(event.description)}",
            "TRANSP:TRANSPARENT", // an all-day release should not mark the day as busy
            "END:VEVENT",
        )
    }

    private fun dateText(date: LocalDate) = DATE_FORMAT.format(date)

    private fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")

    /** Splits a long line into lines of at most 75 bytes; each continuation starts with one space. */
    private fun fold(line: String): String {
        if (line.toByteArray().size <= MAX_LINE_BYTES) return line
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var bytes = 0
        // By code point, not by Char: an emoji is two Chars and must never be split between two lines.
        for (codePoint in line.codePoints().toArray()) {
            val text = String(Character.toChars(codePoint))
            val size = text.toByteArray().size
            val limit = if (parts.isEmpty()) MAX_LINE_BYTES else MAX_LINE_BYTES - 1 // the leading space counts
            if (bytes + size > limit) {
                parts += current.toString()
                current.clear()
                bytes = 0
            }
            current.append(text)
            bytes += size
        }
        parts += current.toString()
        return parts.joinToString(LINE_BREAK + " ")
    }
}
