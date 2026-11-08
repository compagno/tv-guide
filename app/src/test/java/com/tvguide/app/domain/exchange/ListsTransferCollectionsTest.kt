package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** Export and import of the Disliked list and of collections, written through the normal repositories. */
class ListsTransferCollectionsTest {
    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val collections = CollectionRepository(InMemoryCollectionStore(), clock)
    private val transfer = ListsTransfer(taste, watchLater, collections, clock)

    private val show = title("tt1", "Severance")
    private val movie = title("tt2", "Dune", kind = TitleKind.MOVIE)
    private val a = title("tt10", "A")
    private val b = title("tt11", "B")
    private val c = title("tt12", "C")
    private val old = title("tt20", "Old")

    private suspend fun like(vararg titles: Title) = titles.forEach { taste.toggleLike(it); clock.advance(Duration.ofSeconds(1)) }
    private suspend fun dislike(vararg titles: Title) = titles.forEach { taste.toggleDislike(it); clock.advance(Duration.ofSeconds(1)) }
    private suspend fun makeCollection(name: String, vararg titles: Title): Long {
        val id = (collections.create(name) as CollectionResult.Saved).collection.id
        collections.addTitles(id, titles.toList())
        clock.advance(Duration.ofSeconds(1))
        return id
    }

    private suspend fun likedIds() = transfer.currentLists().getValue(TransferList.LIKED).map { it.id }
    private suspend fun dislikedIds() = transfer.currentLists().getValue(TransferList.DISLIKED).map { it.id }
    private suspend fun idsIn(name: String) =
        collections.observeAll().first().first { it.name == name }.titles.map { it.id }
    private suspend fun collectionNames() = collections.observeAll().first().map { it.name }

    private fun fileOf(
        liked: List<Title> = emptyList(),
        disliked: List<Title> = emptyList(),
        cols: List<CollectionFile> = emptyList(),
    ) = ListsFile(
        ListsFile.CURRENT_VERSION,
        mapOf(TransferList.LIKED to liked, TransferList.DISLIKED to disliked),
        collections = cols,
    )

    private fun merge(vararg ids: String) = ListImportAction(ImportMode.MERGE, ids.toSet())
    private val replace = ListImportAction(ImportMode.REPLACE, emptySet())

    private fun request(
        lists: Map<TransferList, ListImportAction> = emptyMap(),
        cols: Map<String, ListImportAction> = emptyMap(),
    ) = ImportRequest(lists, cols)

    // --- export: Disliked ---

    @Test
    fun `the Disliked list holds both sections newest first`() = runTest {
        dislike(show, movie)
        assertEquals(listOf(movie, show), transfer.currentLists().getValue(TransferList.DISLIKED))
    }

    @Test
    fun `a disliked title is not in the Liked list of the file`() = runTest {
        like(a)
        dislike(b)
        val file = transfer.buildFile(ExportSelection.initial(transfer.counts()))
        assertEquals(listOf(a), file.lists.getValue(TransferList.LIKED))
        assertEquals(listOf(b), file.lists.getValue(TransferList.DISLIKED))
    }

    // --- export: collections ---

    @Test
    fun `collection counts are given per id and include empty collections`() = runTest {
        val full = makeCollection("Full", show, movie)
        val empty = makeCollection("Empty")
        assertEquals(mapOf(full to 2, empty to 0), transfer.collectionCounts())
    }

    @Test
    fun `the file holds the ticked collections with their titles, newest created first`() = runTest {
        makeCollection("First", show)
        makeCollection("Second", movie, a)
        val file = transfer.buildFile(ExportSelection.initial(transfer.counts(), transfer.collectionCounts()))
        assertEquals(listOf("Second", "First"), file.collections.map { it.name })
        assertEquals(setOf(movie, a), file.collections.first().titles.toSet())
    }

    @Test
    fun `an unticked collection and an empty collection are not in the file`() = runTest {
        val first = makeCollection("First", show)
        makeCollection("Second", movie)
        makeCollection("Empty")
        val selection = ExportSelection.initial(transfer.counts(), transfer.collectionCounts()).toggleCollection(first)
        assertEquals(listOf("Second"), transfer.buildFile(selection).collections.map { it.name })
    }

    @Test
    fun `collection titles keep all their data`() = runTest {
        val rich = title("tt5", "Rich", genres = listOf("Drama", "Sci-Fi"), year = 2020, rating = 8.1, imageUrl = "https://x/y.jpg")
        makeCollection("A", rich)
        val file = transfer.buildFile(ExportSelection.initial(transfer.counts(), transfer.collectionCounts()))
        assertEquals(listOf(rich), file.collections.single().titles)
    }

    // --- import: Disliked ---

    @Test
    fun `importing a disliked title into Disliked clears its like`() = runTest {
        like(a, b)
        transfer.import(fileOf(disliked = listOf(a)), request(mapOf(TransferList.DISLIKED to merge("tt10"))))
        assertEquals(listOf("tt10"), dislikedIds())
        assertEquals(listOf("tt11"), likedIds())
    }

    @Test
    fun `importing a liked title still clears an existing dislike`() = runTest {
        dislike(a)
        transfer.import(fileOf(liked = listOf(a)), request(mapOf(TransferList.LIKED to merge("tt10"))))
        assertEquals(listOf("tt10"), likedIds())
        assertTrue(dislikedIds().isEmpty())
    }

    @Test
    fun `merge into Disliked adds only ticked new titles above the existing ones`() = runTest {
        dislike(old)
        val outcome = transfer.import(
            fileOf(disliked = listOf(a, b, c)),
            request(mapOf(TransferList.DISLIKED to merge("tt10", "tt12"))),
        )
        assertEquals(listOf("tt10", "tt12", "tt20"), dislikedIds())
        assertEquals(2, outcome.addedCount)
    }

    @Test
    fun `replace on Disliked makes it equal to the file and never likes the removed titles`() = runTest {
        dislike(old, b)
        like(a)
        val outcome = transfer.import(fileOf(disliked = listOf(b, c)), request(mapOf(TransferList.DISLIKED to replace)))
        assertEquals(listOf("tt11", "tt12"), dislikedIds())
        assertEquals(listOf("tt10"), likedIds()) // untouched, and "Old" did not become liked
        assertEquals(1, outcome.removedCount)
        assertEquals(1, outcome.addedCount)
    }

    @Test
    fun `replace on Disliked with a title that is liked here turns the like into a dislike`() = runTest {
        like(a)
        transfer.import(fileOf(disliked = listOf(a)), request(mapOf(TransferList.DISLIKED to replace)))
        assertEquals(listOf("tt10"), dislikedIds())
        assertTrue(likedIds().isEmpty())
    }

    @Test
    fun `undo of a Disliked import brings back the likes it cleared`() = runTest {
        like(a, old)
        val likedBefore = likedIds()
        val outcome = transfer.import(fileOf(disliked = listOf(a)), request(mapOf(TransferList.DISLIKED to merge("tt10"))))
        transfer.undo(outcome.undo)
        assertEquals(likedBefore, likedIds())
        assertTrue(dislikedIds().isEmpty())
    }

    // --- import: collections ---

    @Test
    fun `a collection that is not on this phone is created with the ticked titles in file order`() = runTest {
        val file = fileOf(cols = listOf(CollectionFile("Road trip", listOf(a, b, c))))
        val outcome = transfer.import(file, request(cols = mapOf("Road trip" to merge("tt10", "tt12"))))
        assertEquals(listOf("Road trip"), collectionNames())
        assertEquals(listOf("tt10", "tt12"), idsIn("Road trip"))
        assertEquals(listOf(CollectionImportResult("Road trip", created = true, added = 2, removed = 0)), outcome.collections)
    }

    @Test
    fun `a collection is matched by its name ignoring letter case, so no copy is made`() = runTest {
        makeCollection("Sunday night", old)
        val file = fileOf(cols = listOf(CollectionFile("SUNDAY NIGHT", listOf(a))))
        val outcome = transfer.import(file, request(cols = mapOf("SUNDAY NIGHT" to merge("tt10"))))
        assertEquals(listOf("Sunday night"), collectionNames())
        assertEquals(listOf("tt10", "tt20"), idsIn("Sunday night"))
        assertFalse(outcome.collections.single().created)
    }

    @Test
    fun `merge into an existing collection adds only ticked new titles and never removes`() = runTest {
        makeCollection("Mix", old, show)
        val file = fileOf(cols = listOf(CollectionFile("Mix", listOf(show, a, b))))
        transfer.import(file, request(cols = mapOf("Mix" to merge("tt1", "tt10"))))
        assertEquals(setOf("tt20", "tt1", "tt10"), idsIn("Mix").toSet())
        assertEquals(3, idsIn("Mix").size)
    }

    @Test
    fun `replace makes an existing collection equal to the file and reports removed and added`() = runTest {
        makeCollection("Mix", old, show)
        val file = fileOf(cols = listOf(CollectionFile("Mix", listOf(show, a, b))))
        val outcome = transfer.import(file, request(cols = mapOf("Mix" to replace)))
        assertEquals(setOf("tt1", "tt10", "tt11"), idsIn("Mix").toSet())
        assertEquals(CollectionImportResult("Mix", created = false, added = 2, removed = 1), outcome.collections.single())
    }

    @Test
    fun `replace never touches collections that are not in the file`() = runTest {
        makeCollection("Mine only", old)
        makeCollection("Mix", show)
        val file = fileOf(cols = listOf(CollectionFile("Mix", listOf(a))))
        transfer.import(file, request(cols = mapOf("Mix" to replace)))
        assertEquals(listOf("tt20"), idsIn("Mine only"))
    }

    @Test
    fun `replace of a collection does not remove those titles from other collections or lists`() = runTest {
        like(show)
        makeCollection("Other", show)
        makeCollection("Mix", show)
        transfer.import(fileOf(cols = listOf(CollectionFile("Mix", listOf(a)))), request(cols = mapOf("Mix" to replace)))
        assertEquals(listOf("tt1"), idsIn("Other"))
        assertEquals(listOf("tt1"), likedIds())
    }

    @Test
    fun `a switched off collection is not created or changed`() = runTest {
        makeCollection("Mix", old)
        val file = fileOf(cols = listOf(CollectionFile("Mix", listOf(a)), CollectionFile("Road trip", listOf(b))))
        transfer.import(file, request(cols = emptyMap()))
        assertEquals(listOf("Mix"), collectionNames().sorted())
        assertEquals(listOf("tt20"), idsIn("Mix"))
    }

    @Test
    fun `a new collection with no ticked titles is not created`() = runTest {
        val file = fileOf(cols = listOf(CollectionFile("Road trip", listOf(a))))
        val outcome = transfer.import(file, request(cols = mapOf("Road trip" to merge())))
        assertTrue(collectionNames().isEmpty())
        assertTrue(outcome.collections.isEmpty())
    }

    @Test
    fun `an import never creates two collections with the same name`() = runTest {
        val file = fileOf(cols = listOf(CollectionFile("Road trip", listOf(a))))
        transfer.import(file, request(cols = mapOf("Road trip" to merge("tt10"))))
        transfer.import(file, request(cols = mapOf("Road trip" to merge("tt10"))))
        assertEquals(listOf("Road trip"), collectionNames())
    }

    @Test
    fun `imported collections count in the added total`() = runTest {
        like(old)
        val file = fileOf(liked = listOf(a), cols = listOf(CollectionFile("Road trip", listOf(b, c))))
        val outcome = transfer.import(file, request(mapOf(TransferList.LIKED to merge("tt10")), mapOf("Road trip" to merge("tt11", "tt12"))))
        assertEquals(3, outcome.addedCount)
    }

    @Test
    fun `a title in a new collection is not added to Liked or Watch later`() = runTest {
        val file = fileOf(cols = listOf(CollectionFile("Road trip", listOf(a))))
        transfer.import(file, request(cols = mapOf("Road trip" to merge("tt10"))))
        assertTrue(likedIds().isEmpty())
        assertTrue(transfer.currentLists().getValue(TransferList.WATCH_LATER).isEmpty())
    }

    // --- undo with collections ---

    @Test
    fun `undo removes created collections and restores changed ones`() = runTest {
        makeCollection("Mix", old, show)
        val before = collections.observeAll().first().toSet()
        val file = fileOf(cols = listOf(CollectionFile("Mix", listOf(a)), CollectionFile("Road trip", listOf(b))))
        val outcome = transfer.import(file, request(cols = mapOf("Mix" to replace, "Road trip" to merge("tt11"))))
        assertNotNull(outcome.undo.collectionsBefore)
        transfer.undo(outcome.undo)
        assertEquals(before, collections.observeAll().first().toSet())
    }

    @Test
    fun `undo brings back the collection titles that a replace removed`() = runTest {
        makeCollection("Mix", old, show)
        val outcome = transfer.import(fileOf(cols = listOf(CollectionFile("Mix", listOf(a)))), request(cols = mapOf("Mix" to replace)))
        transfer.undo(outcome.undo)
        assertEquals(setOf("tt20", "tt1"), idsIn("Mix").toSet())
    }

    @Test
    fun `an import that touched no collection leaves collections out of the undo`() = runTest {
        like(old)
        val outcome = transfer.import(fileOf(liked = listOf(a)), request(mapOf(TransferList.LIKED to merge("tt10"))))
        assertEquals(null, outcome.undo.collectionsBefore)
        makeCollection("Made later", show)
        transfer.undo(outcome.undo)
        assertEquals(listOf("Made later"), collectionNames()) // not wiped
    }

    @Test
    fun `undo twice gives the same result as once`() = runTest {
        makeCollection("Mix", old)
        val before = collections.observeAll().first().toSet()
        val outcome = transfer.import(
            fileOf(cols = listOf(CollectionFile("Road trip", listOf(b)))),
            request(cols = mapOf("Road trip" to merge("tt11"))),
        )
        transfer.undo(outcome.undo)
        transfer.undo(outcome.undo)
        assertEquals(before, collections.observeAll().first().toSet())
    }

    // --- the whole trip ---

    @Test
    fun `export and import on a fresh phone gives the same lists and collections`() = runTest {
        like(show)
        dislike(a)
        makeCollection("Sunday night", show, movie)
        makeCollection("Road trip", b)
        val text = ListsFileCodec.encode(
            transfer.buildFile(ExportSelection.initial(transfer.counts(), transfer.collectionCounts())),
        )

        val freshCollections = CollectionRepository(InMemoryCollectionStore(), clock)
        val fresh = ListsTransfer(TasteRepository(InMemoryTasteStore(), clock), WatchLaterRepository(InMemoryWatchLaterStore(), clock), freshCollections, clock)
        val file = (ListsFileCodec.decode(text) as DecodeResult.Valid).file
        val preview = ImportPreview.build(file, fresh.currentLists(), fresh.currentCollections())
        fresh.import(file, ImportSession.start(preview).toRequest())

        assertEquals(transfer.currentLists(), fresh.currentLists())
        val original = collections.observeAll().first().associate { it.name to it.titles.toSet() }
        val copy = freshCollections.observeAll().first().associate { it.name to it.titles.toSet() }
        assertEquals(original, copy)
    }

    @Test
    fun `matching uses the name as the codec trims it and the request key is exactly that name`() = runTest {
        makeCollection("Sunday night", old)
        val text = """{"version": 1, "collections": [{"name": "  SUNDAY NIGHT ", "titles": [{"id": "tt10", "kind": "TV", "name": "A"}]}]}"""
        val file = (ListsFileCodec.decode(text) as DecodeResult.Valid).file
        val key = file.collections.single().name
        assertEquals("SUNDAY NIGHT", key)
        transfer.import(file, request(cols = mapOf(key to merge("tt10"))))
        assertEquals(listOf("Sunday night"), collectionNames())
        assertEquals(setOf("tt10", "tt20"), idsIn("Sunday night").toSet())
    }

    @Test
    fun `replace on Liked removes a title but a collection keeps its own copy`() = runTest {
        like(a, old)
        makeCollection("Mine", old)
        transfer.import(fileOf(liked = listOf(a)), request(mapOf(TransferList.LIKED to replace)))
        assertEquals(listOf("tt10"), likedIds())
        assertEquals(listOf("tt20"), idsIn("Mine"))
    }

    @Test
    fun `replace on Disliked removes a title but a collection keeps its own copy`() = runTest {
        dislike(a, old)
        makeCollection("Mine", old)
        transfer.import(fileOf(disliked = listOf(a)), request(mapOf(TransferList.DISLIKED to replace)))
        assertEquals(listOf("tt10"), dislikedIds())
        assertEquals(listOf("tt20"), idsIn("Mine"))
    }

    @Test
    fun `the same title ticked in two new collections ends up in both`() = runTest {
        val file = fileOf(cols = listOf(CollectionFile("Road trip", listOf(a, b)), CollectionFile("Night", listOf(a, c))))
        transfer.import(file, request(cols = mapOf("Road trip" to merge("tt10", "tt11"), "Night" to merge("tt10", "tt12"))))
        assertEquals(setOf("tt10", "tt11"), idsIn("Road trip").toSet())
        assertEquals(setOf("tt10", "tt12"), idsIn("Night").toSet())
    }
}
