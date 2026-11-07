package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * The Import sheet with collections: the preview compares by collection name (ignoring case), the session has one
 * tri-state parent "Collections" with a switch, Merge | Replace and title ticks per collection, and the Liked /
 * Disliked clash notes.
 */
class ImportSessionCollectionsTest {
    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val c = title("tt3", "C")
    private val d = title("tt4", "D")
    private val e = title("tt5", "E")

    private fun phoneCollection(id: Long, name: String, vararg titles: Title) = TitleCollection(
        id, name, Instant.EPOCH, titles.mapIndexed { i, t -> CollectionEntry(t, Instant.EPOCH.plusSeconds(i.toLong())) },
    )

    private fun fileWith(
        lists: Map<TransferList, List<Title>> = emptyMap(),
        vararg cols: CollectionFile,
    ) = ListsFile(ListsFile.CURRENT_VERSION, lists, collections = cols.toList())

    /** File: "Sunday night" exists on the phone (has A and D; file has A, B, C), "Road trip" is new. */
    private val file = fileWith(
        emptyMap(),
        CollectionFile("sunday NIGHT", listOf(a, b, c)),
        CollectionFile("Road trip", listOf(d, e)),
    )
    private val phone = listOf(phoneCollection(7L, "Sunday night", a, d))

    private fun preview() = ImportPreview.build(file, emptyMap(), phone)
    private fun start() = ImportSession.start(preview())

    // --- preview ---

    @Test
    fun `a collection with the same name in other letter case is matched to the one on the phone`() {
        val match = preview().collections.first { it.name == "sunday NIGHT" }
        assertEquals(7L, match.existingId)
        assertFalse(match.isNew)
        assertEquals(listOf("tt2", "tt3"), match.newTitles.map { it.id })
        assertEquals(1, match.alreadyHaveCount)
        assertEquals(listOf("tt4"), match.removedTitles.map { it.id })
    }

    @Test
    fun `a collection that is not on the phone is new with all its titles new`() {
        val road = preview().collections.first { it.name == "Road trip" }
        assertNull(road.existingId)
        assertTrue(road.isNew)
        assertEquals(listOf("tt4", "tt5"), road.newTitles.map { it.id })
        assertEquals(0, road.alreadyHaveCount)
        assertTrue(road.removedTitles.isEmpty())
    }

    @Test
    fun `a collection with no titles in the file is not offered`() {
        val p = ImportPreview.build(fileWith(emptyMap(), CollectionFile("Empty", emptyList())), emptyMap(), emptyList())
        assertTrue(p.collections.isEmpty())
        assertTrue(p.isFileEmpty)
    }

    @Test
    fun `a file with only collections is not an empty file`() {
        assertFalse(preview().isFileEmpty)
    }

    @Test
    fun `nothing new when every collection title is already there`() {
        val f = fileWith(emptyMap(), CollectionFile("Sunday night", listOf(a, d)))
        assertTrue(ImportPreview.build(f, emptyMap(), phone).nothingNew)
    }

    @Test
    fun `new collections count as something new`() {
        assertFalse(preview().nothingNew)
    }

    // --- preview: Liked / Disliked clash notes ---

    @Test
    fun `new Liked titles that are disliked on the phone are counted as a clash`() {
        val f = fileWith(mapOf(TransferList.LIKED to listOf(a, b)))
        val current = mapOf(TransferList.LIKED to emptyList(), TransferList.DISLIKED to listOf(a))
        assertEquals(1, ImportPreview.build(f, current, emptyList()).lists.single().clashCount)
    }

    @Test
    fun `new Disliked titles that are liked on the phone are counted as a clash`() {
        val f = fileWith(mapOf(TransferList.DISLIKED to listOf(a, b, c)))
        val current = mapOf(TransferList.LIKED to listOf(a, b), TransferList.DISLIKED to listOf(c))
        val preview = ImportPreview.build(f, current, emptyList()).lists.single()
        assertEquals(2, preview.clashCount)
        assertEquals(1, preview.alreadyHaveCount)
    }

    @Test
    fun `Watch later never has a clash`() {
        val f = fileWith(mapOf(TransferList.WATCH_LATER to listOf(a)))
        val current = mapOf(TransferList.LIKED to listOf(a), TransferList.DISLIKED to listOf(a))
        assertEquals(0, ImportPreview.build(f, current, emptyList()).lists.single().clashCount)
    }

    @Test
    fun `lists with no clash have a zero clash count`() {
        val f = fileWith(mapOf(TransferList.LIKED to listOf(a)))
        assertEquals(0, ImportPreview.build(f, emptyMap(), emptyList()).lists.single().clashCount)
    }

    // --- session start ---

    @Test
    fun `every collection starts on, in Merge, with all new titles ticked`() {
        val s = start()
        assertTrue(s.isCollectionEnabled("sunday NIGHT"))
        assertTrue(s.isCollectionEnabled("Road trip"))
        assertEquals(ImportMode.MERGE, s.collectionModeOf("sunday NIGHT"))
        assertEquals(2, s.collectionTickedCount("sunday NIGHT"))
        assertEquals(2, s.collectionTickedCount("Road trip"))
        assertEquals(TickState.ALL, s.collectionsState)
    }

    @Test
    fun `add count includes ticked collection titles`() {
        assertEquals(4, start().addCount)
    }

    @Test
    fun `created count is the number of new collections that will get titles`() {
        assertEquals(1, start().createdCount)
    }

    // --- per collection ---

    @Test
    fun `unticking a title lowers the add count`() {
        val s = start().toggleCollectionTitle("sunday NIGHT", "tt2")
        assertFalse(s.isCollectionTitleTicked("sunday NIGHT", "tt2"))
        assertEquals(3, s.addCount)
    }

    @Test
    fun `a title id that is not a new title of the collection is ignored`() {
        assertEquals(start(), start().toggleCollectionTitle("sunday NIGHT", "tt1"))
        assertEquals(start(), start().toggleCollectionTitle("Unknown", "tt2"))
    }

    @Test
    fun `replace on an existing collection adds all new titles and removes the rest`() {
        val s = start().setCollectionMode("sunday NIGHT", ImportMode.REPLACE)
        assertEquals(ImportMode.REPLACE, s.collectionModeOf("sunday NIGHT"))
        assertEquals(2 + 2, s.addCount)
        assertEquals(1, s.removeCount)
    }

    @Test
    fun `a new collection has no Replace, the mode stays Merge`() {
        val s = start().setCollectionMode("Road trip", ImportMode.REPLACE)
        assertEquals(ImportMode.MERGE, s.collectionModeOf("Road trip"))
        assertEquals(0, s.removeCount)
    }

    @Test
    fun `a switched off collection adds and removes nothing`() {
        val s = start().setCollectionMode("sunday NIGHT", ImportMode.REPLACE).setCollectionEnabled("sunday NIGHT", false)
        assertEquals(2, s.addCount)
        assertEquals(0, s.removeCount)
    }

    @Test
    fun `a new collection with no ticked titles is not counted as created`() {
        val s = start().toggleCollectionTitle("Road trip", "tt4").toggleCollectionTitle("Road trip", "tt5")
        assertEquals(0, s.createdCount)
    }

    // --- parent ---

    @Test
    fun `switching one child off gives the middle state`() {
        assertEquals(TickState.SOME, start().setCollectionEnabled("Road trip", false).collectionsState)
    }

    @Test
    fun `tapping the parent when all are on switches all off, and again switches all on`() {
        val off = start().toggleAllCollections()
        assertEquals(TickState.NONE, off.collectionsState)
        assertFalse(off.isCollectionEnabled("sunday NIGHT"))
        assertEquals(TickState.ALL, off.toggleAllCollections().collectionsState)
    }

    @Test
    fun `tapping the parent in the middle state switches all on`() {
        val s = start().setCollectionEnabled("Road trip", false).toggleAllCollections()
        assertEquals(TickState.ALL, s.collectionsState)
    }

    @Test
    fun `a file with a single collection still has a parent with one child`() {
        val one = ImportSession.start(ImportPreview.build(fileWith(emptyMap(), CollectionFile("Solo", listOf(a))), emptyMap(), emptyList()))
        assertEquals(TickState.ALL, one.collectionsState)
        assertEquals(1, one.preview.collections.size)
    }

    @Test
    fun `without collections in the file the parent is empty`() {
        val s = ImportSession.start(ImportPreview.build(fileWith(mapOf(TransferList.LIKED to listOf(a))), emptyMap(), emptyList()))
        assertEquals(TickState.NONE, s.collectionsState)
    }

    // --- request ---

    @Test
    fun `the request carries only switched on collections with their mode and ticks`() {
        val s = start().setCollectionMode("sunday NIGHT", ImportMode.REPLACE).toggleCollectionTitle("Road trip", "tt5")
        val request = s.toRequest()
        assertEquals(ListImportAction(ImportMode.REPLACE, setOf("tt2", "tt3")), request.collections["sunday NIGHT"])
        assertEquals(ListImportAction(ImportMode.MERGE, setOf("tt4")), request.collections["Road trip"])
        val off = s.setCollectionEnabled("Road trip", false).toRequest()
        assertEquals(setOf("sunday NIGHT"), off.collections.keys)
    }

    @Test
    fun `lists and collections confirm together`() {
        val f = fileWith(mapOf(TransferList.DISLIKED to listOf(a)), CollectionFile("Road trip", listOf(b)))
        val s = ImportSession.start(ImportPreview.build(f, emptyMap(), emptyList()))
        assertEquals(2, s.addCount)
        assertTrue(s.canConfirm)
        assertEquals(setOf(TransferList.DISLIKED), s.toRequest().actions.keys)
        assertEquals(setOf("Road trip"), s.toRequest().collections.keys)
    }

    @Test
    fun `with every collection title unticked and nothing else the confirm button is off`() {
        val f = fileWith(emptyMap(), CollectionFile("Road trip", listOf(b)))
        val s = ImportSession.start(ImportPreview.build(f, emptyMap(), emptyList())).toggleCollectionTitle("Road trip", "tt2")
        assertFalse(s.canConfirm)
    }
}
