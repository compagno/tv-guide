package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Because you liked <Title>" rows (approved design docs/designs/lists-and-polish, part 4): one row per liked title,
 * up to 3 most recent likes, every candidate only in its best-matching row, empty rows are not returned.
 * [BecauseYouLiked.rows] gets the liked titles NEWEST FIRST (the order the Liked list already has).
 */
class BecauseYouLikedTest {
    private fun show(id: String, vararg genres: String, rating: Double? = null, name: String = id) =
        title(id, name, genres = genres.toList(), rating = rating)

    // Three likes, newest first. They share no genres with each other, so each owns one genre family.
    private val newestLike = show("l1", "Sci-Fi", "Mystery", name = "Newest like")
    private val middleLike = show("l2", "Comedy", name = "Middle like")
    private val oldestLike = show("l3", "Western", "War", name = "Oldest like")
    private val likes = listOf(newestLike, middleLike, oldestLike)

    private fun rows(
        catalog: List<Title>,
        liked: List<Title> = likes,
        filters: Filters = Filters.NONE,
        disliked: List<Title> = emptyList(),
        watchLaterIds: Set<String> = emptySet(),
    ) = BecauseYouLiked.rows(catalog, liked, filters, disliked, watchLaterIds)

    private fun BecauseRow.ids() = titles.map { it.id }

    @Test
    fun `no likes means no rows`() {
        assertTrue(rows(listOf(show("c1", "Sci-Fi")), liked = emptyList()).isEmpty())
    }

    @Test
    fun `an empty catalog means no rows`() {
        assertTrue(rows(emptyList()).isEmpty())
    }

    @Test
    fun `each liked title gets its own row holding the titles that match it`() {
        val result = rows(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"), show("c3", "War")))

        assertEquals(listOf("l1", "l2", "l3"), result.map { it.becauseOf.id })
        assertEquals(listOf("c1"), result[0].ids())
        assertEquals(listOf("c2"), result[1].ids())
        assertEquals(listOf("c3"), result[2].ids())
    }

    @Test
    fun `rows follow the order of the likes, newest first`() {
        val result = rows(listOf(show("c3", "War"), show("c1", "Sci-Fi")))
        assertEquals(listOf("l1", "l3"), result.map { it.becauseOf.id })
    }

    @Test
    fun `only the 3 most recent likes make rows`() {
        val fourthLike = show("l4", "Horror", name = "Fourth like")
        val result = rows(listOf(show("c1", "Sci-Fi"), show("c4", "Horror")), liked = likes + fourthLike)

        assertEquals(listOf("l1"), result.map { it.becauseOf.id })
    }

    @Test
    fun `a title related to several likes appears only in the row it shares most genres with`() {
        val bothButMoreMystery = show("c1", "Sci-Fi", "Mystery", "Comedy") // 2 shared with newest, 1 with middle
        val result = rows(listOf(bothButMoreMystery))

        assertEquals(listOf("l1"), result.map { it.becauseOf.id })
        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `a tie between two likes goes to the more recent like`() {
        val tie = show("c1", "Sci-Fi", "Comedy") // 1 shared with each
        val result = rows(listOf(tie))

        assertEquals("l1", result.single().becauseOf.id)
    }

    @Test
    fun `a tie does not leave a copy in the older row`() {
        val tie = show("c1", "Sci-Fi", "Comedy")
        val other = show("c2", "Comedy")
        val result = rows(listOf(tie, other))

        assertEquals(listOf("c1"), result.first { it.becauseOf.id == "l1" }.ids())
        assertEquals(listOf("c2"), result.first { it.becauseOf.id == "l2" }.ids())
    }

    @Test
    fun `a row left empty by the sharing rule is not returned`() {
        // c1 shares Comedy with the middle like but Sci-Fi + Mystery with the newest: the middle row ends up empty.
        val result = rows(listOf(show("c1", "Sci-Fi", "Mystery", "Comedy")))
        assertEquals(listOf("l1"), result.map { it.becauseOf.id })
    }

    @Test
    fun `a row with no matching titles is hidden and an older like does not take its place`() {
        val fourthLike = show("l4", "Horror", name = "Fourth like")
        // Nothing matches the newest like, so there is no row for it; the fourth like is still not used.
        val result = rows(listOf(show("c2", "Comedy"), show("c4", "Horror")), liked = likes + fourthLike)

        assertEquals(listOf("l2"), result.map { it.becauseOf.id })
    }

    @Test
    fun `a title with no genre in common with any like is in no row`() {
        assertTrue(rows(listOf(show("c1", "Documentary"), show("c2"))).isEmpty())
    }

    @Test
    fun `genre comparison ignores case`() {
        val result = rows(listOf(show("c1", "sci-fi")))
        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `liked titles are never suggested, not even the older ones that have no row`() {
        val fourthLike = show("l4", "Sci-Fi", name = "Fourth like")
        val result = rows(listOf(newestLike, middleLike, fourthLike, show("c1", "Sci-Fi")), liked = likes + fourthLike)

        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `a liked title is excluded by id even if the catalog copy differs`() {
        val staleCopy = newestLike.copy(rating = 9.9)
        assertTrue(rows(listOf(staleCopy)).isEmpty())
    }

    @Test
    fun `inside a row more shared genres come first, then higher rating, unrated last, then name`() {
        val one = show("a", "Sci-Fi", rating = 9.5)
        val two = show("b", "Sci-Fi", "Mystery", rating = 5.0)
        val highRated = show("c", "Sci-Fi", rating = 8.0)
        val unrated = show("d", "Sci-Fi")
        val sameRatingZ = show("e", "Sci-Fi", rating = 7.0, name = "Zulu")
        val sameRatingA = show("f", "Sci-Fi", rating = 7.0, name = "Alpha")

        val result = rows(listOf(unrated, sameRatingZ, one, highRated, sameRatingA, two))

        assertEquals(listOf("b", "a", "c", "f", "e", "d"), result.single().ids())
    }

    @Test
    fun `filters limit the candidates`() {
        val netflix = title("c1", "On Netflix", service = Service.NETFLIX, genres = listOf("Sci-Fi"))
        val hbo = title("c2", "On HBO", service = Service.HBO, genres = listOf("Sci-Fi"))
        val result = rows(listOf(netflix, hbo), filters = Filters(services = setOf(Service.NETFLIX)))

        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `filters that match nothing give no rows`() {
        val result = rows(listOf(show("c1", "Sci-Fi")), filters = Filters(genres = setOf("Horror")))
        assertTrue(result.isEmpty())
    }

    // ---- dislike rules (existing DislikeRules, lifted by Show disliked) ----

    @Test
    fun `a disliked title is never in a row`() {
        val disliked = show("c1", "Sci-Fi", name = "Disliked")
        val result = rows(listOf(disliked, show("c2", "Sci-Fi")), disliked = listOf(disliked))

        assertEquals(listOf("c2"), result.single().ids())
    }

    @Test
    fun `a title sharing 3 genres with a disliked title is hidden`() {
        val disliked = show("x", "Sci-Fi", "Drama", "Thriller", name = "Disliked")
        val related = show("c1", "Sci-Fi", "Drama", "Thriller")
        val notRelated = show("c2", "Sci-Fi", "Drama") // only 2 shared
        val result = rows(listOf(related, notRelated), disliked = listOf(disliked))

        assertEquals(listOf("c2"), result.single().ids())
    }

    @Test
    fun `a related title on Watch later may still be in a row`() {
        val disliked = show("x", "Sci-Fi", "Drama", "Thriller", name = "Disliked")
        val related = show("c1", "Sci-Fi", "Drama", "Thriller")
        val result = rows(listOf(related), disliked = listOf(disliked), watchLaterIds = setOf("c1"))

        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `Show disliked lifts the hiding rules`() {
        val disliked = show("c1", "Sci-Fi", name = "Disliked")
        val result = rows(listOf(disliked), disliked = listOf(disliked), filters = Filters(showDisliked = true))

        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `a row whose only titles are disliked is hidden`() {
        val disliked = show("c1", "Sci-Fi", name = "Disliked")
        assertTrue(rows(listOf(disliked), disliked = listOf(disliked)).isEmpty())
    }

    // ---- row subtitle ("N similar shows") ----

    @Test
    fun `the subtitle counts all titles of the row and names the section`() {
        val tvRow = BecauseRow(newestLike, List(14) { show("c$it", "Sci-Fi") })
        assertEquals("14 similar shows", tvRow.subtitle(TitleKind.TV))
        assertEquals("14 similar movies", tvRow.subtitle(TitleKind.MOVIE))
    }

    @Test
    fun `the subtitle uses the singular for one title`() {
        val row = BecauseRow(newestLike, listOf(show("c1", "Sci-Fi")))
        assertEquals("1 similar show", row.subtitle(TitleKind.TV))
        assertEquals("1 similar movie", row.subtitle(TitleKind.MOVIE))
    }

    // ---- edge cases ----

    @Test
    fun `a liked title without genres gets no row and does not crash`() {
        val noGenres = title("l9", "No genres")
        assertTrue(rows(listOf(show("c1", "Sci-Fi")), liked = listOf(noGenres)).isEmpty())
    }

    @Test
    fun `a liked title without genres does not stop the other likes from getting rows`() {
        val noGenres = title("l9", "No genres")
        val result = rows(listOf(show("c1", "Sci-Fi")), liked = listOf(noGenres, newestLike))
        assertEquals(listOf("l1"), result.map { it.becauseOf.id })
    }

    @Test
    fun `a candidate listed twice in the catalog appears once`() {
        val copy = show("c1", "Sci-Fi")
        val result = rows(listOf(copy, copy.copy(rating = 9.0)))
        assertEquals(listOf("c1"), result.single().ids())
    }

    @Test
    fun `with two likes there are at most two rows`() {
        val result = rows(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy"), show("c3", "War")), liked = listOf(newestLike, middleLike))
        assertEquals(listOf("l1", "l2"), result.map { it.becauseOf.id })
    }

    @Test
    fun `with one like there is at most one row`() {
        val result = rows(listOf(show("c1", "Sci-Fi"), show("c2", "Comedy")), liked = listOf(newestLike))
        assertEquals(listOf("l1"), result.map { it.becauseOf.id })
    }
}
