package com.tvguide.app.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Version 5 -> 6 (Collections): two new tables, `collections` (id, name, createdAtMillis) and `collection_titles`
 * (one copy of a title per collection: collectionId + the same columns as `watch_later`). Nothing existing is touched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration5To6Test {
    private val dbName = "migration-5-6-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private val titleColumns = "id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded"

    private fun createVersion5WithData() {
        helper.createDatabase(dbName, 5).apply {
            execSQL(
                "INSERT INTO taste_titles ($titleColumns, addedAtMillis, taste) " +
                    "VALUES ('tt1', 'TV', 'Liked show', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 1111, 'LIKED')",
            )
            execSQL(
                "INSERT INTO watch_later ($titleColumns, addedAtMillis) " +
                    "VALUES ('tt2', 'MOVIE', 'Later movie', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 2222)",
            )
            close()
        }
    }

    private fun migrate() = helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6)

    private fun count(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Int =
        db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun `the new tables exist and start empty`() {
        createVersion5WithData()
        val db = migrate()
        assertEquals(0, count(db, "collections"))
        assertEquals(0, count(db, "collection_titles"))
    }

    @Test
    fun `liked titles and Watch later keep every row and every value`() {
        createVersion5WithData()
        val db = migrate()
        assertEquals(1, count(db, "taste_titles"))
        assertEquals(1, count(db, "watch_later"))
        db.query("SELECT id, kind, name, genres, isEnded, addedAtMillis, taste FROM taste_titles").use { c ->
            c.moveToFirst()
            assertEquals("tt1", c.getString(0))
            assertEquals("TV", c.getString(1))
            assertEquals("Liked show", c.getString(2))
            assertEquals("", c.getString(3))
            assertEquals(0, c.getInt(4))
            assertEquals(1111L, c.getLong(5))
            assertEquals("LIKED", c.getString(6))
        }
        db.query("SELECT id, kind, name, genres, isEnded, addedAtMillis FROM watch_later").use { c ->
            c.moveToFirst()
            assertEquals("tt2", c.getString(0))
            assertEquals("MOVIE", c.getString(1))
            assertEquals("Later movie", c.getString(2))
            assertEquals("", c.getString(3))
            assertEquals(0, c.getInt(4))
            assertEquals(2222L, c.getLong(5))
        }
    }

    @Test
    fun `a title can be stored in two collections`() {
        createVersion5WithData()
        val db = migrate()
        db.execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('A', 10)")
        db.execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('B', 20)")
        for (collectionId in 1..2) {
            db.execSQL(
                "INSERT INTO collection_titles (collectionId, $titleColumns, addedAtMillis) " +
                    "VALUES ($collectionId, 'tt1', 'TV', 'Show', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 5)",
            )
        }
        assertEquals(2, count(db, "collection_titles"))
    }

    @Test
    fun `the same title twice in one collection replaces the first copy`() {
        createVersion5WithData()
        val db = migrate()
        db.execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('A', 10)")
        for (addedAt in listOf(5, 6)) {
            db.execSQL(
                "INSERT OR REPLACE INTO collection_titles (collectionId, $titleColumns, addedAtMillis) " +
                    "VALUES (1, 'tt1', 'TV', 'Show', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, $addedAt)",
            )
        }
        assertEquals(1, count(db, "collection_titles"))
    }

    @Test
    fun `deleting a collection deletes its titles only`() {
        createVersion5WithData()
        val db = migrate()
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('A', 10)")
        db.execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('B', 20)")
        for (collectionId in 1..2) {
            db.execSQL(
                "INSERT INTO collection_titles (collectionId, $titleColumns, addedAtMillis) " +
                    "VALUES ($collectionId, 'tt1', 'TV', 'Show', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 5)",
            )
        }
        db.execSQL("DELETE FROM collections WHERE id = 1")
        assertEquals(1, count(db, "collection_titles"))
        db.query("SELECT collectionId FROM collection_titles").use {
            it.moveToFirst()
            assertEquals(2L, it.getLong(0))
        }
    }
}
