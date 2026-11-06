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

/** Upgrading to the Watch later version must never lose a favourite (the first rule of migrations). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration3To4Test {
    private val dbName = "migration-3-4-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion3WithData() {
        helper.createDatabase(dbName, 3).apply {
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0903747', 'TV', 'Breaking Bad', 'NETFLIX', 'Crime', 'https://x/bb.jpg', 2008, 9.5, 80, '2008-01-20', 1, 1111)",
            )
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0117500', 'MOVIE', 'The Rock', NULL, 'Action', NULL, 1996, 7.4, NULL, NULL, 0, 2222)",
            )
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded) " +
                    "VALUES ('tt1', 'TV', 0, 'Cached', NULL, '', NULL, NULL, NULL, NULL, NULL, 0)",
            )
            execSQL("INSERT INTO scan_log (kind, requestKey, scannedAtMillis) VALUES ('TV', 'top:TV', 3333)")
            close()
        }
    }

    @Test
    fun `migrating from version 3 keeps every favourite with all its data`() {
        createVersion3WithData()

        val migrated = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        migrated.query("SELECT id, kind, name, service, rating, premiered, isEnded, addedAtMillis FROM favourites ORDER BY addedAtMillis").use { c ->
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
            c.moveToNext()
            assertEquals("The Rock", c.getString(2))
            assertEquals(2222L, c.getLong(7))
        }
    }

    @Test
    fun `the cache and the scan log are not emptied this time`() {
        createVersion3WithData()
        val migrated = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        migrated.query("SELECT COUNT(*) FROM cached_titles").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM scan_log").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun `watch later starts empty and accepts the same title as a favourite`() {
        createVersion3WithData()
        val migrated = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        migrated.query("SELECT COUNT(*) FROM watch_later").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
        migrated.execSQL(
            "INSERT INTO watch_later (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                "VALUES ('tt0903747', 'TV', 'Breaking Bad', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 5)",
        )
        migrated.query("SELECT COUNT(*) FROM favourites").use { c ->
            c.moveToFirst()
            assertEquals(2, c.getInt(0))
        }
    }

    @Test
    fun `the saved detail table exists and starts empty`() {
        createVersion3WithData()
        val migrated = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        migrated.query("SELECT COUNT(*) FROM title_details").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }
}
