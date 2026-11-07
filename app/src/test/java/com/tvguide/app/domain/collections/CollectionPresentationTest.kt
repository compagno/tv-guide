package com.tvguide.app.domain.collections

import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** What the Collections page shows for each collection (sorting, counts text, genre chips, poster mosaic) and the detail button label. */
class CollectionPresentationTest {
    private val t0 = Instant.parse("2026-11-01T10:00:00Z")

    private fun tv(id: String, vararg genres: String) = title("tv$id", "Show $id", genres = genres.toList())
    private fun movie(id: String, vararg genres: String) = title("mv$id", "Movie $id", kind = TitleKind.MOVIE, genres = genres.toList())

    private fun collection(id: Long, name: String, createdDay: Long, vararg titles: Title) = TitleCollection(
        id, name, t0.plusSeconds(createdDay * 86_400),
        titles.mapIndexed { index, title -> CollectionEntry(title, t0.plusSeconds(index.toLong())) },
    )

    // --- sorting ---

    private val sunday = collection(1, "Sunday night", 5, tv("1"), tv("2"), movie("1"))
    private val sciFi = collection(2, "sci-fi picks", 4, tv("3"), tv("4"), tv("5"), tv("6"), movie("2"))
    private val family = collection(3, "Family movie night", 3, movie("3"), movie("4"), movie("5"), movie("6"), movie("7"), movie("8"))
    private val someday = collection(4, "Someday", 1)
    private val all = listOf(someday, family, sunday, sciFi)

    @Test
    fun `last added puts the newest created collection first`() {
        assertEquals(listOf("Sunday night", "sci-fi picks", "Family movie night", "Someday"), names(CollectionSort.LAST_ADDED))
    }

    @Test
    fun `last added breaks a tie with the higher id`() {
        val a = collection(7, "A", 1)
        val b = collection(8, "B", 1)
        assertEquals(listOf("B", "A"), CollectionSorter.sort(listOf(a, b), CollectionSort.LAST_ADDED).map { it.name })
    }

    @Test
    fun `name sort is A to Z and ignores letter case`() {
        assertEquals(listOf("Family movie night", "sci-fi picks", "Someday", "Sunday night"), names(CollectionSort.NAME))
    }

    @Test
    fun `most titles sort counts TV and movies together`() {
        assertEquals(listOf("Family movie night", "sci-fi picks", "Sunday night", "Someday"), names(CollectionSort.MOST_TITLES))
    }

    @Test
    fun `most titles breaks a tie with the newest created collection`() {
        val older = collection(1, "Older", 1, tv("1"))
        val newer = collection(2, "Newer", 2, tv("2"))
        assertEquals(listOf("Newer", "Older"), CollectionSorter.sort(listOf(older, newer), CollectionSort.MOST_TITLES).map { it.name })
    }

    @Test
    fun `sorting an empty list gives an empty list and never changes the input`() {
        assertTrue(CollectionSorter.sort(emptyList(), CollectionSort.NAME).isEmpty())
        val input = listOf(someday, sunday)
        CollectionSorter.sort(input, CollectionSort.NAME)
        assertEquals(listOf(someday, sunday), input)
    }

    @Test
    fun `the sort options have the labels of the design`() {
        assertEquals(
            listOf("Last added", "Name A to Z", "Most titles"),
            CollectionSort.entries.map { it.label },
        )
    }

    private fun names(sort: CollectionSort) = CollectionSorter.sort(all, sort).map { it.name }

    // --- summary: counts ---

    @Test
    fun `counts text names both sections with singular and plural`() {
        assertEquals("2 TV shows - 1 movie", CollectionSummary.of(sunday).countsText)
        assertEquals("1 TV show - 2 movies", CollectionSummary.of(collection(9, "X", 1, tv("1"), movie("1"), movie("2"))).countsText)
    }

    @Test
    fun `counts text leaves a zero part out`() {
        assertEquals("6 movies", CollectionSummary.of(family).countsText)
        assertEquals("1 TV show", CollectionSummary.of(collection(9, "X", 1, tv("1"))).countsText)
    }

    @Test
    fun `an empty collection says Empty`() {
        assertEquals("Empty", CollectionSummary.of(someday).countsText)
        assertEquals(0, CollectionSummary.of(someday).tvCount + CollectionSummary.of(someday).movieCount)
    }

    // --- summary: genre chips ---

    @Test
    fun `genre chips show at most 3 genres, most common first, and the number of the rest`() {
        val c = collection(
            1, "X", 1,
            tv("1", "Drama"), tv("2", "Drama"), tv("3", "Drama"),
            movie("1", "Sci-Fi"), movie("2", "Sci-Fi"),
            movie("3", "Crime"), movie("4", "Comedy"), movie("5", "Horror"),
        )
        val summary = CollectionSummary.of(c)
        assertEquals(listOf("Drama", "Sci-Fi", "Crime"), summary.genreChips)
        assertEquals(2, summary.moreGenres)
    }

    @Test
    fun `equally common genres keep the order in which they were found`() {
        val c = collection(1, "X", 1, tv("1", "Thriller", "Drama"), tv("2", "Comedy"))
        assertEquals(listOf("Thriller", "Drama", "Comedy"), CollectionSummary.of(c).genreChips)
    }

    @Test
    fun `three or fewer genres have no more-chip`() {
        val summary = CollectionSummary.of(collection(1, "X", 1, tv("1", "Drama", "Crime", "Comedy")))
        assertEquals(3, summary.genreChips.size)
        assertEquals(0, summary.moreGenres)
    }

    @Test
    fun `titles without genres give no chips`() {
        val summary = CollectionSummary.of(collection(1, "X", 1, tv("1")))
        assertTrue(summary.genreChips.isEmpty())
        assertEquals(0, summary.moreGenres)
    }

    @Test
    fun `a genre shared by a show and a movie counts both`() {
        val c = collection(1, "X", 1, tv("1", "Drama", "Crime"), movie("1", "Crime"))
        assertEquals(listOf("Crime", "Drama"), CollectionSummary.of(c).genreChips)
    }

    // --- summary: mosaic ---

    @Test
    fun `the mosaic uses at most 4 titles`() {
        assertEquals(4, CollectionSummary.of(family).mosaicTitles.size)
        assertEquals(3, CollectionSummary.of(sunday).mosaicTitles.size)
        assertTrue(CollectionSummary.of(someday).mosaicTitles.isEmpty())
    }

    @Test
    fun `the mosaic shows TV shows before movies, newest first inside each section`() {
        val c = TitleCollection(
            1, "X", t0,
            listOf(
                CollectionEntry(movie("1"), t0.plusSeconds(1)),
                CollectionEntry(tv("1"), t0.plusSeconds(2)),
                CollectionEntry(movie("2"), t0.plusSeconds(3)),
                CollectionEntry(tv("2"), t0.plusSeconds(4)),
            ),
        )
        assertEquals(listOf("tv2", "tv1", "mv2", "mv1"), CollectionSummary.of(c).mosaicTitles.map { it.id })
    }

    // --- Add to collection button label ---

    private fun inside(vararg names: String) = names.mapIndexed { index, name -> collection(index + 1L, name, 1) }

    @Test
    fun `a title in no collection says Add to collection`() {
        assertEquals("Add to collection", AddToCollectionLabel.of(emptyList()))
    }

    @Test
    fun `a title in one collection names it`() {
        assertEquals("In Sunday night", AddToCollectionLabel.of(inside("Sunday night")))
    }

    @Test
    fun `a title in several collections says how many`() {
        assertEquals("In 2 collections", AddToCollectionLabel.of(inside("A", "B")))
        assertEquals("In 3 collections", AddToCollectionLabel.of(inside("A", "B", "C")))
    }
}
