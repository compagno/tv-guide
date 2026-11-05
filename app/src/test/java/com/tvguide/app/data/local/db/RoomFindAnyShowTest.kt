package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** The saved TVmaze service lookups (Room). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomServiceCacheTest {
    private lateinit var db: AppDatabase

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() = db.close()

    @Test
    fun `saved lookups come back including the ones without a service`() = runBlocking {
        val cache = RoomServiceCache(db.serviceLookupDao())
        cache.save(mapOf("tt1" to Service.NETFLIX, "tt2" to null))
        assertEquals(mapOf<String, Service?>("tt1" to Service.NETFLIX, "tt2" to null), cache.load(listOf("tt1", "tt2")))
    }

    @Test
    fun `only the asked ids are returned and unknown ids are absent`() = runBlocking {
        val cache = RoomServiceCache(db.serviceLookupDao())
        cache.save(mapOf("tt1" to Service.HBO, "tt2" to Service.HULU))
        val loaded = cache.load(listOf("tt2", "tt404"))
        assertEquals(mapOf<String, Service?>("tt2" to Service.HULU), loaded)
        assertTrue("tt404" !in loaded.keys)
    }

    @Test
    fun `saving the same id again replaces the old answer`() = runBlocking {
        val cache = RoomServiceCache(db.serviceLookupDao())
        cache.save(mapOf("tt1" to null))
        cache.save(mapOf("tt1" to Service.DISNEY_PLUS))
        assertEquals(mapOf<String, Service?>("tt1" to Service.DISNEY_PLUS), cache.load(listOf("tt1")))
    }

    @Test
    fun `a service name this app version does not know loads as no service`() = runBlocking {
        db.serviceLookupDao().upsertAll(listOf(ServiceLookupEntity("tt1", "SOME_FUTURE_SERVICE")))
        assertEquals(mapOf<String, Service?>("tt1" to null), RoomServiceCache(db.serviceLookupDao()).load(listOf("tt1")))
    }

    @Test
    fun `loading nothing and loading thousands of ids both work`() = runBlocking {
        val cache = RoomServiceCache(db.serviceLookupDao())
        assertEquals(emptyMap<String, Service?>(), cache.load(emptyList()))
        val ids = (1..2_000).map { "tt$it" }
        cache.save(ids.associateWith { Service.HULU })
        assertEquals(2_000, cache.load(ids).size)
    }
}

/** Scan log keys of the new "top" requests, and old stored keys. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanRequestKeyTest {
    private lateinit var db: AppDatabase

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() = db.close()

    private val requests = listOf(
        ScanRequest.Top(TitleKind.TV, null),
        ScanRequest.Top(TitleKind.TV, ""),
        ScanRequest.Top(TitleKind.TV, "Drama"),
        ScanRequest.Top(TitleKind.MOVIE, null),
        ScanRequest.Top(TitleKind.MOVIE, "Sci-Fi"),
        ScanRequest.Top(TitleKind.MOVIE, "Odd:Genre&name"),
    )

    @Test
    fun `every top request is stored under its own key and is read back unchanged`() {
        val keys = requests.map { it.requestKey() }
        assertEquals("keys are unique", requests.size, keys.toSet().size)
        requests.forEach { assertEquals(it, requestFromKey(it.requestKey())) }
    }

    @Test
    fun `no genre and an empty genre have different keys`() {
        assertNotEquals(ScanRequest.Top(TitleKind.TV, null).requestKey(), ScanRequest.Top(TitleKind.TV, "").requestKey())
    }

    @Test
    fun `top requests survive a round trip through the scan log`() = runBlocking {
        val log = RoomScanLog(db.scanLogDao())
        val at = Instant.parse("2026-11-05T10:00:00Z")
        log.record(TitleKind.TV, setOf(ScanRequest.Top(TitleKind.TV, null), ScanRequest.Top(TitleKind.TV, "Drama")), at)
        assertEquals(
            mapOf<ScanRequest, Instant>(ScanRequest.Top(TitleKind.TV, null) to at, ScanRequest.Top(TitleKind.TV, "Drama") to at),
            log.lastScans(TitleKind.TV),
        )
    }

    @Test
    fun `keys written by older app versions are ignored without crashing`() = runBlocking {
        val at = Instant.parse("2026-11-05T10:00:00Z").toEpochMilli()
        db.scanLogDao().upsertAll(
            listOf(
                ScanLogEntity("TV", "tv:NETFLIX", at),
                ScanLogEntity("MOVIE", "movie:top", at),
                ScanLogEntity("MOVIE", "movie:genre:Horror", at),
                ScanLogEntity("TV", "something completely unknown", at),
            ),
        )
        val log = RoomScanLog(db.scanLogDao())
        assertEquals(emptyMap<ScanRequest, Instant>(), log.lastScans(TitleKind.TV))
        assertEquals(emptyMap<ScanRequest, Instant>(), log.lastScans(TitleKind.MOVIE))
        assertNull(requestFromKey("tv:NETFLIX"))
    }
}

/** Upgrading 2 -> 3 (IMDb ids for TV): favourites, cache and scan log are reset, the new table works. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration2To3Test {
    private val dbName = "migration-test-2-3"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion2WithOldRows() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tv1', 'TV', 'Silo', 'APPLE_TV_PLUS', 'Drama', NULL, 2023, 8.0, 90, '2023-05-05', 0, 1234)",
            )
            execSQL(
                "INSERT INTO favourites (id, kind, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded, addedAtMillis) " +
                    "VALUES ('tt0107120', 'MOVIE', 'Hocus Pocus', NULL, '', NULL, 1993, 6.9, NULL, NULL, 0, 1235)",
            )
            execSQL(
                "INSERT INTO cached_titles (id, kind, position, name, service, genres, imageUrl, year, rating, popularity, premiered, isEnded) " +
                    "VALUES ('tv2', 'TV', 0, 'Old', NULL, '', NULL, NULL, NULL, NULL, NULL, 0)",
            )
            execSQL("INSERT INTO scan_log (kind, requestKey, scannedAtMillis) VALUES ('TV', 'tv:NETFLIX', 1234)")
            close()
        }
    }

    @Test
    fun `old tv favourites with TVmaze ids are dropped and the app opens cleanly`() {
        // In version 2 every TV favourite has a "tv<TVmaze id>" id, so the rule is simply: kind TV is dropped.
        createVersion2WithOldRows()
        val migrated = helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3)
        migrated.query("SELECT id FROM favourites WHERE kind = 'TV'").use { assertEquals(0, it.count) }
    }

    @Test
    fun `movie favourites keep their IMDb ids`() {
        createVersion2WithOldRows()
        val migrated = helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3)
        migrated.query("SELECT id, name, addedAtMillis FROM favourites").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("tt0107120", c.getString(0))
            assertEquals("Hocus Pocus", c.getString(1))
            assertEquals(1235L, c.getLong(2))
        }
    }

    @Test
    fun `the cache and the scan log are emptied`() {
        createVersion2WithOldRows()
        val migrated = helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3)
        migrated.query("SELECT COUNT(*) FROM cached_titles").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        migrated.query("SELECT COUNT(*) FROM scan_log").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test
    fun `the new service lookup table exists and accepts rows`() {
        createVersion2WithOldRows()
        val migrated = helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3)
        migrated.execSQL("INSERT INTO service_lookup (imdbId, service) VALUES ('tt1', 'NETFLIX')")
        migrated.execSQL("INSERT INTO service_lookup (imdbId, service) VALUES ('tt2', NULL)")
        migrated.query("SELECT COUNT(*) FROM service_lookup").use { it.moveToFirst(); assertEquals(2, it.getInt(0)) }
    }
}
