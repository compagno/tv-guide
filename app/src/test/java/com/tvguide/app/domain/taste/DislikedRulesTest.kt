package com.tvguide.app.domain.taste

import com.tvguide.app.domain.hero.HeroSelector
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.hero.NewEpisode
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.suggest.SuggestionEngine
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Owner rules for disliked titles (idea 9):
 * - a disliked title never shows in Top, Suggested or the hero;
 * - a title RELATED to a disliked one (owner: shares 3 or more genres, ignoring case) may be in Top and in the hero's
 *   top slides, but not in Suggested, unless it is on Watch later;
 * - a disliked title with fewer than 3 genres relates to nothing;
 * - the filter "Show disliked" lifts every one of these rules.
 */
class DislikedRulesTest {
    private val today = LocalDate.of(2026, 11, 5)

    /** The disliked title: exactly three genres. */
    private val dislikedHorror = title("d1", "Disliked Horror", genres = listOf("Horror", "Thriller", "Gore"), rating = 9.0)
    private val likedDrama = title("l1", "Liked Drama", genres = listOf("Drama"))

    /** Shares no genre with the disliked title. */
    private val dramaPick = title("t1", "Drama Pick", genres = listOf("Drama"), rating = 8.0)

    /** Shares 2 genres with the disliked title: NOT related. */
    private val sharesTwo = title("t2", "Shares Two", genres = listOf("Drama", "Horror", "Thriller"), rating = 7.0)

    /** Shares 3 genres with the disliked title: related. */
    private val sharesThree = title("t3", "Shares Three", genres = listOf("Drama", "Horror", "Thriller", "Gore"), rating = 6.0)

    private val showDisliked = Filters(showDisliked = true)

    // ---- Top rows ----

    @Test
    fun `a disliked title is removed from a Top row and the order of the rest is kept`() {
        val top = listOf(dramaPick, dislikedHorror, sharesTwo)
        assertEquals(listOf("t1", "t2"), DislikeRules.hideDisliked(top, setOf("d1"), Filters.NONE).map { it.id })
    }

    @Test
    fun `titles related to a disliked title stay in Top`() {
        val result = DislikeRules.hideDisliked(listOf(sharesThree, sharesTwo), setOf("d1"), Filters.NONE)
        assertEquals(listOf("t3", "t2"), result.map { it.id })
    }

    @Test
    fun `Show disliked puts disliked titles back in Top`() {
        val top = listOf(dramaPick, dislikedHorror)
        assertEquals(top, DislikeRules.hideDisliked(top, setOf("d1"), showDisliked))
    }

    @Test
    fun `with nothing disliked the Top row is unchanged`() {
        val top = listOf(dramaPick, sharesTwo)
        assertEquals(top, DislikeRules.hideDisliked(top, emptySet(), Filters.NONE))
    }

    @Test
    fun `a disliked id that is not in the Top row changes nothing and does not crash`() {
        val top = listOf(dramaPick, sharesTwo)
        assertEquals(top, DislikeRules.hideDisliked(top, setOf("not-in-the-catalog"), Filters.NONE))
        assertTrue(DislikeRules.hideDisliked(emptyList(), setOf("d1"), Filters.NONE).isEmpty())
    }

    @Test
    fun `a disliked title with no genres hides only itself`() {
        val noGenres = title("d2", "No genres")
        val top = listOf(noGenres, dramaPick, title("t9", "Also no genres"))
        assertEquals(listOf("t1", "t9"), DislikeRules.hideDisliked(top, setOf("d2"), Filters.NONE).map { it.id })
    }

    // ---- Suggested ----

    private fun suggest(
        catalog: List<Title>,
        disliked: List<Title> = listOf(dislikedHorror),
        watchLaterIds: Set<String> = emptySet(),
        filters: Filters = Filters.NONE,
    ) = SuggestionEngine.suggest(catalog, listOf(likedDrama), filters, disliked, watchLaterIds).map { it.title.id }

    @Test
    fun `a disliked title is never suggested`() {
        assertTrue(suggest(listOf(dramaPick), disliked = listOf(dramaPick)).isEmpty())
    }

    @Test
    fun `a title sharing 3 genres with a disliked title is not suggested`() {
        assertTrue(suggest(listOf(sharesThree)).isEmpty())
    }

    @Test
    fun `a title sharing only 2 genres with a disliked title is still suggested`() {
        assertEquals(listOf("t2"), suggest(listOf(sharesTwo)))
    }

    @Test
    fun `only the related title is dropped, the others stay in their normal order`() {
        assertEquals(listOf("t1", "t2"), suggest(listOf(sharesThree, sharesTwo, dramaPick)))
    }

    @Test
    fun `a disliked title with 2 genres relates to nothing`() {
        val twoGenres = title("d2", "Two genres", genres = listOf("Horror", "Thriller"))
        // Same two genres plus Drama: shares 2 of 2, which is still below 3.
        assertEquals(listOf("t2"), suggest(listOf(sharesTwo), disliked = listOf(twoGenres)))
    }

    @Test
    fun `a disliked title with no genres relates to nothing`() {
        val noGenres = title("d2", "No genres")
        assertEquals(listOf("t1", "t2", "t3"), suggest(listOf(dramaPick, sharesTwo, sharesThree), disliked = listOf(noGenres)))
    }

    @Test
    fun `genre comparison ignores case`() {
        val lowerCase = title("t4", "Lower", genres = listOf("Drama", "horror", "THRILLER", "gore"))
        assertTrue(suggest(listOf(lowerCase)).isEmpty())
    }

    @Test
    fun `a repeated genre on the candidate counts once`() {
        val repeated = title("t5", "Repeated", genres = listOf("Drama", "Horror", "horror", "Thriller"))
        assertEquals(listOf("t5"), suggest(listOf(repeated))) // only Horror and Thriller are shared
    }

    @Test
    fun `a related title on Watch later may still be suggested`() {
        assertEquals(listOf("t3"), suggest(listOf(sharesThree), watchLaterIds = setOf("t3")))
    }

    @Test
    fun `a Watch later exception does not rescue the disliked title itself`() {
        assertTrue(suggest(listOf(dramaPick), disliked = listOf(dramaPick), watchLaterIds = setOf("t1")).isEmpty())
    }

    @Test
    fun `a disliked id that is not in the catalog does not crash and changes nothing`() {
        assertEquals(listOf("t1"), suggest(listOf(dramaPick), disliked = listOf(title("gone", "Gone", genres = listOf("Drama", "Horror", "Thriller")))))
    }

    @Test
    fun `Show disliked lifts every dislike rule in Suggested`() {
        val result = suggest(listOf(sharesThree, dramaPick), disliked = listOf(dislikedHorror, dramaPick), filters = showDisliked)
        // Both are back, in the normal order (same shared genre count, higher rating first).
        assertEquals(listOf("t1", "t3"), result)
    }

    @Test
    fun `without any dislike Suggested behaves as before`() {
        assertEquals(listOf("t1", "t2", "t3"), suggest(listOf(sharesThree, sharesTwo, dramaPick), disliked = emptyList()))
    }

    // ---- hero ----

    private fun hero(
        top: List<Title>,
        liked: List<Title> = emptyList(),
        watchLater: List<Title> = emptyList(),
        newEpisodes: Map<String, NewEpisode> = emptyMap(),
        disliked: List<Title> = listOf(dislikedHorror),
        filters: Filters = Filters.NONE,
    ) = HeroSelector.selectSlides(top, liked, watchLater, newEpisodes, filters, today, disliked)

    private fun newFor(vararg titles: Title) = titles.associate { it.id to NewEpisode(EpisodeRef(1, 2), LocalDate.of(2026, 11, 3)) }

    @Test
    fun `a disliked title is not a hero slide even with a new episode on Watch later`() {
        val slides = hero(top = emptyList(), watchLater = listOf(dislikedHorror), newEpisodes = newFor(dislikedHorror))
        assertTrue(slides.isEmpty())
    }

    @Test
    fun `Show disliked lets a disliked Watch later title lead the hero`() {
        val slides = hero(top = emptyList(), watchLater = listOf(dislikedHorror), newEpisodes = newFor(dislikedHorror), filters = showDisliked)
        assertEquals(listOf("d1"), slides.map { it.title.id })
        assertEquals(HeroSource.WATCH_LATER, slides.single().source)
    }

    @Test
    fun `a disliked Top title is not a hero slide when there are no likes`() {
        val slides = hero(top = listOf(dislikedHorror, dramaPick))
        assertEquals(listOf("t1"), slides.map { it.title.id })
    }

    @Test
    fun `with no likes a title related to a disliked one may still be in the hero`() {
        val slides = hero(top = listOf(sharesThree))
        assertEquals(listOf("t3"), slides.map { it.title.id })
    }

    @Test
    fun `with likes the hero follows the Suggested rules and drops related titles`() {
        val slides = hero(top = listOf(sharesThree, dramaPick), liked = listOf(likedDrama))
        assertEquals(listOf("t1"), slides.map { it.title.id })
    }

    @Test
    fun `with likes a related Top title that is on Watch later is kept in the hero`() {
        val slides = hero(top = listOf(sharesThree, dramaPick), liked = listOf(likedDrama), watchLater = listOf(sharesThree))
        assertEquals(listOf("t1", "t3"), slides.map { it.title.id })
    }

    @Test
    fun `with likes Show disliked lifts the related exclusion in the hero`() {
        val slides = hero(top = listOf(sharesThree, dramaPick), liked = listOf(likedDrama), filters = showDisliked)
        assertEquals(listOf("t1", "t3"), slides.map { it.title.id })
    }

    @Test
    fun `new liked titles lead the hero exactly as before`() {
        val slides = hero(top = listOf(dramaPick), liked = listOf(likedDrama), newEpisodes = newFor(likedDrama))
        assertEquals(listOf("l1", "t1"), slides.map { it.title.id })
        assertEquals(HeroSource.FAVOURITE, slides.first().source)
    }
}
