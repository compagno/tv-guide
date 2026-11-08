package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The export file is JSON with a version number. These tests pin down what can be written and what can be read back. */
class ListsFileCodecTest {
    /** A title with EVERY field filled, so a field dropped by the file format fails a test (cards must render offline). */
    private val fullShow = Title(
        id = "tt0944947", kind = TitleKind.TV, name = "Game of Thrones", service = Service.HBO,
        genres = listOf("Drama", "Fantasy"), imageUrl = "https://img.example/got.jpg", year = 2011, rating = 9.2,
        popularity = 97, premiered = "2011-04-17", isEnded = true, country = "United States", language = "English",
    )
    private val movie = title("tt0114709", "Toy Story", kind = TitleKind.MOVIE, year = 1995, genres = listOf("Animation"))

    private fun file(liked: List<Title> = emptyList(), later: List<Title> = emptyList()) =
        ListsFile(ListsFile.CURRENT_VERSION, mapOf(TransferList.LIKED to liked, TransferList.WATCH_LATER to later))

    private fun decodeValid(text: String): ListsFile =
        (ListsFileCodec.decode(text) as DecodeResult.Valid).file

    @Test
    fun `a file survives a round trip with every title field`() {
        val original = file(liked = listOf(fullShow, movie), later = listOf(title("tt5", "Severance")))
        val decoded = decodeValid(ListsFileCodec.encode(original))
        assertEquals(original.lists[TransferList.LIKED], decoded.lists[TransferList.LIKED])
        assertEquals(original.lists[TransferList.WATCH_LATER], decoded.lists[TransferList.WATCH_LATER])
    }

    @Test
    fun `order of titles is kept`() {
        val titles = listOf(title("tt3", "C"), title("tt1", "A"), title("tt2", "B"))
        val decoded = decodeValid(ListsFileCodec.encode(file(liked = titles)))
        assertEquals(listOf("tt3", "tt1", "tt2"), decoded.lists.getValue(TransferList.LIKED).map { it.id })
    }

    @Test
    fun `one file holds TV shows and movies together`() {
        val decoded = decodeValid(ListsFileCodec.encode(file(liked = listOf(fullShow, movie))))
        assertEquals(listOf(TitleKind.TV, TitleKind.MOVIE), decoded.lists.getValue(TransferList.LIKED).map { it.kind })
    }

    @Test
    fun `the written text is JSON with the current version number at the top`() {
        val root = Json.parseToJsonElement(ListsFileCodec.encode(file(liked = listOf(movie)))).jsonObject
        assertEquals(ListsFile.CURRENT_VERSION, root.getValue("version").jsonPrimitive.int)
    }

    @Test
    fun `an empty list reads back as empty and the other list is intact`() {
        val decoded = decodeValid(ListsFileCodec.encode(file(liked = listOf(movie), later = emptyList())))
        assertTrue(decoded.lists[TransferList.WATCH_LATER].orEmpty().isEmpty())
        assertEquals(1, decoded.lists.getValue(TransferList.LIKED).size)
    }

    @Test
    fun `a file with no titles at all reads as empty`() {
        assertTrue(decodeValid(ListsFileCodec.encode(file())).isEmpty)
    }

    @Test
    fun `a file with titles is not empty`() {
        assertFalse(decodeValid(ListsFileCodec.encode(file(later = listOf(movie)))).isEmpty)
    }

    @Test
    fun `a newer version is reported with its number and is not read`() {
        val text = """{"version": 99, "liked": [{"id": "tt1"}], "somethingNew": {"x": 1}}"""
        assertEquals(DecodeResult.NewerVersion(99), ListsFileCodec.decode(text))
    }

    @Test
    fun `a zero or negative version is invalid`() {
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": 0, "liked": []}"""))
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": -1, "liked": []}"""))
    }

    @Test
    fun `text that is not JSON is invalid`() {
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("hello, not a file"))
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode(""))
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": 1, "liked": [""")) // cut off
    }

    @Test
    fun `JSON without a version or of the wrong shape is invalid`() {
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"liked": []}"""))
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""[1, 2, 3]"""))
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": "one"}"""))
    }

    @Test
    fun `a list that is not an array is invalid`() {
        assertEquals(DecodeResult.Invalid, ListsFileCodec.decode("""{"version": 1, "liked": "none"}"""))
    }

    @Test
    fun `unknown lists and unknown title fields from a future app are ignored`() {
        val text = """{"version": 1, "disliked": [{"id": "tt9", "name": "X", "kind": "MOVIE"}],
            "liked": [{"id": "tt1", "name": "A", "kind": "TV", "genres": [], "futureField": true}]}"""
        val decoded = decodeValid(text)
        assertEquals(listOf("tt1"), decoded.lists.getValue(TransferList.LIKED).map { it.id })
        assertTrue(decoded.lists[TransferList.WATCH_LATER].orEmpty().isEmpty())
    }

    @Test
    fun `a title that appears twice in one list is kept once, in its first position`() {
        val twice = file(liked = listOf(title("tt1", "A"), title("tt2", "B"), title("tt1", "A again")))
        val decoded = decodeValid(ListsFileCodec.encode(twice))
        assertEquals(listOf("A", "B"), decoded.lists.getValue(TransferList.LIKED).map { it.name })
    }

    @Test
    fun `a duplicate in a hand written file is kept once, in its first position`() {
        val text = """{"version": 1, "liked": [
            {"id": "tt1", "kind": "TV", "name": "First"},
            {"id": "tt2", "kind": "TV", "name": "B"},
            {"id": "tt1", "kind": "TV", "name": "Second"}]}"""
        assertEquals(listOf("First", "B"), decodeValid(text).lists.getValue(TransferList.LIKED).map { it.name })
    }

    @Test
    fun `entries without an id or a name are skipped and the rest is still read`() {
        val text = """{"version": 1, "liked": [
            {"kind": "TV", "name": "No id"},
            {"id": "tt2", "kind": "TV"},
            {"id": "tt3", "kind": "MOVIE", "name": "Good"}]}"""
        assertEquals(listOf("Good"), decodeValid(text).lists.getValue(TransferList.LIKED).map { it.name })
    }

    @Test
    fun `a title with an unknown kind is skipped`() {
        val text = """{"version": 1, "liked": [{"id": "tt1", "kind": "PODCAST", "name": "A"}]}"""
        assertTrue(decodeValid(text).isEmpty)
    }

    @Test
    fun `a service this app does not know is read as no service`() {
        val text = """{"version": 1, "liked": [{"id": "tt1", "kind": "TV", "name": "A", "service": "NEW_SERVICE"}]}"""
        assertNull(decodeValid(text).lists.getValue(TransferList.LIKED).single().service)
    }

    @Test
    fun `file name uses the export date`() {
        assertEquals("tv-guide-export-2026-11-06.json", ExportFileName.forDate(LocalDate.of(2026, 11, 6)))
        assertEquals("tv-guide-export-2026-01-09.json", ExportFileName.forDate(LocalDate.of(2026, 1, 9)))
    }
}
