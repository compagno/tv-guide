package com.tvguide.app.testutil

import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.CollectionStore
import com.tvguide.app.domain.collections.TitleCollection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

/** Collection storage in memory, with Room-like ids (1, 2, 3, ...). Entries are kept in the order they were written. */
class InMemoryCollectionStore : CollectionStore {
    private val state = MutableStateFlow<List<TitleCollection>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<TitleCollection>> = state

    override suspend fun insert(name: String, createdAt: Instant): Long {
        val id = nextId++
        state.value = state.value + TitleCollection(id, name, createdAt, emptyList())
        return id
    }

    override suspend fun rename(id: Long, name: String) = change(id) { it.copy(name = name) }

    override suspend fun delete(id: Long) {
        state.value = state.value.filterNot { it.id == id }
    }

    override suspend fun putEntry(collectionId: Long, entry: CollectionEntry) = change(collectionId) { collection ->
        collection.copy(entries = collection.entries.filterNot { it.title.id == entry.title.id } + entry)
    }

    override suspend fun removeEntry(collectionId: Long, titleId: String) = change(collectionId) { collection ->
        collection.copy(entries = collection.entries.filterNot { it.title.id == titleId })
    }

    override suspend fun upsert(collection: TitleCollection) {
        val others = state.value.filterNot { it.id == collection.id }
        state.value = others + collection
        nextId = maxOf(nextId, collection.id + 1)
    }

    private fun change(id: Long, edit: (TitleCollection) -> TitleCollection) {
        state.value = state.value.map { if (it.id == id) edit(it) else it }
    }
}
