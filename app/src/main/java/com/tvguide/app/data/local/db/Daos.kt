package com.tvguide.app.data.local.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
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
        // A fresh scan may not know the runtime; it must never wipe one that was already saved.
        val savedRuntimes = load(kind).associate { it.id to it.runtimeMinutes }
        deleteKind(kind)
        insertAll(rows.map { if (it.runtimeMinutes == null) it.copy(runtimeMinutes = savedRuntimes[it.id]) else it })
    }

    /** Fills a missing runtime; a runtime that is already saved is never overwritten. */
    @Query("UPDATE cached_titles SET runtimeMinutes = :minutes WHERE id = :id AND runtimeMinutes IS NULL")
    suspend fun setRuntime(id: String, minutes: Int)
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

    /** The saved runtime of a title, or null when there is no row or no runtime. */
    @Query("SELECT runtimeMinutes FROM taste_titles WHERE id = :id")
    suspend fun runtimeOf(id: String): Int?

    /** Fills a missing runtime; a runtime that is already saved is never overwritten. */
    @Query("UPDATE taste_titles SET runtimeMinutes = :minutes WHERE id = :id AND runtimeMinutes IS NULL")
    suspend fun setRuntime(id: String, minutes: Int)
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

    /** The saved runtime of a title, or null when there is no row or no runtime. */
    @Query("SELECT runtimeMinutes FROM watch_later WHERE id = :id")
    suspend fun runtimeOf(id: String): Int?

    /** Fills a missing runtime; a runtime that is already saved is never overwritten. */
    @Query("UPDATE watch_later SET runtimeMinutes = :minutes WHERE id = :id AND runtimeMinutes IS NULL")
    suspend fun setRuntime(id: String, minutes: Int)
}

/** Saved detail copies. */
@Dao
interface TitleDetailsDao {
    @Query("SELECT * FROM title_details WHERE id = :id")
    suspend fun load(id: String): TitleDetailsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: TitleDetailsEntity)
}

/** Saved credits per person: one row per person key, read and replaced as a whole. */
@Dao
interface PersonCreditsDao {
    @Query("SELECT * FROM person_credits WHERE `key` = :key")
    suspend fun load(key: String): PersonCreditsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: PersonCreditsEntity)
}

/** Saved TVmaze service lookups. */
@Dao
interface ServiceLookupDao {
    @Query("SELECT * FROM service_lookup WHERE imdbId IN (:ids)")
    suspend fun load(ids: List<String>): List<ServiceLookupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<ServiceLookupEntity>)
}

/** A collection row together with its title rows. */
data class CollectionWithTitles(
    @Embedded val collection: CollectionEntity,
    @Relation(parentColumn = "id", entityColumn = "collectionId") val titles: List<CollectionTitleEntity>,
)

/** Collections and the copies of titles inside them. */
@Dao
interface CollectionDao {
    @Transaction
    @Query("SELECT * FROM collections")
    fun observeAll(): Flow<List<CollectionWithTitles>>

    @Insert
    suspend fun insert(row: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithId(row: CollectionEntity)

    @Query("UPDATE collections SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTitle(row: CollectionTitleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTitles(rows: List<CollectionTitleEntity>)

    @Query("DELETE FROM collection_titles WHERE collectionId = :collectionId AND id = :titleId")
    suspend fun removeTitle(collectionId: Long, titleId: String)

    @Query("DELETE FROM collection_titles WHERE collectionId = :collectionId")
    suspend fun removeAllTitles(collectionId: Long)

    /** Writes a whole collection (name, time and exactly these titles) in one transaction. */
    @Transaction
    suspend fun upsertWhole(row: CollectionEntity, titles: List<CollectionTitleEntity>) {
        insertWithId(row)
        removeAllTitles(row.id) // the REPLACE above may already have removed them; this makes it certain
        putTitles(titles)
    }
}

/** The app's local database. */
@Database(
    entities = [
        CachedTitleEntity::class, TasteTitleEntity::class, ScanLogEntity::class, ServiceLookupEntity::class,
        WatchLaterTitleEntity::class, TitleDetailsEntity::class, CollectionEntity::class, CollectionTitleEntity::class,
        PersonCreditsEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cachedTitleDao(): CachedTitleDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun tasteDao(): TasteDao
    abstract fun serviceLookupDao(): ServiceLookupDao
    abstract fun watchLaterDao(): WatchLaterDao
    abstract fun titleDetailsDao(): TitleDetailsDao
    abstract fun collectionDao(): CollectionDao
    abstract fun personCreditsDao(): PersonCreditsDao
}

/**
 * Version 7 -> 8 (Watch later tools): a nullable `runtimeMinutes` column on the cache and on both tracked tables.
 * Existing rows keep all their data and start without a runtime (it is filled later).
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("cached_titles", "taste_titles", "watch_later")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `runtimeMinutes` INTEGER")
        }
    }
}

/** Version 6 -> 7 (Cast page): one new table, `person_credits`. Nothing existing is touched. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `person_credits` (`key` TEXT NOT NULL, `tvFound` INTEGER NOT NULL, " +
                "`tvJson` TEXT NOT NULL, `moviesJson` TEXT NOT NULL, `savedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`key`))",
        )
    }
}

/**
 * Version 5 -> 6 (Collections): two new tables, `collections` and `collection_titles` (one copy of a title per
 * collection). Only new tables are created, so every existing row is untouched.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `collections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `collection_titles` (`collectionId` INTEGER NOT NULL, `id` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, `name` TEXT NOT NULL, `service` TEXT, `genres` TEXT NOT NULL, `imageUrl` TEXT, " +
                "`year` INTEGER, `rating` REAL, `popularity` INTEGER, `premiered` TEXT, " +
                "`isEnded` INTEGER NOT NULL DEFAULT 0, `addedAtMillis` INTEGER NOT NULL, " +
                "PRIMARY KEY(`collectionId`, `id`), " +
                "FOREIGN KEY(`collectionId`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_titles_collectionId` ON `collection_titles` (`collectionId`)")
    }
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
