package com.tvguide.app.domain.hero

import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The new hero: up to 6 relevant slides, never padded. Order: new favourites, new Watch later titles, then top
 * titles the owner would want (what SuggestionEngine suggests from the favourites). With no favourites at all, up
 * to 3 top titles follow the new Watch later slides (6 in total at most). "Today" is 2026-11-05.
 */
class HeroSelectorSlidesTest {
    private val today = LocalDate.of(2026, 11, 5)
    private val newEp = EpisodeRef(3, 4)

    private fun show(n: Int, service: Service? = null, genres: List<String> = listOf("Drama")) =
        title("s$n", "Show $n", service = service, genres = genres)

    /** Top titles of a genre; higher number = lower rating, so SuggestionEngine order is 1, 2, 3, ... */
    private fun top(count: Int, genre: String = "Drama") =
        (1..count).map { title("t$it", "Top $it", genres = listOf(genre), rating = 9.0 - it * 0.1) }

    private val defaultAiredOn = LocalDate.of(2026, 11, 3)

    private fun newFor(vararg titles: Title, airedOn: LocalDate = defaultAiredOn) =
        titles.associate { it.id to NewEpisode(newEp, airedOn) }

    private fun select(
        top: List<Title> = emptyList(),
        favourites: List<Title> = emptyList(),
        watchLater: List<Title> = emptyList(),
        newEpisodes: Map<String, NewEpisode> = emptyMap(),
        filters: Filters = Filters.NONE,
    ) = HeroSelector.selectSlides(top, favourites, watchLater, newEpisodes, filters, today)

    private fun List<HeroItem>.names() = map { it.title.name }

    // ---- counts ----

    @Test
    fun `nothing available gives no slides`() {
        assertTrue(select().isEmpty())
    }

    @Test
    fun `one new favourite and no matching top gives one slide`() {
        val fav = show(1)
        assertEquals(listOf("Show 1"), select(top = top(3, "Comedy"), favourites = listOf(fav), newEpisodes = newFor(fav)).names())
    }

    @Test
    fun `two four and six new titles give two four and six slides`() {
        fun slides(count: Int): Int {
            val favs = (1..count).map { show(it) }
            return select(favourites = favs, newEpisodes = newFor(*favs.toTypedArray())).size
        }
        assertEquals(2, slides(2))
        assertEquals(4, slides(4))
        assertEquals(6, slides(6))
    }

    @Test
    fun `never more than six slides and the first six win`() {
        val favs = (1..4).map { show(it) }
        val later = (5..9).map { show(it) }
        val hero = select(
            favourites = favs, watchLater = later,
            newEpisodes = newFor(*(favs + later).toTypedArray()),
        )
        assertEquals(listOf("Show 1", "Show 2", "Show 3", "Show 4", "Show 5", "Show 6"), hero.names())
    }

    // ---- order, source and what makes a slide ----

    @Test
    fun `new favourites come before new watch later titles before suggestions, each in order`() {
        val f1 = show(1)
        val f2 = show(2)
        val w1 = show(3)
        val w2 = show(4)
        val hero = select(
            top = top(2), favourites = listOf(f1, f2), watchLater = listOf(w1, w2),
            newEpisodes = newFor(w2, f2, w1, f1),
        )
        assertEquals(listOf("Show 1", "Show 2", "Show 3", "Show 4", "Top 1", "Top 2"), hero.names())
        assertEquals(
            listOf(
                HeroSource.FAVOURITE, HeroSource.FAVOURITE, HeroSource.WATCH_LATER, HeroSource.WATCH_LATER,
                HeroSource.TRENDING, HeroSource.TRENDING,
            ),
            hero.map { it.source },
        )
    }

    @Test
    fun `a new show carries its episode`() {
        val fav = show(1)
        val hero = select(favourites = listOf(fav), newEpisodes = newFor(fav))
        assertEquals(newEp, hero.first().newEpisode)
        assertFalse(hero.first().newRelease)
    }

    @Test
    fun `a watch later show with a new episode is promoted with the watch later source`() {
        val later = show(1)
        val hero = select(watchLater = listOf(later), newEpisodes = newFor(later))
        assertEquals(HeroSource.WATCH_LATER, hero.single().source)
        assertEquals(newEp, hero.single().newEpisode)
    }

    @Test
    fun `a show without a new episode is not promoted from either list`() {
        val fav = show(1, genres = listOf("Comedy"))
        val later = show(2, genres = listOf("Comedy"))
        assertTrue(select(top = top(3, "Drama"), favourites = listOf(fav), watchLater = listOf(later)).isEmpty())
    }

    // ---- order inside a group: newest aired first, then name ----

    @Test
    fun `the newest aired comes first whatever the list order`() {
        val older = show(1)
        val newer = show(2)
        val hero = select(
            favourites = listOf(older, newer),
            newEpisodes = newFor(older, airedOn = LocalDate.of(2026, 11, 1)) + newFor(newer, airedOn = LocalDate.of(2026, 11, 4)),
        )
        assertEquals(listOf("Show 2", "Show 1"), hero.names())
    }

    @Test
    fun `the same day is ordered by name`() {
        val zed = title("z", "Zed", genres = listOf("Drama"))
        val alpha = title("a", "Alpha", genres = listOf("Drama"))
        val hero = select(favourites = listOf(zed, alpha), newEpisodes = newFor(zed, alpha))
        assertEquals(listOf("Alpha", "Zed"), hero.names())
    }

    @Test
    fun `watch later slides are ordered the same way`() {
        val older = show(1)
        val newer = show(2)
        val hero = select(
            watchLater = listOf(older, newer),
            newEpisodes = newFor(older, airedOn = LocalDate.of(2026, 11, 1)) + newFor(newer, airedOn = LocalDate.of(2026, 11, 4)),
        )
        assertEquals(listOf("Show 2", "Show 1"), hero.names())
    }

    @Test
    fun `a new release date counts like an air date`() {
        val show = show(1)
        val fresher = movie("m1", "2026-11-04")
        val olderMovie = movie("m2", "2026-10-20")
        val hero = select(
            favourites = listOf(olderMovie, show, fresher),
            newEpisodes = newFor(show, airedOn = LocalDate.of(2026, 11, 2)),
        )
        assertEquals(listOf("Movie m1", "Show 1", "Movie m2"), hero.names())
    }

    @Test
    fun `groups stay in order even when a watch later title is newer`() {
        val fav = show(1)
        val later = show(2)
        val hero = select(
            favourites = listOf(fav), watchLater = listOf(later),
            newEpisodes = newFor(fav, airedOn = LocalDate.of(2026, 10, 30)) + newFor(later, airedOn = LocalDate.of(2026, 11, 4)),
        )
        assertEquals(listOf("Show 1", "Show 2"), hero.names())
    }

    // ---- suggestions from the top list ----

    @Test
    fun `top titles sharing a genre with a favourite are included in suggestion order`() {
        val fav = show(1) // likes Drama
        val dramaLow = title("t1", "Low", genres = listOf("Drama"), rating = 6.0)
        val dramaHigh = title("t2", "High", genres = listOf("Drama"), rating = 9.0)
        val hero = select(top = listOf(dramaLow, dramaHigh), favourites = listOf(fav))
        assertEquals(listOf("High", "Low"), hero.names())
        assertTrue(hero.all { it.source == HeroSource.TRENDING })
    }

    @Test
    fun `top titles without a shared genre are left out and the hero is never padded`() {
        val fav = show(1)
        val hero = select(top = top(5, "Comedy"), favourites = listOf(fav))
        assertTrue(hero.isEmpty())
    }

    @Test
    fun `a top title that is already a favourite is not suggested`() {
        val fav = title("t1", "Top 1", genres = listOf("Drama"))
        val other = show(2)
        val hero = select(top = listOf(fav, title("t2", "Top 2", genres = listOf("Drama"))), favourites = listOf(fav, other))
        assertEquals(listOf("Top 2"), hero.names())
    }

    @Test
    fun `a top title already shown as a new watch later slide is not repeated`() {
        val fav = show(1)
        val later = title("t1", "Top 1", genres = listOf("Drama"))
        val hero = select(top = listOf(later, title("t2", "Top 2", genres = listOf("Drama"))), favourites = listOf(fav), watchLater = listOf(later), newEpisodes = newFor(later))
        assertEquals(listOf("Top 1", "Top 2"), hero.names())
        assertEquals(HeroSource.WATCH_LATER, hero.first().source)
    }

    @Test
    fun `suggestions stop when six slides are reached`() {
        val favs = listOf(show(1), show(2))
        val hero = select(top = top(10), favourites = favs, newEpisodes = newFor(*favs.toTypedArray()))
        assertEquals(6, hero.size)
        assertEquals(listOf("Show 1", "Show 2", "Top 1", "Top 2", "Top 3", "Top 4"), hero.names())
    }

    @Test
    fun `only favourites shape taste, not watch later`() {
        val favourite = show(1, genres = listOf("Comedy")) // taste: Comedy
        val later = show(2, genres = listOf("Drama")) // new, but must not make Drama titles welcome
        val comedyTop = title("t1", "Funny", genres = listOf("Comedy"))
        val dramaTop = title("t2", "Serious", genres = listOf("Drama"))

        val hero = select(top = listOf(dramaTop, comedyTop), favourites = listOf(favourite), watchLater = listOf(later), newEpisodes = newFor(later))

        assertEquals(listOf("Show 2", "Funny"), hero.names())
    }

    // ---- no favourites at all ----

    @Test
    fun `with no favourites the first three top titles fill the hero`() {
        val hero = select(top = top(6, "Anything"))
        assertEquals(listOf("Top 1", "Top 2", "Top 3"), hero.names())
    }

    @Test
    fun `with no favourites fewer top titles give fewer slides`() {
        assertEquals(listOf("Top 1", "Top 2"), select(top = top(2)).names())
    }

    @Test
    fun `the top titles of the no favourites fallback are trending slides`() {
        val hero = select(top = top(6))
        assertEquals(3, hero.size)
        assertTrue(hero.all { it.source == HeroSource.TRENDING })
    }

    @Test
    fun `with no favourites new watch later slides come first and then three top titles`() {
        val later = (1..3).map { show(it) }
        val hero = select(top = top(5), watchLater = later, newEpisodes = newFor(*later.toTypedArray()))
        assertEquals(listOf("Show 1", "Show 2", "Show 3", "Top 1", "Top 2", "Top 3"), hero.names())
        assertEquals(List(3) { HeroSource.WATCH_LATER } + List(3) { HeroSource.TRENDING }, hero.map { it.source })
    }

    @Test
    fun `one new watch later slide plus three top titles makes four`() {
        val later = show(1)
        val hero = select(top = top(5), watchLater = listOf(later), newEpisodes = newFor(later))
        assertEquals(listOf("Show 1", "Top 1", "Top 2", "Top 3"), hero.names())
    }

    @Test
    fun `four new watch later slides leave room for only two top titles`() {
        val later = (1..4).map { show(it) }
        val hero = select(top = top(5), watchLater = later, newEpisodes = newFor(*later.toTypedArray()))
        assertEquals(listOf("Show 1", "Show 2", "Show 3", "Show 4", "Top 1", "Top 2"), hero.names())
    }

    @Test
    fun `six or more new watch later slides leave no room for top titles`() {
        val later = (1..8).map { show(it) }
        val hero = select(top = top(5), watchLater = later, newEpisodes = newFor(*later.toTypedArray()))
        assertEquals(6, hero.size)
        assertTrue(hero.all { it.source == HeroSource.WATCH_LATER })
    }

    @Test
    fun `the no favourites fallback skips titles already shown`() {
        val later = title("t1", "Top 1", genres = listOf("Drama"))
        val hero = select(top = top(5), watchLater = listOf(later), newEpisodes = newFor(later))
        assertEquals(listOf("Top 1", "Top 2", "Top 3", "Top 4"), hero.names())
        assertEquals(HeroSource.WATCH_LATER, hero.first().source)
    }

    @Test
    fun `having favourites turns the fallback off even when nothing matches`() {
        val fav = show(1, genres = listOf("Comedy"))
        assertTrue(select(top = top(5, "Drama"), favourites = listOf(fav)).isEmpty())
    }

    // ---- dedupe ----

    @Test
    fun `a title on both lists appears once as a favourite`() {
        val both = show(1)
        val hero = select(favourites = listOf(both), watchLater = listOf(both), newEpisodes = newFor(both))
        assertEquals(1, hero.size)
        assertEquals(HeroSource.FAVOURITE, hero.single().source)
    }

    // ---- filters ----

    @Test
    fun `filters drop new favourites, new watch later titles and suggestions that do not match`() {
        val netflixFav = show(1, Service.NETFLIX)
        val huluFav = show(2, Service.HULU)
        val huluLater = show(3, Service.HULU)
        val netflixLater = show(4, Service.NETFLIX)
        val netflixTop = title("t1", "Netflix top", service = Service.NETFLIX, genres = listOf("Drama"))
        val huluTop = title("t2", "Hulu top", service = Service.HULU, genres = listOf("Drama"))

        val hero = select(
            top = listOf(huluTop, netflixTop),
            favourites = listOf(huluFav, netflixFav),
            watchLater = listOf(huluLater, netflixLater),
            newEpisodes = newFor(netflixFav, huluFav, huluLater, netflixLater),
            filters = Filters(services = setOf(Service.NETFLIX)),
        )

        assertEquals(listOf("Show 1", "Show 4", "Netflix top"), hero.names())
    }

    @Test
    fun `the no favourites fallback also obeys filters`() {
        val netflix = title("t1", "Netflix top", service = Service.NETFLIX)
        val hulu = title("t2", "Hulu top", service = Service.HULU)
        val hero = select(top = listOf(hulu, netflix), filters = Filters(services = setOf(Service.NETFLIX)))
        assertEquals(listOf("Netflix top"), hero.names())
    }

    @Test
    fun `a filter that matches nothing gives an empty hero`() {
        val fav = show(1, Service.HULU)
        val hero = select(
            top = top(3), favourites = listOf(fav), newEpisodes = newFor(fav),
            filters = Filters(genres = setOf("Horror")),
        )
        assertTrue(hero.isEmpty())
    }

    // ---- movies ----

    private fun movie(id: String, premiered: String?, year: Int? = null) =
        title(id, "Movie $id", kind = TitleKind.MOVIE, premiered = premiered, year = year)

    @Test
    fun `a favourite movie released in the last 30 days is a new release slide`() {
        val hero = select(favourites = listOf(movie("m1", "2026-10-25")))
        assertEquals(1, hero.size)
        assertTrue(hero.single().newRelease)
        assertNull(hero.single().newEpisode)
        assertEquals(HeroSource.FAVOURITE, hero.single().source)
    }

    @Test
    fun `thirty days counts and thirty-one does not`() {
        val onTheEdge = movie("m1", "2026-10-06")
        val tooOld = movie("m2", "2026-10-05")
        val hero = select(watchLater = listOf(tooOld, onTheEdge))
        assertEquals(listOf("Movie m1"), hero.names())
        assertEquals(HeroSource.WATCH_LATER, hero.single().source)
    }

    @Test
    fun `an older movie or a future release is not promoted`() {
        val old = movie("m1", "2020-05-01")
        val future = movie("m2", "2026-12-24")
        assertTrue(select(favourites = listOf(old, future)).isEmpty())
    }

    @Test
    fun `a year alone is never new, even this year`() {
        val yearOnly = movie("m1", premiered = "2026", year = 2026)
        val noDate = movie("m2", premiered = null, year = 2026)
        assertTrue(select(favourites = listOf(yearOnly, noDate), watchLater = listOf(yearOnly)).isEmpty())
    }

    @Test
    fun `new movies and new shows share the slots in list order`() {
        val show = show(1)
        val fresh = movie("m1", "2026-11-01")
        // The movie came out on 1 Nov, the show aired on 30 Oct: newest first puts the movie ahead although it is listed first anyway.
        val hero = select(favourites = listOf(show, fresh), newEpisodes = newFor(show, airedOn = LocalDate.of(2026, 10, 30)))
        assertEquals(listOf("Movie m1", "Show 1"), hero.names())
    }
}
