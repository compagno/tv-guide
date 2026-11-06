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

/** The user's liked and disliked titles (one row per title, so a title cannot be both). */
@Dao
interface TasteDao {
    @Query("SELECT * FROM taste_titles")
    fun observeAll(): Flow<List<TasteTitleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: TasteTitleEntity)

    @Query("DELETE FROM taste_titles WHERE id = :id")
    suspend fun delete(id: String)
}

/** The Watch later list. */
@Dao
interface WatchLaterDao {
    @Query("SELECT * FROM watch_later")
    fun observeAll(): Flow<List<WatchLaterTitleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: WatchLaterTitleEntity)

    @Query("DELETE FROM watch_later WHERE id = :id")
    suspend fun delete(id: String)
}

/** Saved detail copies. */
@Dao
interface TitleDetailsDao {
    @Query("SELECT * FROM title_details WHERE id = :id")
    suspend fun load(id: String): TitleDetailsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: TitleDetailsEntity)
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
    entities = [
        CachedTitleEntity::class, TasteTitleEntity::class, ScanLogEntity::class, ServiceLookupEntity::class,
        WatchLaterTitleEntity::class, TitleDetailsEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cachedTitleDao(): CachedTitleDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun tasteDao(): TasteDao
    abstract fun serviceLookupDao(): ServiceLookupDao
    abstract fun watchLaterDao(): WatchLaterDao
    abstract fun titleDetailsDao(): TitleDetailsDao
}

/**
 * Version 4 -> 5 (Liked and Disliked): the favourites table becomes `taste_titles` with a `taste` column. Every stored
 * favourite is copied as LIKED, with all its data and its added time; Disliked starts empty. Nothing else is touched.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `taste_titles` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`service` TEXT, `genres` TEXT NOT NULL, `imageUrl` TEXT, `year` INTEGER, `rating` REAL, `popularity` INTEGER, " +
                "`premiered` TEXT, `isEnded` INTEGER NOT NULL DEFAULT 0, `addedAtMillis` INTEGER NOT NULL, `taste` TEXT NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "INSERT INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
                "SELECT id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, 'LIKED' FROM favourites",
        )
        db.execSQL("DROP TABLE favourites")
    }
}

/**
 * Version 3 -> 4: adds the Watch later list and the saved detail copies. Only new tables are created, so
 * favourites, the title cache and the scan log keep every row.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `watch_later` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`service` TEXT, `genres` TEXT NOT NULL, `imageUrl` TEXT, `year` INTEGER, `rating` REAL, `popularity` INTEGER, " +
                "`premiered` TEXT, `isEnded` INTEGER NOT NULL DEFAULT 0, `addedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `title_details` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`service` TEXT, `genres` TEXT NOT NULL, `imageUrl` TEXT, `year` INTEGER, `rating` REAL, `premiered` TEXT, " +
                "`isEnded` INTEGER NOT NULL DEFAULT 0, `overview` TEXT, `runtimeMinutes` INTEGER, `episodesJson` TEXT NOT NULL, " +
                "`castJson` TEXT NOT NULL, `trailerUrl` TEXT, `savedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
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
