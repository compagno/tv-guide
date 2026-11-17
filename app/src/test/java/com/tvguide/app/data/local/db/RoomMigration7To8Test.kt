package com.tvguide.app.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Version 7 -> 8 (Watch later tools): a nullable `runtimeMinutes` column on `cached_titles`, `taste_titles` and
 * `watch_later`. Existing rows keep all their data and start with no runtime.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration7To8Test {
    private val dbName = "migration-7-8-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion7WithData() {
        helper.createDatabase(dbName, 7).apply {
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded) " +
                    "VALUES ('tt1', 'TV', 0, 'Cached', NULL, 'Drama', NULL, 2020, 7.5, NULL, NULL, 0)",
            )
            execSQL(
                "INSERT INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
                    "VALUES ('tt2', 'MOVIE', 'Liked', NULL, 'Action,Crime', NULL, 1999, 8.0, NULL, NULL, 0, 1111, 'LIKED')",
            )
            execSQL(
                "INSERT INTO watch_later (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt3', 'TV', 'Later', 'NETFLIX', 'Comedy', NULL, 2022, 6.1, 40, '2022-01-01', 1, 2222)",
            )
            close()
        }
    }

    private fun migrate() = helper.runMigrationsAndValidate(dbName, 8, true, MIGRATION_7_8)

    private fun runtimeOf(db: SupportSQLiteDatabase, table: String, id: String): Pair<Boolean, Int> =
        db.query("SELECT runtimeMinutes FROM $table WHERE id = '$id'").use { c ->
            c.moveToFirst()
            c.isNull(0) to c.getInt(0)
        }

    @Test
    fun `existing rows start with no runtime in all three tables`() {
        createVersion7WithData()
        val db = migrate()
        assertTrue(runtimeOf(db, "cached_titles", "tt1").first)
        assertTrue(runtimeOf(db, "taste_titles", "tt2").first)
        assertTrue(runtimeOf(db, "watch_later", "tt3").first)
    }

    @Test
    fun `existing data is kept, including rating and genres`() {
        createVersion7WithData()
        migrate().query("SELECT name, genres, rating, year, addedAtMillis, isEnded, service FROM watch_later").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("Later", c.getString(0))
            assertEquals("Comedy", c.getString(1))
            assertEquals(6.1, c.getDouble(2), 0.0)
            assertEquals(2022, c.getInt(3))
            assertEquals(2222L, c.getLong(4))
            assertEquals(1, c.getInt(5))
            assertEquals("NETFLIX", c.getString(6))
        }
    }

    @Test
    fun `a runtime can be saved after the upgrade`() {
        createVersion7WithData()
        val db = migrate()
        db.execSQL("UPDATE taste_titles SET runtimeMinutes = 112 WHERE id = 'tt2'")
        assertEquals(false to 112, runtimeOf(db, "taste_titles", "tt2"))
    }

    @Test
    fun `empty tables upgrade cleanly`() {
        helper.createDatabase(dbName, 7).close()
        migrate().query("SELECT COUNT(*) FROM watch_later").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }
}
