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
 * Version 4 -> 5 (Liked and Disliked): every stored favourite becomes a Liked title, with all its data and its
 * position in the list. Disliked starts empty. Nothing else (Watch later, cache, scan log, details) is touched.
 * The new shared table is called `taste_titles` and has a `taste` column ('LIKED' or 'DISLIKED').
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration4To5Test {
    private val dbName = "migration-4-5-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion4WithData() {
        helper.createDatabase(dbName, 4).apply {
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0903747', 'TV', 'Breaking Bad', 'NETFLIX', 'Crime', 'https://x/bb.jpg', 2008, 9.5, 80, '2008-01-20', 1, 1111)",
            )
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0117500', 'MOVIE', 'The Rock', NULL, 'Action', NULL, 1996, 7.4, NULL, NULL, 0, 2222)",
            )
            execSQL(
                "INSERT INTO watch_later (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0903747', 'TV', 'Breaking Bad', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 4444)",
            )
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded) " +
                    "VALUES ('tt1', 'TV', 0, 'Cached', NULL, '', NULL, NULL, NULL, NULL, NULL, 0)",
            )
            execSQL("INSERT INTO scan_log (kind, requestKey, scannedAtMillis) VALUES ('TV', 'top:TV', 3333)")
            close()
        }
    }

    private fun migrate() = helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_4_5)

    @Test
    fun `every stored favourite becomes a Liked title with all its data`() {
        createVersion4WithData()

        migrate().query(
            "SELECT id, kind, name, service, rating, premiered, isEnded, addedAtMillis, taste FROM taste_titles ORDER BY addedAtMillis",
        ).use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals("tt0903747", c.getString(0))
            assertEquals("TV", c.getString(1))
            assertEquals("Breaking Bad", c.getString(2))
            assertEquals("NETFLIX", c.getString(3))
            assertEquals(9.5, c.getDouble(4), 0.0)
            assertEquals("2008-01-20", c.getString(5))
            assertEquals(1, c.getInt(6))
            assertEquals(1111L, c.getLong(7))
            assertEquals("LIKED", c.getString(8))
            c.moveToNext()
            assertEquals("The Rock", c.getString(2))
            assertEquals(2222L, c.getLong(7))
            assertEquals("LIKED", c.getString(8))
        }
    }

    @Test
    fun `nothing is disliked after the upgrade`() {
        createVersion4WithData()
        migrate().query("SELECT COUNT(*) FROM taste_titles WHERE taste = 'DISLIKED'").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun `the old favourites table is gone after the upgrade`() {
        createVersion4WithData()
        migrate().query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'favourites'").use { c ->
            assertEquals(0, c.count)
        }
    }

    @Test
    fun `an empty favourites table gives an empty taste table`() {
        helper.createDatabase(dbName, 4).close()
        migrate().query("SELECT COUNT(*) FROM taste_titles").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun `Watch later, the cache and the scan log keep every row`() {
        createVersion4WithData()
        val migrated = migrate()
        for ((table, expected) in listOf("watch_later" to 1, "cached_titles" to 1, "scan_log" to 1)) {
            migrated.query("SELECT COUNT(*) FROM $table").use { c ->
                c.moveToFirst()
                assertEquals(table, expected, c.getInt(0))
            }
        }
    }

    @Test
    fun `a title cannot be liked and disliked at once`() {
        createVersion4WithData()
        val migrated = migrate()
        // Same id again with the other taste replaces the row (primary key = id).
        migrated.execSQL(
            "INSERT OR REPLACE INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
                "VALUES ('tt0903747', 'TV', 'Breaking Bad', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 9, 'DISLIKED')",
        )
        migrated.query("SELECT taste FROM taste_titles WHERE id = 'tt0903747'").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("DISLIKED", c.getString(0))
        }
    }
}
