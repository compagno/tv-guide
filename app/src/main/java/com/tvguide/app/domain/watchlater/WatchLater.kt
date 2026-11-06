package com.tvguide.app.domain.watchlater

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** A title on the Watch later list with the moment it was added (used for ordering). */
data class WatchLaterEntry(val title: Title, val addedAt: Instant)

/** What a toggle did, so it can be undone. */
data class WatchLaterChange(val title: Title, val added: Boolean, val entryAddedAt: Instant)

/** Raw storage for Watch later (Room). */
interface WatchLaterStore {
    fun observeAll(): Flow<List<WatchLaterEntry>>
    suspend fun upsert(entry: WatchLaterEntry)
    suspend fun delete(id: String)
}

/** Watch later rules: no duplicates, newest first, undo. Independent of Liked / Disliked (own store, no alerts). */
class WatchLaterRepository(
    private val store: WatchLaterStore,
    private val clock: Clock,
) {
    /** Titles of one section, newest first. */
    fun observe(kind: TitleKind): Flow<List<Title>> = store.observeAll().map { entries ->
        entries.filter { it.title.kind == kind }.sortedByDescending { it.addedAt }.map { it.title }
    }

    /** Ids of all titles on the list (both sections), for bookmark state. */
    fun observeIds(): Flow<Set<String>> = store.observeAll().map { entries -> entries.map { it.title.id }.toSet() }

    /** Adds the title if it is not on the list, removes it if it is. */
    suspend fun toggle(title: Title): WatchLaterChange {
        val existing = store.observeAll().first().firstOrNull { it.title.id == title.id }
        if (existing != null) {
            store.delete(existing.title.id)
            return WatchLaterChange(existing.title, added = false, entryAddedAt = existing.addedAt)
        }
        val addedAt = clock.instant()
        store.upsert(WatchLaterEntry(title, addedAt))
        return WatchLaterChange(title, added = true, entryAddedAt = addedAt)
    }

    /** Every entry (both sections), for export and for undoing an import. */
    suspend fun snapshot(): List<WatchLaterEntry> = store.observeAll().first()

    /** Saves [entries]. Used by import. */
    suspend fun saveAll(entries: List<WatchLaterEntry>) = entries.forEach { store.upsert(it) }

    /** Removes the titles with these [ids]. Used by import. */
    suspend fun removeAll(ids: Collection<String>) = ids.forEach { store.delete(it) }

    /** Makes the list equal to [saved] again (undo of an import). Safe to call twice. */
    suspend fun restore(saved: List<WatchLaterEntry>) {
        val keptIds = saved.map { it.title.id }.toSet()
        removeAll(snapshot().map { it.title.id }.filter { it !in keptIds })
        saveAll(saved)
    }

    /** Reverses [change]. Safe to call twice. A re-added title returns to its old position. */
    suspend fun undo(change: WatchLaterChange) {
        if (change.added) store.delete(change.title.id)
        else store.upsert(WatchLaterEntry(change.title, change.entryAddedAt))
    }
}
