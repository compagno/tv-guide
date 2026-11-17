package com.tvguide.app.data.local.db

import com.tvguide.app.domain.cast.CreditsStore
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.SavedCredits
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.CollectionStore
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.watchlater.WatchLaterEntry
import com.tvguide.app.domain.watchlater.WatchLaterStore
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.taste.TasteStore
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanLog
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.service.ServiceCache
import com.tvguide.app.domain.watchlist.RuntimeSink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** [TitleCache] on top of Room. */
class RoomTitleCache(private val dao: CachedTitleDao) : TitleCache {
    override suspend fun load(kind: TitleKind): List<Title> = dao.load(kind.name).map { it.toTitle() }

    override suspend fun replaceAll(kind: TitleKind, titles: List<Title>) {
        dao.replaceAll(kind.name, titles.mapIndexed { index, title -> title.toCachedEntity(index) })
    }
}

/** [ScanLog] on top of Room. */
class RoomScanLog(private val dao: ScanLogDao) : ScanLog {
    override suspend fun lastScans(kind: TitleKind): Map<ScanRequest, Instant> =
        dao.load(kind.name).mapNotNull { row ->
            requestFromKey(row.requestKey)?.let { it to Instant.ofEpochMilli(row.scannedAtMillis) }
        }.toMap()

    override suspend fun record(kind: TitleKind, requests: Set<ScanRequest>, at: Instant) {
        dao.upsertAll(requests.map { ScanLogEntity(kind.name, it.requestKey(), at.toEpochMilli()) })
    }
}

/** [ServiceCache] on top of Room. */
class RoomServiceCache(private val dao: ServiceLookupDao) : ServiceCache {
    override suspend fun load(imdbIds: Collection<String>): Map<String, Service?> =
        // Chunks keep each SQL query below SQLite's limit on the number of "?" placeholders.
        imdbIds.chunked(LOAD_CHUNK_SIZE).flatMap { dao.load(it) }.associate { row -> row.imdbId to serviceFromName(row.service) }

    override suspend fun save(entries: Map<String, Service?>) {
        dao.upsertAll(entries.map { (imdbId, service) -> ServiceLookupEntity(imdbId, service?.name) })
    }

    private companion object {
        const val LOAD_CHUNK_SIZE = 500
    }
}

/** [TasteStore] on top of Room. The shared primary key makes an upsert replace the other opinion. */
class RoomTasteStore(private val dao: TasteDao) : TasteStore {
    override fun observeAll(): Flow<List<TasteEntry>> = dao.observeAll().map { rows ->
        rows.map { TasteEntry(it.toTitle(), tasteFromName(it.taste), Instant.ofEpochMilli(it.addedAtMillis)) }
    }

    override suspend fun upsert(entry: TasteEntry) {
        // A refresh without a runtime keeps the one already saved.
        val runtime = entry.title.runtimeMinutes ?: dao.runtimeOf(entry.title.id)
        dao.upsert(entry.title.copy(runtimeMinutes = runtime).toTasteEntity(entry.taste, entry.addedAt.toEpochMilli()))
    }

    override suspend fun delete(id: String) = dao.delete(id)
}

/** [WatchLaterStore] on top of Room. */
class RoomWatchLaterStore(private val dao: WatchLaterDao) : WatchLaterStore {
    override fun observeAll(): Flow<List<WatchLaterEntry>> = dao.observeAll().map { rows ->
        rows.map { WatchLaterEntry(it.toTitle(), Instant.ofEpochMilli(it.addedAtMillis)) }
    }

    override suspend fun upsert(entry: WatchLaterEntry) {
        // A refresh without a runtime keeps the one already saved.
        val runtime = entry.title.runtimeMinutes ?: dao.runtimeOf(entry.title.id)
        dao.upsert(entry.title.copy(runtimeMinutes = runtime).toWatchLaterEntity(entry.addedAt.toEpochMilli()))
    }

    override suspend fun delete(id: String) = dao.delete(id)
}

/** [TitleDetailsStore] on top of Room. Episodes and cast are kept as JSON text (see `DetailsJson`). */
class RoomTitleDetailsStore(private val dao: TitleDetailsDao) : TitleDetailsStore {
    override suspend fun load(id: String): SavedTitleDetails? = dao.load(id)?.toSavedDetails()

    override suspend fun save(saved: SavedTitleDetails) {
        dao.upsert(saved.toEntity())
    }
}

/** [CollectionStore] on top of Room. */
class RoomCollectionStore(private val dao: CollectionDao) : CollectionStore {
    override fun observeAll(): Flow<List<TitleCollection>> = dao.observeAll().map { rows ->
        rows.map { row ->
            TitleCollection(
                id = row.collection.id,
                name = row.collection.name,
                createdAt = Instant.ofEpochMilli(row.collection.createdAtMillis),
                entries = row.titles.map { it.toEntry() },
            )
        }
    }

    override suspend fun insert(name: String, createdAt: Instant): Long =
        dao.insert(CollectionEntity(name = name, createdAtMillis = createdAt.toEpochMilli()))

    override suspend fun rename(id: Long, name: String) = dao.rename(id, name)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun putEntry(collectionId: Long, entry: CollectionEntry) = dao.putTitle(entry.toEntity(collectionId))

    override suspend fun removeEntry(collectionId: Long, titleId: String) = dao.removeTitle(collectionId, titleId)

    override suspend fun upsert(collection: TitleCollection) = dao.upsertWhole(
        CollectionEntity(collection.id, collection.name, collection.createdAt.toEpochMilli()),
        collection.entries.map { it.toEntity(collection.id) },
    )
}

/** Saved credits in Room. */
class RoomCreditsStore(private val dao: PersonCreditsDao) : CreditsStore {
    override suspend fun load(key: String): SavedCredits? = dao.load(key)?.let { row ->
        SavedCredits(
            credits = PersonCredits(tv = row.tvJson.toCredits(), movies = row.moviesJson.toCredits(), tvFound = row.tvFound),
            savedAt = Instant.ofEpochMilli(row.savedAtMillis),
        )
    }

    override suspend fun save(key: String, saved: SavedCredits) = dao.upsert(
        PersonCreditsEntity(
            key = key,
            tvFound = saved.credits.tvFound,
            tvJson = saved.credits.tv.toCreditsJson(),
            moviesJson = saved.credits.movies.toCreditsJson(),
            savedAtMillis = saved.savedAt.toEpochMilli(),
        ),
    )
}

/** [RuntimeSink] on top of Room: fills the runtime on the cache, Liked and Watch later rows of one title (only where it is missing). */
class RoomRuntimeSink(private val db: AppDatabase) : RuntimeSink {
    override suspend fun fill(id: String, minutes: Int) {
        db.cachedTitleDao().setRuntime(id, minutes)
        db.tasteDao().setRuntime(id, minutes)
        db.watchLaterDao().setRuntime(id, minutes)
    }
}
