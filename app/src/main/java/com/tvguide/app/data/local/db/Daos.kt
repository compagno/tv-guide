package com.tvguide.app.data.local.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Saved scan results. */
@Dao
interface CachedTitleDao {
    @Query("SELECT * FROM cached_titles WHERE kind = :kind ORDER BY position")
    suspend fun load(kind: String): List<CachedTitleEntity>

    @Query("DELETE FROM cached_titles WHERE kind = :kind")
    suspend fun deleteKind(kind: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<CachedTitleEntity>)

    /** Replaces everything saved for a section in one transaction (no half-written list). */
    @Transaction
    suspend fun replaceAll(kind: String, rows: List<CachedTitleEntity>) {
        deleteKind(kind)
        insertAll(rows)
    }
}

/** The "last scanned" times. */
@Dao
interface ScanLogDao {
    @Query("SELECT * FROM scan_log WHERE kind = :kind")
    suspend fun load(kind: String): List<ScanLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<ScanLogEntity>)
}

/** The user's favourites. */
@Dao
interface FavouriteDao {
    @Query("SELECT * FROM favourites")
    fun observeAll(): Flow<List<FavouriteTitleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: FavouriteTitleEntity)

    @Query("DELETE FROM favourites WHERE id = :id")
    suspend fun delete(id: String)
}

/** The app's local database. */
@Database(
    entities = [CachedTitleEntity::class, FavouriteTitleEntity::class, ScanLogEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cachedTitleDao(): CachedTitleDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun favouriteDao(): FavouriteDao
}
