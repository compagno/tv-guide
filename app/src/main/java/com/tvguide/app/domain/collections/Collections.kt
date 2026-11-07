package com.tvguide.app.domain.collections

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** A title inside a collection: its own saved copy and the moment it was added (newest first when shown). */
data class CollectionEntry(val title: Title, val addedAt: Instant)

/**
 * A user-made collection. [entries] are kept in storage order; use [titles] / [titlesOf] for display order.
 * Each collection keeps its own copy of every title, so removing a title elsewhere never changes a collection.
 */
data class TitleCollection(
    val id: Long,
    val name: String,
    val createdAt: Instant,
    val entries: List<CollectionEntry>,
) {
    /** All titles, newest added first. */
    val titles: List<Title> get() = entries.sortedByDescending { it.addedAt }.map { it.title }

    /** Titles of one section, newest added first. */
    fun titlesOf(kind: TitleKind): List<Title> = titles.filter { it.kind == kind }

    /** True when the title with [titleId] is inside. */
    fun contains(titleId: String): Boolean = entries.any { it.title.id == titleId }
}

/** Raw storage for collections (Room). */
interface CollectionStore {
    /** All collections with their titles; follows every change. */
    fun observeAll(): Flow<List<TitleCollection>>

    /** Creates an empty collection and returns its new id. */
    suspend fun insert(name: String, createdAt: Instant): Long
    /** Changes only the name of collection [id]. */
    suspend fun rename(id: Long, name: String)

    /** Deletes the collection and its titles. */
    suspend fun delete(id: Long)

    /** Saves the entry; an entry of the same title in the same collection is replaced. */
    suspend fun putEntry(collectionId: Long, entry: CollectionEntry)
    /** Removes one title from one collection. */
    suspend fun removeEntry(collectionId: Long, titleId: String)

    /** Writes a whole collection with its id: the name, time and exactly these entries. */
    suspend fun upsert(collection: TitleCollection)
}

/** Why a collection name is not accepted. */
enum class NameProblem { BLANK, TOO_LONG, DUPLICATE }

/** Name rules of the create / rename dialog: trimmed, not empty, at most [MAX_LENGTH] characters, unique ignoring case. */
object CollectionNameRules {
    /** Longest allowed name. */
    const val MAX_LENGTH = 40

    /** The name as it is saved: without spaces around it. */
    fun clean(name: String): String = name.trim()

    /** The problem with [name], or null when it is fine. [ignoringId] is the collection being renamed. */
    fun check(name: String, existing: List<TitleCollection>, ignoringId: Long? = null): NameProblem? {
        val cleaned = clean(name)
        return when {
            cleaned.isEmpty() -> NameProblem.BLANK
            cleaned.length > MAX_LENGTH -> NameProblem.TOO_LONG
            existing.any { it.id != ignoringId && it.name.equals(cleaned, ignoreCase = true) } -> NameProblem.DUPLICATE
            else -> null
        }
    }
}

/** Result of creating or renaming a collection. */
sealed interface CollectionResult {
    /** The name was fine; [collection] is the saved collection. */
    data class Saved(val collection: TitleCollection) : CollectionResult
    /** The name was not accepted; nothing was saved. [problem] says why. */
    data class Rejected(val problem: NameProblem) : CollectionResult
}

/** What a delete removed, so [CollectionRepository.undoDelete] can bring it back. */
data class DeletedCollection(val collection: TitleCollection)

/** What a removal took out of a collection, so [CollectionRepository.undoRemove] can put it back in the same place. */
data class RemovedEntry(val collectionId: Long, val collectionName: String, val entry: CollectionEntry)

/** The rules of collections: unique names, own copies of titles, several collections per title, undo. */
class CollectionRepository(
    private val store: CollectionStore,
    private val clock: Clock,
) {
    /** All collections, newest created first. */
    fun observeAll(): Flow<List<TitleCollection>> = store.observeAll().map { all ->
        all.sortedWith(compareByDescending<TitleCollection> { it.createdAt }.thenByDescending { it.id })
    }

    /** Creates a collection with [titles] inside (the first is the newest), or says why the name is not accepted. */
    suspend fun create(name: String, titles: List<Title> = emptyList()): CollectionResult {
        val problem = CollectionNameRules.check(name, current())
        if (problem != null) return CollectionResult.Rejected(problem)
        val id = store.insert(CollectionNameRules.clean(name), clock.instant())
        addTitles(id, titles)
        return CollectionResult.Saved(find(id)!!)
    }

    /** Renames a collection, or says why the name is not accepted. */
    suspend fun rename(id: Long, name: String): CollectionResult {
        if (find(id) == null) return CollectionResult.Rejected(NameProblem.BLANK)
        val problem = CollectionNameRules.check(name, current(), ignoringId = id)
        if (problem != null) return CollectionResult.Rejected(problem)
        store.rename(id, CollectionNameRules.clean(name))
        return CollectionResult.Saved(find(id)!!)
    }

    /** Deletes a collection. Returns what is needed to undo, or null when there is no such collection. */
    suspend fun delete(id: Long): DeletedCollection? {
        val collection = find(id) ?: return null
        store.delete(id)
        return DeletedCollection(collection)
    }

    /**
     * Brings a deleted collection back with its id, time and titles. When its name was taken in the meantime it
     * returns as "<name> (2)" (then (3) ...), still within the name length limit.
     */
    suspend fun undoDelete(deleted: DeletedCollection) {
        val others = current().filter { it.id != deleted.collection.id }
        val name = freeName(deleted.collection.name, others)
        store.upsert(deleted.collection.copy(name = name))
    }

    /**
     * Adds [titles] that are not inside yet; the first of them becomes the newest entry.
     * Returns how many were really added.
     */
    suspend fun addTitles(id: Long, titles: List<Title>): Int {
        val collection = find(id) ?: return 0
        val fresh = titles.distinctBy { it.id }.filterNot { collection.contains(it.id) }
        val start = listOfNotNull(clock.instant(), collection.entries.maxOfOrNull { it.addedAt })
            .max().plus(Duration.ofMillis(fresh.size.toLong()))
        fresh.forEachIndexed { index, title -> store.putEntry(id, CollectionEntry(title, start.minusMillis(index.toLong()))) }
        return fresh.size
    }

    /** Adds the title if missing, removes it if present. Returns true when it is inside afterwards. */
    suspend fun toggleTitle(id: Long, title: Title): Boolean {
        val collection = find(id) ?: return false
        if (collection.contains(title.id)) {
            store.removeEntry(id, title.id)
            return false
        }
        addTitles(id, listOf(title))
        return true
    }

    /** Removes a title. Returns what is needed to undo, or null when it was not inside. */
    suspend fun removeTitle(id: Long, titleId: String): RemovedEntry? {
        val collection = find(id) ?: return null
        val entry = collection.entries.firstOrNull { it.title.id == titleId } ?: return null
        store.removeEntry(id, titleId)
        return RemovedEntry(id, collection.name, entry)
    }

    /** Puts a removed title back at its old place. Does nothing when the collection is gone. Safe to call twice. */
    suspend fun undoRemove(removed: RemovedEntry) {
        if (find(removed.collectionId) == null) return
        store.putEntry(removed.collectionId, removed.entry)
    }

    /** Every collection with its titles, for export and for undoing an import. */
    suspend fun snapshot(): List<TitleCollection> = current()

    /** Makes the collections equal to [saved] again (undo of an import). Safe to call twice. */
    suspend fun restore(saved: List<TitleCollection>) {
        val keptIds = saved.map { it.id }.toSet()
        current().filter { it.id !in keptIds }.forEach { store.delete(it.id) }
        saved.forEach { store.upsert(it) }
    }

    private suspend fun current(): List<TitleCollection> = observeAll().first()

    private suspend fun find(id: Long): TitleCollection? = current().firstOrNull { it.id == id }

    private fun freeName(wanted: String, others: List<TitleCollection>): String {
        if (others.none { it.name.equals(wanted, ignoreCase = true) }) return wanted
        var number = 2
        while (true) {
            val suffix = " ($number)"
            val candidate = wanted.take(CollectionNameRules.MAX_LENGTH - suffix.length) + suffix
            if (others.none { it.name.equals(candidate, ignoreCase = true) }) return candidate
            number++
        }
    }
}
