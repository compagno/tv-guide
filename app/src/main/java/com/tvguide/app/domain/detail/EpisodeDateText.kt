package com.tvguide.app.domain.detail

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dates on the detail tiles. Always English (like the rest of the app) and always with the year, because an
 * episode date from last year looks the same as one from this year without it.
 */
object EpisodeDateText {
    private val LAST_AIRED_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val COMING_SOON_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)

    /** "12 Mar 2026" (no weekday: the episode is already out). */
    fun lastAired(date: LocalDate): String = LAST_AIRED_FORMAT.format(date)

    /** "Sat 14 Nov 2026" (the weekday helps to plan for an upcoming episode). */
    fun comingSoon(date: LocalDate): String = COMING_SOON_FORMAT.format(date)
}
