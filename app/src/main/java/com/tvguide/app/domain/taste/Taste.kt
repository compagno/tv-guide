package com.tvguide.app.domain.taste

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** What the user thinks of a title. A title is liked, disliked or neither, never both. */
enum class Taste { LIKED, DISLIKED }

/** A saved opinion with the moment it was given (used for ordering, newest first). */
data class TasteEntry(val title: Title, val taste: Taste, val addedAt: Instant)

/**
 * What a tap did, so it can be undone (snackbar "Undo"): [previous] is the entry before the tap (null = none),
 * [now] is the opinion after the tap (null = the title is neutral).
 */
data class TasteChange(val title: Title, val previous: TasteEntry?, val now: Taste?)

/**
 * Raw storage for likes and dislikes. [upsert] must REPLACE any entry with the same id; that is what keeps
 * Liked and Disliked exclusive.
 */
interface TasteStore {
    fun observeAll(): Flow<List<TasteEntry>>
    suspend fun upsert(entry: TasteEntry)
    suspend fun delete(id: String)
}

/** Liked / Disliked rules: exclusive, newest first, undo. Filters never apply here. */
class TasteRepository(
    private val store: TasteStore,
    private val clock: Clock,
) {
    /** Titles of one section with the given opinion, newest first. */
    fun observe(kind: TitleKind, taste: Taste): Flow<List<Title>> = store.observeAll().map { entries ->
        entries.filter { it.taste == taste && it.title.kind == kind }.sortedByDescending { it.addedAt }.map { it.title }
    }

    /** Ids of all titles (both sections) with the given opinion, for icon state. */
    fun observeIds(taste: Taste): Flow<Set<String>> = store.observeAll().map { entries ->
        entries.filter { it.taste == taste }.map { it.title.id }.toSet()
    }

    /** How many titles (both sections) have the given opinion; follows every change. */
    fun observeCount(taste: Taste): Flow<Int> = store.observeAll().map { entries -> entries.count { it.taste == taste } }

    /** Likes the title; tapping again removes the like. A dislike is cleared. */
    suspend fun toggleLike(title: Title): TasteChange = toggle(title, Taste.LIKED)

    /** Dislikes the title; tapping again removes the dislike. A like is cleared. */
    suspend fun toggleDislike(title: Title): TasteChange = toggle(title, Taste.DISLIKED)

    private suspend fun toggle(title: Title, taste: Taste): TasteChange {
        val existing = store.observeAll().first().firstOrNull { it.title.id == title.id }
        if (existing?.taste == taste) {
            store.delete(title.id)
            return TasteChange(existing.title, existing, now = null)
        }
        store.upsert(TasteEntry(title, taste, clock.instant())) // replaces the other opinion, if any
        return TasteChange(title, existing, now = taste)
    }

    /** Every saved opinion (both sections), for export and for undoing an import. */
    suspend fun snapshot(): List<TasteEntry> = store.observeAll().first()

    /** Saves [entries]; an entry replaces the same title's older opinion. Used by import. */
    suspend fun saveAll(entries: List<TasteEntry>) = entries.forEach { store.upsert(it) }

    /** Removes the opinions of the titles with these [ids]. Used by import. */
    suspend fun removeAll(ids: Collection<String>) = ids.forEach { store.delete(it) }

    /** Makes the saved opinions equal to [saved] again (undo of an import). Safe to call twice. */
    suspend fun restore(saved: List<TasteEntry>) {
        val keptIds = saved.map { it.title.id }.toSet()
        removeAll(snapshot().map { it.title.id }.filter { it !in keptIds })
        saveAll(saved)
    }

    /** Reverses [change]. Safe to call twice. A restored entry returns to its old position. */
    suspend fun undo(change: TasteChange) {
        val previous = change.previous
        if (previous == null) store.delete(change.title.id) else store.upsert(previous)
    }
}

/** Hiding rules for disliked titles. "Show disliked" (a main filter) switches all of them off. */
object DislikeRules {
    /** A title is related to a disliked one when they share at least this many genres. */
    const val RELATED_GENRE_COUNT = 3

    /** [titles] without the disliked ones (by id), order kept. Related titles stay. */
    fun hideDisliked(titles: List<Title>, dislikedIds: Set<String>, filters: Filters): List<Title> =
        if (filters.showDisliked || dislikedIds.isEmpty()) titles else titles.filter { it.id !in dislikedIds }

    /** True when [candidate] shares [RELATED_GENRE_COUNT] or more genres (ignoring case) with [disliked]. */
    fun isRelated(candidate: Title, disliked: Title): Boolean {
        val dislikedGenres = disliked.genres.map { it.lowercase() }.toSet()
        if (dislikedGenres.size < RELATED_GENRE_COUNT) return false
        return candidate.genres.map { it.lowercase() }.toSet().count { it in dislikedGenres } >= RELATED_GENRE_COUNT
    }
}
