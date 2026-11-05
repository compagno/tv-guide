package com.tvguide.app.data.local.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

/** Saved TVmaze service lookups. */
@Dao
interface ServiceLookupDao {
    @Query("SELECT * FROM service_lookup WHERE imdbId IN (:ids)")
    suspend fun load(ids: List<String>): List<ServiceLookupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<ServiceLookupEntity>)
}

/** The app's local database. */
@Database(
    entities = [CachedTitleEntity::class, FavouriteTitleEntity::class, ScanLogEntity::class, ServiceLookupEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cachedTitleDao(): CachedTitleDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun serviceLookupDao(): ServiceLookupDao
}

/**
 * Version 2 -> 3: TV titles are now identified by IMDb id instead of the TVmaze id, and a table for saved
 * service lookups is added. Old TV favourites (ids like "tv123") are dropped by owner decision; movie favourites
 * stay. The cache and the scan log are emptied so the next scan refills them with the new ids.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM favourites WHERE kind = 'TV'")
        db.execSQL("DELETE FROM cached_titles")
        db.execSQL("DELETE FROM scan_log")
        db.execSQL("CREATE TABLE IF NOT EXISTS `service_lookup` (`imdbId` TEXT NOT NULL, `service` TEXT, PRIMARY KEY(`imdbId`))")
    }
}

/**
 * Version 1 -> 2: titles get popularity, premiere date and an ended flag.
 * Columns are added, so favourites keep all their data. The cache and the scan log are emptied: old cached
 * rows have no premiere date and would hide every TV show until the 24h skip ends. The next scan refills them.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("cached_titles", "favourites")) {
            db.execSQL("ALTER TABLE $table ADD COLUMN popularity INTEGER")
            db.execSQL("ALTER TABLE $table ADD COLUMN premiered TEXT")
            db.execSQL("ALTER TABLE $table ADD COLUMN isEnded INTEGER NOT NULL DEFAULT 0")
        }
        db.execSQL("DELETE FROM cached_titles")
        db.execSQL("DELETE FROM scan_log")
    }
}
