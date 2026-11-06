package com.tvguide.app.domain.watchlater

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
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

/** Watch later rules: no duplicates, newest first, undo. Independent of Favourites. STUB: written test-first. */
class WatchLaterRepository(
    private val store: WatchLaterStore,
    private val clock: java.time.Clock,
) {
    /** Titles of one section, newest first. */
    fun observe(kind: TitleKind): Flow<List<Title>> = TODO("Watch later feature")

    /** Ids of all titles on the list (both sections). */
    fun observeIds(): Flow<Set<String>> = TODO("Watch later feature")

    /** Adds the title if it is not on the list, removes it if it is. */
    suspend fun toggle(title: Title): WatchLaterChange = TODO("Watch later feature")

    /** Reverses [change]. Safe to call twice. */
    suspend fun undo(change: WatchLaterChange): Unit = TODO("Watch later feature")
}
