package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The "For you" row: suggestions based on ALL liked titles together (a genre scores once for every liked title that
 * has it). Needs [ForYou.MIN_LIKES] likes. Same filter and dislike rules as the Because rows. Never contains liked,
 * disliked, Watch later titles or titles already in a Because row.
 */
class ForYouTest {
    private fun show(id: String, vararg genres: String, rating: Double? = null, name: String = id) =
        title(id, name, genres = genres.toList(), rating = rating)

    private val likeA = show("l1", "Drama", "Crime", name = "Like A")
    private val likeB = show("l2", "Drama", "Sci-Fi", name = "Like B")
    private val likes = listOf(likeA, likeB)

    private fun forYou(
        catalog: List<Title>,
        liked: List<Title> = likes,
        filters: Filters = Filters.NONE,
        disliked: List<Title> = emptyList(),
        watchLaterIds: Set<String> = emptySet(),
        becauseRows: List<BecauseRow> = emptyList(),
    ) = ForYou.titles(catalog, liked, filters, disliked, watchLaterIds, becauseRows).map { it.id }

    @Test
    fun `needs at least 2 likes`() {
        val catalog = listOf(show("c1", "Drama"))
        assertTrue(forYou(catalog, liked = emptyList()).isEmpty())
        assertTrue(forYou(catalog, liked = listOf(likeA)).isEmpty())
        assertEquals(listOf("c1"), forYou(catalog, liked = likes))
    }

    @Test
    fun `an empty catalog gives nothing`() {
        assertTrue(forYou(emptyList()).isEmpty())
    }

    @Test
    fun `genres liked more often score higher`() {
        // Drama is in both likes (score 2); Crime and Sci-Fi are in one like each (score 1).
        val catalog = listOf(show("onlyScifi", "Sci-Fi"), show("onlyDrama", "Drama"), show("crimeDrama", "Drama", "Crime"))
        assertEquals(listOf("crimeDrama", "onlyDrama", "onlyScifi"), forYou(catalog))
    }

    @Test
    fun `titles sharing no genre with any like are left out`() {
        assertEquals(listOf("c1"), forYou(listOf(show("c1", "Drama"), show("c2", "Comedy"), show("c3"))))
    }

    @Test
    fun `equal scores go by higher rating, then by name, unrated last`() {
        val catalog = listOf(
            show("c1", "Drama", rating = 7.0, name = "B"),
            show("c2", "Drama", rating = 9.0, name = "Z"),
            show("c3", "Drama", rating = 7.0, name = "A"),
            show("c4", "Drama", rating = null, name = "A0"),
        )
        assertEquals(listOf("c2", "c3", "c1", "c4"), forYou(catalog))
    }

    @Test
    fun `liked titles are never suggested`() {
        assertEquals(listOf("c1"), forYou(listOf(likeA, likeB, show("c1", "Drama"))))
    }

    @Test
    fun `a title listed twice appears once`() {
        assertEquals(listOf("c1"), forYou(listOf(show("c1", "Drama"), show("c1", "Drama"))))
    }

    @Test
    fun `Watch later titles are left out`() {
        val catalog = listOf(show("c1", "Drama"), show("c2", "Drama"))
        assertEquals(listOf("c2"), forYou(catalog, watchLaterIds = setOf("c1")))
    }

    @Test
    fun `titles already in a Because row are left out`() {
        val row = BecauseRow(likeA, listOf(show("c1", "Drama")))
        val catalog = listOf(show("c1", "Drama"), show("c2", "Drama"))
        assertEquals(listOf("c2"), forYou(catalog, becauseRows = listOf(row)))
    }

    @Test
    fun `the service filter is respected`() {
        val netflix = Service.NETFLIX
        val onNetflix = title("c1", genres = listOf("Drama"), service = netflix)
        val elsewhere = show("c2", "Drama")
        assertEquals(listOf("c1"), forYou(listOf(onNetflix, elsewhere), filters = Filters(services = setOf(netflix))))
    }

    @Test
    fun `the genre filter is respected`() {
        val catalog = listOf(show("c1", "Drama", "Crime"), show("c2", "Drama"))
        assertEquals(listOf("c1"), forYou(catalog, filters = Filters(genres = setOf("Crime"))))
    }

    @Test
    fun `a disliked title is never suggested`() {
        val disliked = show("c1", "Drama")
        assertEquals(listOf("c2"), forYou(listOf(disliked, show("c2", "Drama")), disliked = listOf(disliked)))
    }

    @Test
    fun `a title sharing 3 genres with a disliked title is hidden`() {
        val disliked = show("x", "Drama", "Crime", "Thriller")
        val related = show("c1", "Drama", "Crime", "Thriller")
        val notRelated = show("c2", "Drama", "Crime")
        assertEquals(listOf("c2"), forYou(listOf(related, notRelated), disliked = listOf(disliked)))
    }

    @Test
    fun `Show disliked brings a disliked title back`() {
        val disliked = show("c1", "Drama")
        assertEquals(listOf("c1"), forYou(listOf(disliked), disliked = listOf(disliked), filters = Filters(showDisliked = true)))
    }
}
