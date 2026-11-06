package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Title
import java.time.Instant
import java.time.LocalDate

/** The lists that can travel in an export file. New lists are added here (and get a new key in [ListsFileCodec]). */
enum class TransferList(val displayName: String) {
    LIKED("Liked"),
    WATCH_LATER("Watch later"),
}

/**
 * The content of an export file: the titles of each list, newest first. A list that is missing or empty has no titles.
 * [exportedAt] is when the file was made (null for hand-written files).
 */
data class ListsFile(
    val version: Int,
    val lists: Map<TransferList, List<Title>>,
    val exportedAt: Instant? = null,
) {
    /** True when no list has a single title. */
    val isEmpty: Boolean get() = lists.values.all { it.isEmpty() }

    /** Number of titles over all lists (a title in two lists counts twice). */
    val titleCount: Int get() = lists.values.sumOf { it.size }

    companion object {
        /** Bump when the format changes in a way an older app could not read. */
        const val CURRENT_VERSION = 1
    }
}

/** What reading a file's text gave. */
sealed interface DecodeResult {
    /** A readable file. */
    data class Valid(val file: ListsFile) : DecodeResult

    /** Not a TV Guide lists file, or damaged. */
    data object Invalid : DecodeResult

    /** Made by a newer app version; [version] is its number. Nothing in it is read. */
    data class NewerVersion(val version: Int) : DecodeResult
}

/** Names the export file after the day it was made, e.g. `tv-guide-lists-2026-11-06.json`. */
object ExportFileName {
    /** File name for an export made on [date]. */
    fun forDate(date: LocalDate): String = "tv-guide-lists-$date.json"
}
