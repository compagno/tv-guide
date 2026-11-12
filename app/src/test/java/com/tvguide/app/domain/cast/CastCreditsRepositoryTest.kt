package com.tvguide.app.domain.cast

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakePersonCreditsSource
import com.tvguide.app.testutil.InMemoryCreditsStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.movieCredit
import com.tvguide.app.testutil.tvCredit
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Saved first, then refreshed; Wi-Fi only; one-time mobile data; English only; failures keep the saved copy. */
class CastCreditsRepositoryTest {
    private val now = Instant.parse("2026-11-12T10:00:00Z")
    private val savedAt = Instant.parse("2026-11-01T10:00:00Z")
    private val person = PersonRef("Ann Actor", tvMazeId = 5L)
    private val origin = TitleRef("tt1", TitleKind.TV)

    private val oldCredits = PersonCredits(listOf(tvCredit("tt-old")), emptyList())
    private val freshCredits = PersonCredits(listOf(tvCredit("tt-new")), listOf(movieCredit("tt-film")))

    private val source = FakePersonCreditsSource(answer = freshCredits)
    private val store = InMemoryCreditsStore()
    private val network = FakeNetwork(onWifi = true)
    private val repository = CastCreditsRepository(source, store, network, MutableClock(now))

    private fun saveOldCopy() = store.saved.put(person.key, SavedCredits(oldCredits, savedAt))

    private suspend fun states(allowMobileData: Boolean = false, who: PersonRef = person) =
        repository.load(who, origin, allowMobileData).toList()

    @Test
    fun `on Wi-Fi with a saved copy it shows the copy first then the fresh credits`() = runTest {
        saveOldCopy()
        assertEquals(
            listOf(CreditsState.Loading(SavedCredits(oldCredits, savedAt)), CreditsState.Loaded(freshCredits)),
            states(),
        )
    }

    @Test
    fun `on Wi-Fi without a saved copy loading starts empty`() = runTest {
        assertEquals(listOf(CreditsState.Loading(null), CreditsState.Loaded(freshCredits)), states())
    }

    @Test
    fun `fresh credits are saved under the person key with the current time`() = runTest {
        states()
        assertEquals(SavedCredits(freshCredits, now), store.saved[person.key])
    }

    @Test
    fun `the source is asked about this person and this origin title`() = runTest {
        states()
        assertEquals(listOf(person to origin), source.asked)
    }

    @Test
    fun `off Wi-Fi with a saved copy shows only the copy with its date and makes no call`() = runTest {
        saveOldCopy()
        network.onWifi = false
        assertEquals(listOf(CreditsState.Loaded(oldCredits, offlineSavedAt = savedAt)), states())
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `off Wi-Fi without a saved copy asks for mobile data and makes no call`() = runTest {
        network.onWifi = false
        assertEquals(listOf(CreditsState.NeedsMobileData), states())
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `with mobile data allowed it loads off Wi-Fi`() = runTest {
        network.onWifi = false
        assertEquals(listOf(CreditsState.Loading(null), CreditsState.Loaded(freshCredits)), states(allowMobileData = true))
    }

    @Test
    fun `mobile data permission is not remembered for the next load`() = runTest {
        network.onWifi = false
        source.answer = PersonCredits(emptyList(), emptyList()) // nothing to save, so nothing is on the device afterwards
        states(allowMobileData = true)
        source.asked.clear()
        assertEquals(listOf(CreditsState.NeedsMobileData), states())
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `a failed refresh keeps the saved copy and does not overwrite it`() = runTest {
        saveOldCopy()
        source.failWith = IOException("down")
        val saved = SavedCredits(oldCredits, savedAt)
        assertEquals(listOf(CreditsState.Loading(saved), CreditsState.Failed(saved)), states())
        assertEquals(saved, store.saved[person.key])
    }

    @Test
    fun `a failed load without a saved copy is Failed with nothing`() = runTest {
        source.failWith = IOException("down")
        assertEquals(listOf(CreditsState.Loading(null), CreditsState.Failed(null)), states())
    }

    @Test
    fun `credits with both lists empty are not saved, even when TVmaze found the person`() = runTest {
        source.answer = PersonCredits(emptyList(), emptyList(), tvFound = true)
        states()
        assertNull(store.saved[person.key])
    }

    @Test
    fun `movies only credits of a name only person are saved and shown on a later off Wi-Fi load`() = runTest {
        val nameOnly = PersonRef("Ann Actor")
        val moviesOnly = PersonCredits(emptyList(), listOf(movieCredit("tt-film")), tvFound = false)
        source.answer = moviesOnly
        states(who = nameOnly)
        network.onWifi = false
        val later = states(who = nameOnly).single() as CreditsState.Loaded
        assertEquals(moviesOnly, later.credits)
        assertEquals(now, later.offlineSavedAt)
    }

    @Test
    fun `cancellation is passed on, not turned into Failed, and nothing is saved`() = runTest {
        source.failWith = kotlinx.coroutines.CancellationException("cancelled")
        val result = runCatching { states() }
        assertTrue(result.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `mobile data allowed with a saved copy shows the copy then the fresh credits`() = runTest {
        saveOldCopy()
        network.onWifi = false
        assertEquals(
            listOf(CreditsState.Loading(SavedCredits(oldCredits, savedAt)), CreditsState.Loaded(freshCredits)),
            states(allowMobileData = true),
        )
    }

    @Test
    fun `a failed mobile data attempt is Failed and keeps the saved copy`() = runTest {
        saveOldCopy()
        network.onWifi = false
        source.failWith = IOException("down")
        val saved = SavedCredits(oldCredits, savedAt)
        assertEquals(listOf(CreditsState.Loading(saved), CreditsState.Failed(saved)), states(allowMobileData = true))
    }

    @Test
    fun `a person without a TVmaze id is saved under the name key`() = runTest {
        val nameOnly = PersonRef("Ann Actor")
        states(who = nameOnly)
        assertEquals(setOf("name:ann actor"), store.saved.keys)
    }

    // ---- English-only rule ----

    @Test
    fun `English-language shows are kept and other languages are dropped`() = runTest {
        source.answer = PersonCredits(listOf(tvCredit("a", language = "English"), tvCredit("b", language = "Korean")), emptyList())
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(listOf("a"), loaded.credits.tv.map { it.title.id })
    }

    @Test
    fun `a show with no language is judged by its country`() = runTest {
        source.answer = PersonCredits(
            listOf(
                tvCredit("us", language = null, country = "United States"),
                tvCredit("fr", language = null, country = "France"),
                tvCredit("unknown", language = null, country = null),
            ),
            emptyList(),
        )
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(listOf("us"), loaded.credits.tv.map { it.title.id })
    }

    @Test
    fun `movies are kept when English is among the original languages`() = runTest {
        source.answer = PersonCredits(
            emptyList(),
            listOf(
                movieCredit("en", languages = setOf("English")),
                movieCredit("both", languages = setOf("French", "English")),
                movieCredit("fr", languages = setOf("French")),
            ),
        )
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(listOf("en", "both"), loaded.credits.movies.map { it.title.id })
    }

    @Test
    fun `a movie without language information is judged by its country`() = runTest {
        source.answer = PersonCredits(
            emptyList(),
            listOf(
                movieCredit("uk", languages = emptySet(), country = "France, United Kingdom"),
                movieCredit("fr", languages = emptySet(), country = "France"),
                movieCredit("nothing", languages = emptySet(), country = null),
            ),
        )
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(listOf("uk"), loaded.credits.movies.map { it.title.id })
    }

    @Test
    fun `a show without a language from Canada, Australia or Ireland is kept like the app English rule says`() = runTest {
        source.answer = PersonCredits(
            listOf(
                tvCredit("ca", language = null, country = "Canada"),
                tvCredit("au", language = null, country = "Australia"),
                tvCredit("ie", language = null, country = "Ireland"),
                tvCredit("de", language = null, country = "Germany"),
            ),
            emptyList(),
        )
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(listOf("ca", "au", "ie"), loaded.credits.tv.map { it.title.id })
    }

    @Test
    fun `the saved copy holds only English titles`() = runTest {
        source.answer = PersonCredits(listOf(tvCredit("a"), tvCredit("b", language = "Korean")), emptyList())
        states()
        assertEquals(listOf("a"), store.saved.getValue(person.key).credits.tv.map { it.title.id })
    }

    @Test
    fun `the tvFound flag survives filtering`() = runTest {
        source.answer = PersonCredits(emptyList(), listOf(movieCredit("m")), tvFound = false)
        val loaded = states().last() as CreditsState.Loaded
        assertEquals(false, loaded.credits.tvFound)
    }
}
