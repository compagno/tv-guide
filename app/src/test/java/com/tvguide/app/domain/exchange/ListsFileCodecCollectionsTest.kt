package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The export file with the Disliked list and collections. The file version stays 1: the new keys (`disliked`,
 * `collections`) are additive and reading stays forgiving.
 */
class ListsFileCodecCollectionsTest {
    private val show = title("tt1", "Severance", genres = listOf("Drama"), year = 2022)
    private val movie = title("tt2", "Dune", kind = TitleKind.MOVIE, year = 2021)

    private fun file(
        lists: Map<TransferList, List<com.tvguide.app.domain.model.Title>> = emptyMap(),
        collections: List<CollectionFile> = emptyList(),
    ) = ListsFile(ListsFile.CURRENT_VERSION, lists, collections = collections)

    private fun decodeValid(text: String) = (ListsFileCodec.decode(text) as DecodeResult.Valid).file

    // --- version and shape ---

    @Test
    fun `the version is still 1`() {
        assertEquals(1, ListsFile.CURRENT_VERSION)
    }

    @Test
    fun `the Disliked list travels under the key disliked`() {
        val text = ListsFileCodec.encode(file(mapOf(TransferList.DISLIKED to listOf(show))))
        assertTrue(text.contains("\"disliked\""))
        assertEquals(listOf(show), decodeValid(text).lists.getValue(TransferList.DISLIKED))
    }

    @Test
    fun `collections travel under the key collections with their name and titles`() {
        val text = ListsFileCodec.encode(file(collections = listOf(CollectionFile("Sunday night", listOf(show, movie)))))
        assertTrue(text.contains("\"collections\""))
        assertEquals(listOf(CollectionFile("Sunday night", listOf(show, movie))), decodeValid(text).collections)
    }

    @Test
    fun `lists and collections together survive a round trip in order`() {
        val original = file(
            lists = mapOf(TransferList.LIKED to listOf(show), TransferList.WATCH_LATER to listOf(movie), TransferList.DISLIKED to listOf(movie)),
            collections = listOf(CollectionFile("B", listOf(movie)), CollectionFile("A", listOf(show))),
        )
        val decoded = decodeValid(ListsFileCodec.encode(original))
        assertEquals(original.lists, decoded.lists)
        assertEquals(listOf("B", "A"), decoded.collections.map { it.name })
    }

    @Test
    fun `an empty collection is left out of the file`() {
        val text = ListsFileCodec.encode(file(collections = listOf(CollectionFile("Empty one", emptyList()), CollectionFile("Full", listOf(show)))))
        assertEquals(listOf("Full"), decodeValid(text).collections.map { it.name })
    }

    @Test
    fun `a file without collections has none`() {
        assertTrue(decodeValid("""{"version": 1, "liked": []}""").collections.isEmpty())
    }

    @Test
    fun `a file made before collections existed is still read`() {
        val text = """{"version": 1, "exportedAt": "2026-11-06T10:00:00Z", "liked": [{"id": "tt1", "kind": "TV", "name": "A"}]}"""
        val decoded = decodeValid(text)
        assertEquals(listOf("A"), decoded.lists.getValue(TransferList.LIKED).map { it.name })
        assertTrue(decoded.collections.isEmpty())
    }

    // --- counting ---

    @Test
    fun `a file with only collection titles is not empty`() {
        val f = file(collections = listOf(CollectionFile("A", listOf(show))))
        assertFalse(f.isEmpty)
        assertEquals(1, f.titleCount)
    }

    @Test
    fun `titleCount adds list titles and collection titles`() {
        val f = file(
            lists = mapOf(TransferList.LIKED to listOf(show, movie), TransferList.DISLIKED to listOf(movie)),
            collections = listOf(CollectionFile("A", listOf(show)), CollectionFile("B", listOf(show, movie))),
        )
        assertEquals(6, f.titleCount)
    }

    @Test
    fun `a file with only empty collections is empty`() {
        assertTrue(file(collections = listOf(CollectionFile("A", emptyList()))).isEmpty)
    }

    // --- forgiving reading ---

    @Test
    fun `a collection without a name or with a blank name is skipped`() {
        val text = """{"version": 1, "collections": [
            {"titles": [{"id": "tt1", "kind": "TV", "name": "A"}]},
            {"name": "   ", "titles": [{"id": "tt1", "kind": "TV", "name": "A"}]},
            {"name": "Good", "titles": [{"id": "tt1", "kind": "TV", "name": "A"}]}]}"""
        assertEquals(listOf("Good"), decodeValid(text).collections.map { it.name })
    }

    @Test
    fun `a collection that is not an object is skipped`() {
        val text = """{"version": 1, "collections": ["text", 5, {"name": "Good", "titles": []}]}"""
        assertEquals(listOf("Good"), decodeValid(text).collections.map { it.name })
    }

    @Test
    fun `the name is trimmed`() {
        val text = """{"version": 1, "collections": [{"name": "  Road trip ", "titles": []}]}"""
        assertEquals("Road trip", decodeValid(text).collections.single().name)
    }

    @Test
    fun `a name longer than 40 characters is cut to 40 after trimming`() {
        val text = """{"version": 1, "collections": [{"name": "  """ + "x".repeat(45) + """ ", "titles": []}]}"""
        assertEquals("x".repeat(40), decodeValid(text).collections.single().name)
    }

    @Test
    fun `a name of exactly 40 characters is kept`() {
        val text = """{"version": 1, "collections": [{"name": """" + "y".repeat(40) + """", "titles": []}]}"""
        assertEquals("y".repeat(40), decodeValid(text).collections.single().name)
    }

    @Test
    fun `two long names that are the same after cutting keep the first`() {
        val long = "z".repeat(40)
        val text = """{"version": 1, "collections": [
            {"name": "${long}AAA", "titles": [{"id": "tt1", "kind": "TV", "name": "First"}]},
            {"name": "${long}BBB", "titles": [{"id": "tt2", "kind": "TV", "name": "Second"}]}]}"""
        assertEquals(listOf("First"), decodeValid(text).collections.single().titles.map { it.name })
    }

    @Test
    fun `two collections with the same name in other letter case keep the first`() {
        val text = """{"version": 1, "collections": [
            {"name": "Road trip", "titles": [{"id": "tt1", "kind": "TV", "name": "First"}]},
            {"name": "ROAD TRIP", "titles": [{"id": "tt2", "kind": "TV", "name": "Second"}]}]}"""
        val decoded = decodeValid(text)
        assertEquals(1, decoded.collections.size)
        assertEquals(listOf("First"), decoded.collections.single().titles.map { it.name })
    }

    @Test
    fun `bad and duplicate titles inside a collection are dropped like in lists`() {
        val text = """{"version": 1, "collections": [{"name": "A", "titles": [
            {"id": "tt1", "kind": "TV", "name": "One"},
            {"kind": "TV", "name": "No id"},
            {"id": "tt1", "kind": "TV", "name": "One again"},
            {"id": "tt3", "kind": "PODCAST", "name": "Bad kind"}]}]}"""
        assertEquals(listOf("One"), decodeValid(text).collections.single().titles.map { it.name })
    }

    @Test
    fun `a collection without a titles key is read with no titles`() {
        val text = """{"version": 1, "collections": [{"name": "A"}]}"""
        assertTrue(decodeValid(text).collections.single().titles.isEmpty())
    }

    @Test
    fun `collections that is not a list makes the file invalid like a broken list does`() {
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": 1, "collections": "nope"}"""))
    }

    @Test
    fun `unknown fields inside a collection are ignored`() {
        val text = """{"version": 1, "collections": [{"name": "A", "color": "red", "titles": []}]}"""
        assertEquals("A", decodeValid(text).collections.single().name)
    }

    // --- file names ---

    @Test
    fun `the main export file is called tv-guide-export with the date`() {
        assertEquals("tv-guide-export-2026-11-07.json", ExportFileName.forDate(LocalDate.of(2026, 11, 7)))
    }

    @Test
    fun `the quick share file of one collection has the lower case name and the date`() {
        assertEquals(
            "tv-guide-collection-sunday-night-2026-11-07.json",
            ExportFileName.forCollection("Sunday night", LocalDate.of(2026, 11, 7)),
        )
    }

    @Test
    fun `punctuation in a collection name becomes single dashes and none at the ends`() {
        assertEquals(
            "tv-guide-collection-sci-fi-picks-2026-11-07.json",
            ExportFileName.forCollection("  Sci-Fi & picks!! ", LocalDate.of(2026, 11, 7)),
        )
    }

    @Test
    fun `a name with no letters or digits leaves the name part out`() {
        assertEquals("tv-guide-collection-2026-11-07.json", ExportFileName.forCollection("!!!", LocalDate.of(2026, 11, 7)))
    }

    @Test
    fun `the quick share file of all collections`() {
        assertEquals("tv-guide-collections-2026-11-07.json", ExportFileName.forAllCollections(LocalDate.of(2026, 11, 7)))
    }
}
