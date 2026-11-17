package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The owner's phone may already be on database version 8 (a runtime column was added there and is no longer used).
 * Both a version 7 and a version 8 database must open with the current app and keep every title.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomVersion8CompatTest {
    private val dbName = "compat-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private val watchLaterRow7 =
        "INSERT INTO watch_later (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
            "VALUES ('tt1', 'TV', 'Later', 'NETFLIX', 'Drama', NULL, 2022, 6.1, 40, '2022-01-01', 0, 2222)"

    private val likedRow =
        "INSERT INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
            "VALUES ('tt3', 'TV', 'Liked one', NULL, '', NULL, 2020, 8.0, NULL, NULL, 0, 3333, 'LIKED')"
    private val dislikedRow =
        "INSERT INTO taste_titles (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis, taste) " +
            "VALUES ('tt4', 'MOVIE', 'Disliked one', NULL, '', NULL, 2001, 4.0, NULL, NULL, 0, 4444, 'DISLIKED')"

    private fun assertTastesKept(db: AppDatabase) = runBlocking {
        val rows = RoomTasteStore(db.tasteDao()).observeAll().first().associate { it.title.name to it.taste }
        assertEquals(mapOf("Liked one" to Taste.LIKED, "Disliked one" to Taste.DISLIKED), rows)
    }

    private fun openWithCurrentApp(): AppDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun `a version 8 database with saved runtimes opens and keeps its titles`() = runBlocking {
        helper.createDatabase(dbName, 8).apply {
            execSQL(
                "INSERT INTO watch_later (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, runtimeMinutes, addedAtMillis) " +
                    "VALUES ('tt1', 'TV', 'Later', 'NETFLIX', 'Drama', NULL, 2022, 6.1, 40, '2022-01-01', 0, 50, 2222)",
            )
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, runtimeMinutes) " +
                    "VALUES ('tt2', 'MOVIE', 0, 'Cached', NULL, '', NULL, 1999, 7.0, NULL, NULL, 0, 112)",
            )
            execSQL(likedRow)
            execSQL(dislikedRow)
            close()
        }
        val db = openWithCurrentApp()
        assertEquals(8, db.openHelper.readableDatabase.version)
        assertTastesKept(db)
        val later = RoomWatchLaterStore(db.watchLaterDao()).observeAll().first().single().title
        assertEquals("Later", later.name)
        assertEquals(6.1, later.rating!!, 0.0)
        assertEquals("Cached", RoomTitleCache(db.cachedTitleDao()).load(TitleKind.MOVIE).single().name)
        db.close()
    }

    @Test
    fun `a version 7 database upgrades to the current version and keeps its titles`() = runBlocking {
        helper.createDatabase(dbName, 7).apply {
            execSQL(watchLaterRow7)
            execSQL(likedRow)
            execSQL(dislikedRow)
            close()
        }
        val db = openWithCurrentApp()
        assertEquals(8, db.openHelper.readableDatabase.version)
        assertTastesKept(db)
        assertEquals("Later", RoomWatchLaterStore(db.watchLaterDao()).observeAll().first().single().title.name)
        db.close()
    }
}
