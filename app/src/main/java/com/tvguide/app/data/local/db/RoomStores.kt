package com.tvguide.app.data.local.db

import com.tvguide.app.domain.favourites.FavouriteEntry
import com.tvguide.app.domain.favourites.FavouritesStore
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanLog
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TitleCache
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

/** [FavouritesStore] on top of Room. */
class RoomFavouritesStore(private val dao: FavouriteDao) : FavouritesStore {
    override fun observeAll(): Flow<List<FavouriteEntry>> = dao.observeAll().map { rows ->
        rows.map { FavouriteEntry(it.toTitle(), Instant.ofEpochMilli(it.addedAtMillis)) }
    }

    override suspend fun upsert(entry: FavouriteEntry) {
        dao.upsert(entry.title.toFavouriteEntity(entry.addedAt.toEpochMilli()))
    }

    override suspend fun delete(id: String) = dao.delete(id)
}
