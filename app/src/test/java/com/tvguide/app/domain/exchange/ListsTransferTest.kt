package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** Export reads the real repositories; import writes through them, so Liked / Disliked stay exclusive. */
class ListsTransferTest {
    private val clock = MutableClock(Instant.parse("2026-11-06T10:00:00Z"))
    private val taste = TasteRepository(InMemoryTasteStore(), clock)
    private val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
    private val transfer = ListsTransfer(taste, watchLater, CollectionRepository(InMemoryCollectionStore(), clock), clock)

    private val show = title("tv1", "Severance", genres = listOf("Drama", "Sci-Fi"), service = Service.APPLE_TV_PLUS, year = 2022)
    private val movie = title("tt2", "Coraline", kind = TitleKind.MOVIE, genres = listOf("Animation"), year = 2009)
    private val a = title("tt10", "A")
    private val b = title("tt11", "B")
    private val c = title("tt12", "C")
    private val old = title("tt20", "Old")

    private suspend fun like(vararg titles: Title) = titles.forEach { taste.toggleLike(it); clock.advance(Duration.ofSeconds(1)) }
    private suspend fun dislike(vararg titles: Title) = titles.forEach { taste.toggleDislike(it); clock.advance(Duration.ofSeconds(1)) }
    private suspend fun later(vararg titles: Title) = titles.forEach { watchLater.toggle(it); clock.advance(Duration.ofSeconds(1)) }

    private suspend fun likedIds() = transfer.currentLists().getValue(TransferList.LIKED).map { it.id }
    private suspend fun laterIds() = transfer.currentLists().getValue(TransferList.WATCH_LATER).map { it.id }
    private suspend fun dislikedIds() =
        TitleKind.entries.flatMap { taste.observe(it, Taste.DISLIKED).first() }.map { it.id }.sorted()

    private fun fileOf(liked: List<Title> = emptyList(), later: List<Title> = emptyList()) =
        ListsFile(ListsFile.CURRENT_VERSION, mapOf(TransferList.LIKED to liked, TransferList.WATCH_LATER to later))

    private fun request(vararg actions: Pair<TransferList, ListImportAction>) = ImportRequest(mapOf(*actions))
    private fun merge(vararg ids: String) = ListImportAction(ImportMode.MERGE, ids.toSet())
    private val replace = ListImportAction(ImportMode.REPLACE, emptySet())

    // --- export ---

    @Test
    fun `counts cover both sections of each list, disliked titles have their own count`() = runTest {
        like(show, movie)
        dislike(a)
        later(b)
        assertEquals(mapOf(TransferList.LIKED to 2, TransferList.WATCH_LATER to 1, TransferList.DISLIKED to 1), transfer.counts())
    }

    @Test
    fun `counts are zero for empty lists`() = runTest {
        assertEquals(mapOf(TransferList.LIKED to 0, TransferList.WATCH_LATER to 0, TransferList.DISLIKED to 0), transfer.counts())
    }

    @Test
    fun `export file holds the ticked lists, newest first, TV and movies together`() = runTest {
        like(show, movie) // movie is newer
        later(a)
        val file = transfer.buildFile(ExportSelection.initial(transfer.counts()))
        assertEquals(ListsFile.CURRENT_VERSION, file.version)
        assertEquals(listOf(movie, show), file.lists.getValue(TransferList.LIKED))
        assertEquals(listOf(a), file.lists.getValue(TransferList.WATCH_LATER))
    }

    @Test
    fun `an unticked list is not in the file`() = runTest {
        like(show)
        later(a)
        val selection = ExportSelection.initial(transfer.counts()).toggle(TransferList.WATCH_LATER)
        assertEquals(setOf(TransferList.LIKED), transfer.buildFile(selection).lists.keys)
    }

    @Test
    fun `a ticked list that has become empty is left out but the file is still made`() = runTest {
        like(show)
        later(a)
        val selection = ExportSelection.initial(transfer.counts())
        watchLater.toggle(a) // emptied after the user ticked it
        val file = transfer.buildFile(selection)
        assertEquals(setOf(TransferList.LIKED), file.lists.keys)
        assertEquals(listOf(show), file.lists.getValue(TransferList.LIKED))
    }

    @Test
    fun `a title that is liked and on Watch later appears in both lists of the file`() = runTest {
        like(show)
        later(show)
        val file = transfer.buildFile(ExportSelection.initial(transfer.counts()))
        assertEquals(listOf(show), file.lists.getValue(TransferList.LIKED))
        assertEquals(listOf(show), file.lists.getValue(TransferList.WATCH_LATER))
    }

    // --- merge ---

    @Test
    fun `merge adds only the ticked new titles, in file order, above the existing ones`() = runTest {
        like(old)
        val outcome = transfer.import(fileOf(liked = listOf(a, b, c)), request(TransferList.LIKED to merge("tt10", "tt12")))
        assertEquals(listOf("tt10", "tt12", "tt20"), likedIds())
        assertEquals(2, outcome.addedCount)
        assertEquals(0, outcome.removedCount)
    }

    @Test
    fun `merge never removes anything`() = runTest {
        like(old)
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to merge("tt10")))
        assertTrue("tt20" in likedIds())
    }

    @Test
    fun `merge ignores ticked ids that are not in the file`() = runTest {
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to merge("tt10", "nope")))
        assertEquals(listOf("tt10"), likedIds())
    }

    @Test
    fun `merge does not duplicate or reorder a title the user already has`() = runTest {
        like(a, old)
        val outcome = transfer.import(fileOf(liked = listOf(a, b)), request(TransferList.LIKED to merge("tt10", "tt11")))
        // liked before: old (newer), a. B is new and goes on top; a keeps its place.
        assertEquals(listOf("tt11", "tt20", "tt10"), likedIds())
        assertEquals(1, outcome.addedCount)
    }

    @Test
    fun `imported titles keep all their data so cards work offline`() = runTest {
        transfer.import(fileOf(liked = listOf(show), later = listOf(movie)), request(
            TransferList.LIKED to merge("tv1"), TransferList.WATCH_LATER to merge("tt2"),
        ))
        assertEquals(listOf(show), transfer.currentLists().getValue(TransferList.LIKED))
        assertEquals(listOf(movie), transfer.currentLists().getValue(TransferList.WATCH_LATER))
    }

    @Test
    fun `a switched off list is not touched`() = runTest {
        like(old)
        transfer.import(fileOf(liked = listOf(a), later = listOf(b)), request(TransferList.WATCH_LATER to merge("tt11")))
        assertEquals(listOf("tt20"), likedIds())
        assertEquals(listOf("tt11"), laterIds())
    }

    @Test
    fun `liking an imported title clears an existing dislike of it`() = runTest {
        dislike(a, b)
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to merge("tt10")))
        assertEquals(listOf("tt10"), likedIds())
        assertEquals(listOf("tt11"), dislikedIds())
    }

    @Test
    fun `importing into Watch later does not change Liked or Disliked`() = runTest {
        like(a)
        dislike(b)
        transfer.import(fileOf(later = listOf(a, b)), request(TransferList.WATCH_LATER to merge("tt10", "tt11")))
        assertEquals(listOf("tt10"), likedIds())
        assertEquals(listOf("tt11"), dislikedIds())
        assertEquals(setOf("tt10", "tt11"), laterIds().toSet())
    }

    // --- replace ---

    @Test
    fun `replace makes the list equal to the file in file order and reports removed and added`() = runTest {
        like(old, b)
        val outcome = transfer.import(fileOf(liked = listOf(a, b, c)), request(TransferList.LIKED to replace))
        assertEquals(listOf("tt10", "tt11", "tt12"), likedIds())
        assertEquals(2, outcome.addedCount) // a and c
        assertEquals(1, outcome.removedCount) // old
    }

    @Test
    fun `replace leaves Disliked and the other list alone`() = runTest {
        like(old)
        dislike(b)
        later(c)
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to replace))
        assertEquals(listOf("tt11"), dislikedIds())
        assertEquals(listOf("tt12"), laterIds())
    }

    @Test
    fun `replace with a disliked title in the file turns the dislike into a like`() = runTest {
        dislike(a)
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to replace))
        assertEquals(listOf("tt10"), likedIds())
        assertTrue(dislikedIds().isEmpty())
    }

    @Test
    fun `removing a title through replace does not dislike it`() = runTest {
        like(old)
        transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to replace))
        assertTrue(dislikedIds().isEmpty())
    }

    @Test
    fun `replace of Watch later keeps Liked as it was`() = runTest {
        like(a)
        later(old)
        transfer.import(fileOf(later = listOf(b)), request(TransferList.WATCH_LATER to replace))
        assertEquals(listOf("tt11"), laterIds())
        assertEquals(listOf("tt10"), likedIds())
    }

    @Test
    fun `an empty request changes nothing`() = runTest {
        like(a)
        val outcome = transfer.import(fileOf(liked = listOf(b)), ImportRequest(emptyMap()))
        assertEquals(listOf("tt10"), likedIds())
        assertEquals(0, outcome.addedCount)
        assertEquals(0, outcome.removedCount)
    }

    // --- undo ---

    @Test
    fun `undo after merge restores exactly the previous lists`() = runTest {
        like(old)
        dislike(a)
        later(c)
        val before = transfer.currentLists()
        val dislikedBefore = dislikedIds()
        val outcome = transfer.import(fileOf(liked = listOf(a, b), later = listOf(b)), request(
            TransferList.LIKED to merge("tt10", "tt11"), TransferList.WATCH_LATER to merge("tt11"),
        ))
        transfer.undo(outcome.undo)
        assertEquals(before, transfer.currentLists())
        assertEquals(dislikedBefore, dislikedIds())
    }

    @Test
    fun `undo after replace brings back the removed titles in their old order`() = runTest {
        like(old, b, c) // newest first: c, b, old
        later(a)
        val before = transfer.currentLists()
        val outcome = transfer.import(fileOf(liked = listOf(a), later = emptyList()), request(TransferList.LIKED to replace))
        transfer.undo(outcome.undo)
        assertEquals(before, transfer.currentLists())
        assertEquals(listOf("tt12", "tt11", "tt20"), likedIds())
    }

    @Test
    fun `undo after a replace that turned a dislike into a like brings the dislike back`() = runTest {
        like(old, b) // liked: b (newer), old
        dislike(a)
        val outcome = transfer.import(fileOf(liked = listOf(a, b)), request(TransferList.LIKED to replace))
        assertEquals(listOf("tt10", "tt11"), likedIds())
        assertTrue(dislikedIds().isEmpty())

        transfer.undo(outcome.undo)

        assertEquals(listOf("tt10"), dislikedIds())
        assertEquals(listOf("tt11", "tt20"), likedIds())
    }

    @Test
    fun `undo also restores changes made after the import was taken`() = runTest {
        like(old)
        val before = transfer.currentLists()
        val outcome = transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to merge("tt10")))
        like(b) // the user keeps using the app after importing
        transfer.undo(outcome.undo)
        assertEquals(before, transfer.currentLists())
    }

    @Test
    fun `undo twice gives the same result as once`() = runTest {
        like(old)
        val before = transfer.currentLists()
        val outcome = transfer.import(fileOf(liked = listOf(a)), request(TransferList.LIKED to replace))
        transfer.undo(outcome.undo)
        transfer.undo(outcome.undo)
        assertEquals(before, transfer.currentLists())
    }

    // --- whole trip ---

    @Test
    fun `export through the file format and import on a fresh phone gives the same lists`() = runTest {
        like(show, movie)
        later(a, b)
        val text = ListsFileCodec.encode(transfer.buildFile(ExportSelection.initial(transfer.counts())))

        val freshTaste = TasteRepository(InMemoryTasteStore(), clock)
        val freshLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
        val fresh = ListsTransfer(freshTaste, freshLater, CollectionRepository(InMemoryCollectionStore(), clock), clock)
        val file = (ListsFileCodec.decode(text) as DecodeResult.Valid).file
        val preview = ImportPreview.build(file, fresh.currentLists())
        fresh.import(file, ImportSession.start(preview).toRequest())

        assertEquals(transfer.currentLists(), fresh.currentLists())
    }
}
