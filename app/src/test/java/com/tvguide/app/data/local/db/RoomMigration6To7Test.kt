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

/** Version 6 -> 7 (Cast page): one new table, `person_credits`. Nothing existing is touched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration6To7Test {
    private val dbName = "migration-6-7-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion6WithData() {
        helper.createDatabase(dbName, 6).apply {
            execSQL("INSERT INTO collections (name, createdAtMillis) VALUES ('Weekend', 10)")
            execSQL(
                "INSERT INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
                    "VALUES ('tt1', 'TV', 'Liked show', NULL, '', NULL, NULL, NULL, NULL, NULL, 0, 1111, 'LIKED')",
            )
            close()
        }
    }

    private fun migrate() = helper.runMigrationsAndValidate(dbName, 7, true, MIGRATION_6_7)

    private fun count(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Int =
        db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun `the new table exists, starts empty and accepts a saved person`() {
        createVersion6WithData()
        val db = migrate()
        assertEquals(0, count(db, "person_credits"))
        db.execSQL("INSERT INTO person_credits (`key`, tvFound, tvJson, moviesJson, savedAtMillis) VALUES ('tvmaze:1', 1, '[]', '[]', 5)")
        assertEquals(1, count(db, "person_credits"))
    }

    @Test
    fun `existing rows are untouched`() {
        createVersion6WithData()
        val db = migrate()
        assertEquals(1, count(db, "collections"))
        assertEquals(1, count(db, "taste_titles"))
        db.query("SELECT name FROM taste_titles WHERE id = 'tt1'").use { c ->
            c.moveToFirst()
            assertEquals("Liked show", c.getString(0))
        }
    }
}
