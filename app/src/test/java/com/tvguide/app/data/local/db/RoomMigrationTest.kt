package com.tvguide.app.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Upgrading the database must keep the user's favourites (the cache can be rebuilt, favourites cannot).
 * Uses the schema JSON files exported to app/schemas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun `migrating from version 1 keeps favourites and empties the cache and scan log`() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, addedAtMillis) " +
                    "VALUES ('tv1', 'TV', 'Silo', 'APPLE_TV_PLUS', 'Drama', 'https://x/y.jpg', 2023, 8.0, 1234)",
            )
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating) " +
                    "VALUES ('tv2', 'TV', 0, 'Old', NULL, '', NULL, NULL, NULL)",
            )
            execSQL("INSERT INTO scan_log (kind, requestKey, scannedAtMillis) VALUES ('TV', 'tv:NETFLIX', 1234)")
            close()
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2)

        migrated.query("SELECT name, service, addedAtMillis, popularity, premiered, isEnded FROM favourites").use { c ->
            assertEquals(true, c.moveToFirst())
            assertEquals("Silo", c.getString(0))
            assertEquals("APPLE_TV_PLUS", c.getString(1))
            assertEquals(1234L, c.getLong(2))
            assertEquals(true, c.isNull(3)) // popularity unknown for old rows
            assertEquals(true, c.isNull(4))
            assertEquals(0, c.getInt(5)) // not ended
            assertFalse(c.moveToNext())
        }
        // The cache and the scan log are emptied: old rows have no premiere date and would hide every
        // TV show for 24h. The next scan simply fills them again.
        migrated.query("SELECT COUNT(*) FROM cached_titles").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM scan_log").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }
}
