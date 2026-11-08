package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Title
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

/** The lists that can travel in an export file. New lists are added here (and get a new key in [ListsFileCodec]). */
enum class TransferList(val displayName: String) {
    LIKED("Liked"),
    WATCH_LATER("Watch later"),
    DISLIKED("Disliked"),
}

/** One collection in an export file: its name (trimmed, at most 40 characters) and its titles, newest first. */
data class CollectionFile(val name: String, val titles: List<Title>)

/** State of a parent tick that stands for several children: none, some or all of them are on. */
enum class TickState { NONE, SOME, ALL }

/**
 * The content of an export file: the titles of each list and the collections, newest first. A list that is missing
 * or empty has no titles. [exportedAt] is when the file was made (null for hand-written files).
 */
data class ListsFile(
    val version: Int,
    val lists: Map<TransferList, List<Title>>,
    val exportedAt: Instant? = null,
    val collections: List<CollectionFile> = emptyList(),
) {
    /** True when no list and no collection has a single title. */
    val isEmpty: Boolean get() = lists.values.all { it.isEmpty() } && collections.all { it.titles.isEmpty() }

    /** Number of titles over all lists and collections (a title in two places counts twice). */
    val titleCount: Int get() = lists.values.sumOf { it.size } + collections.sumOf { it.titles.size }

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

/** Names the export files after the day they were made, e.g. `tv-guide-export-2026-11-06.json`. */
object ExportFileName {
    /** File name of the main export made on [date]. */
    fun forDate(date: LocalDate): String = "tv-guide-export-$date.json"

    /** Quick share of one collection: `tv-guide-collection-<name>-<date>.json`, the name in lower case with dashes. */
    fun forCollection(name: String, date: LocalDate): String {
        val slug = name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return if (slug.isEmpty()) "tv-guide-collection-$date.json" else "tv-guide-collection-$slug-$date.json"
    }

    /** Quick share of all collections. */
    fun forAllCollections(date: LocalDate): String = "tv-guide-collections-$date.json"
}
