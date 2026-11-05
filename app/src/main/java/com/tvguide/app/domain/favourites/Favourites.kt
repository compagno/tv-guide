package com.tvguide.app.domain.favourites

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** A saved favourite with the moment it was added (used for ordering). */
data class FavouriteEntry(val title: Title, val addedAt: Instant)

/** What a toggle did, so it can be undone (snackbar "Undo"). */
data class FavouriteChange(val title: Title, val added: Boolean, val entryAddedAt: Instant)

/** Raw storage for favourites (Room). Keeps a full snapshot of each title. */
interface FavouritesStore {
    fun observeAll(): Flow<List<FavouriteEntry>>
    suspend fun upsert(entry: FavouriteEntry)
    suspend fun delete(id: String)
}

/** Favourites rules: no duplicates, newest first, undo. Filters never apply here. */
class FavouritesRepository(
    private val store: FavouritesStore,
    private val clock: Clock,
) {
    /** Favourites of one section, newest first. */
    fun observe(kind: TitleKind): Flow<List<Title>> = store.observeAll().map { entries ->
        entries.filter { it.title.kind == kind }.sortedByDescending { it.addedAt }.map { it.title }
    }

    /** Ids of all favourites (both sections), for heart state. */
    fun observeIds(): Flow<Set<String>> = store.observeAll().map { entries -> entries.map { it.title.id }.toSet() }

    /** Adds the title if it is not a favourite, removes it if it is. */
    suspend fun toggle(title: Title): FavouriteChange {
        val existing = store.observeAll().first().firstOrNull { it.title.id == title.id }
        if (existing != null) {
            store.delete(existing.title.id)
            return FavouriteChange(existing.title, added = false, entryAddedAt = existing.addedAt)
        }
        val addedAt = clock.instant()
        store.upsert(FavouriteEntry(title, addedAt))
        return FavouriteChange(title, added = true, entryAddedAt = addedAt)
    }

    /** Reverses [change]. Safe to call twice. A re-added title returns to its old position. */
    suspend fun undo(change: FavouriteChange) {
        if (change.added) store.delete(change.title.id)
        else store.upsert(FavouriteEntry(change.title, change.entryAddedAt))
    }
}
