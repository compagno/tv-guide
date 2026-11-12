package com.tvguide.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.SavedCredits
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.movieCredit
import com.tvguide.app.testutil.title
import com.tvguide.app.testutil.tvCredit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Saved credits per person and the cast person id of saved detail copies, through a real in-memory Room database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomCreditsStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: RoomCreditsStore

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        store = RoomCreditsStore(db.personCreditsDao())
    }

    @After
    fun closeDatabase() = db.close()

    private val savedAt = Instant.parse("2026-11-12T10:00:00Z")

    // Saved credits were already filtered by the English-only rule, so language and country are not stored.
    private val credits = PersonCredits(
        tv = listOf(
            tvCredit("tt1", "Silo", year = 2023, role = "Juliette", language = null).let { it.copy(title = it.title.copy(imageUrl = "https://x/silo.jpg", isEnded = true, premiered = "2023-05-05")) },
            tvCredit("tt2", "No Year", year = null, role = null, language = null),
        ),
        movies = listOf(movieCredit("tt3", "A Film", year = 2019).copy(originalLanguages = null)),
        tvFound = true,
    )

    @Test
    fun `nothing saved gives null`() = runBlocking {
        assertNull(store.load("tvmaze:1"))
    }

    @Test
    fun `credits come back as saved with the saved time`() = runBlocking {
        store.save("tvmaze:1", SavedCredits(credits, savedAt))
        assertEquals(SavedCredits(credits, savedAt), store.load("tvmaze:1"))
    }

    @Test
    fun `sections stay in their own lists and keep their kind`() = runBlocking {
        store.save("tvmaze:1", SavedCredits(credits, savedAt))
        val loaded = store.load("tvmaze:1")!!.credits
        assertEquals(listOf(TitleKind.TV, TitleKind.TV), loaded.tv.map { it.title.kind })
        assertEquals(listOf(TitleKind.MOVIE), loaded.movies.map { it.title.kind })
    }

    @Test
    fun `the tvFound flag is kept`() = runBlocking {
        val nameOnly = PersonCredits(emptyList(), credits.movies, tvFound = false)
        store.save("name:ann", SavedCredits(nameOnly, savedAt))
        assertEquals(false, store.load("name:ann")!!.credits.tvFound)
    }

    @Test
    fun `saving again replaces the earlier copy and other people are untouched`() = runBlocking {
        store.save("tvmaze:1", SavedCredits(credits, savedAt))
        store.save("tvmaze:2", SavedCredits(PersonCredits(emptyList(), emptyList()), savedAt))
        val newer = Instant.parse("2026-11-13T10:00:00Z")
        store.save("tvmaze:1", SavedCredits(PersonCredits(listOf(tvCredit("tt9", language = null)), emptyList()), newer))

        assertEquals(listOf("tt9"), store.load("tvmaze:1")!!.credits.tv.map { it.title.id })
        assertEquals(newer, store.load("tvmaze:1")!!.savedAt)
        assertEquals(0, store.load("tvmaze:2")!!.credits.tv.size)
    }

    @Test
    fun `a damaged saved list gives empty lists instead of a crash`() = runBlocking {
        db.personCreditsDao().upsert(PersonCreditsEntity("tvmaze:3", tvFound = true, tvJson = "not json", moviesJson = "[", savedAtMillis = 1))
        val loaded = store.load("tvmaze:3")!!
        assertEquals(emptyList<Any>(), loaded.credits.tv)
        assertEquals(emptyList<Any>(), loaded.credits.movies)
    }

    // ---- cast person id in saved title details ----

    @Test
    fun `a saved detail copy keeps the TVmaze id of cast members`() = runBlocking {
        val details = TitleDetails(
            title("tt1", "Silo"), overview = "Text", runtimeMinutes = 50,
            cast = listOf(CastMember("Rebecca Ferguson", "Juliette", "https://x/p.jpg", tvMazeId = 14079L), CastMember("Name Only", null, null)),
        )
        val detailsStore = RoomTitleDetailsStore(db.titleDetailsDao())
        detailsStore.save(SavedTitleDetails(details, savedAt))
        assertEquals(details.cast, detailsStore.load("tt1")!!.details.cast)
    }

    @Test
    fun `an old saved detail copy without a TVmaze id in its cast JSON still loads with a null id`() = runBlocking {
        db.titleDetailsDao().upsert(
            TitleDetailsEntity(
                id = "tt5", kind = "TV", name = "Old", service = null, genres = "", imageUrl = null, year = null, rating = null,
                premiered = null, isEnded = false, overview = null, runtimeMinutes = null, episodesJson = "[]",
                castJson = """[{"name":"Old Actor","character":"Role","photoUrl":null}]""", trailerUrl = null, savedAtMillis = 1,
            ),
        )
        val cast = RoomTitleDetailsStore(db.titleDetailsDao()).load("tt5")!!.details.cast
        assertEquals(listOf(CastMember("Old Actor", "Role", null, tvMazeId = null)), cast)
    }
}
