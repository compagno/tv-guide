package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state of the one Import sheet: per-list switch, Merge | Replace, and which new titles are ticked. */
class ImportSessionTest {
    private val a = title("tt1", "A")
    private val b = title("tt2", "B")
    private val c = title("tt3", "C")
    private val d = title("tt4", "D")
    private val e = title("tt5", "E")

    private fun file(liked: List<Title> = emptyList(), later: List<Title> = emptyList()) =
        ListsFile(ListsFile.CURRENT_VERSION, mapOf(TransferList.LIKED to liked, TransferList.WATCH_LATER to later))

    private fun current(liked: List<Title> = emptyList(), later: List<Title> = emptyList()) =
        mapOf(TransferList.LIKED to liked, TransferList.WATCH_LATER to later)

    /** File liked = A B C, already liked = B, X. So new = A, C; kept = B; removed on Replace = X. */
    private val x = title("tt9", "X")
    private fun typicalSession() = ImportSession.start(
        ImportPreview.build(file(liked = listOf(a, b, c)), current(liked = listOf(b, x))),
    )

    // --- preview numbers ---

    @Test
    fun `preview lists new titles, titles already owned and titles a replace would remove`() {
        val preview = ImportPreview.build(file(liked = listOf(a, b, c)), current(liked = listOf(b, x)))
        val liked = preview.lists.single()
        assertEquals(TransferList.LIKED, liked.list)
        assertEquals(listOf(a, c), liked.newTitles)
        assertEquals(1, liked.alreadyHaveCount)
        assertEquals(listOf(x), liked.removedTitles)
    }

    @Test
    fun `a list that is empty in the file is not offered`() {
        val preview = ImportPreview.build(file(liked = listOf(a)), current())
        assertEquals(listOf(TransferList.LIKED), preview.lists.map { it.list })
    }

    @Test
    fun `new titles are found by id, not by name`() {
        val sameIdOtherName = title("tt1", "A (renamed)")
        val preview = ImportPreview.build(file(liked = listOf(sameIdOtherName)), current(liked = listOf(a)))
        assertTrue(preview.lists.single().newTitles.isEmpty())
    }

    @Test
    fun `a file with only titles the user already has is nothing new`() {
        val preview = ImportPreview.build(file(liked = listOf(a), later = listOf(b)), current(liked = listOf(a), later = listOf(b)))
        assertTrue(preview.nothingNew)
    }

    @Test
    fun `a title new in only one list is something new`() {
        val preview = ImportPreview.build(file(liked = listOf(a), later = listOf(b)), current(liked = listOf(a)))
        assertFalse(preview.nothingNew)
    }

    @Test
    fun `an empty file is reported as empty`() {
        assertTrue(ImportPreview.build(file(), current(liked = listOf(a))).isFileEmpty)
        assertFalse(ImportPreview.build(file(liked = listOf(a)), current()).isFileEmpty)
    }

    @Test
    fun `a title owned in another list still counts as new for this list`() {
        val preview = ImportPreview.build(file(later = listOf(a)), current(liked = listOf(a)))
        assertEquals(listOf(a), preview.lists.single().newTitles)
    }

    // --- start state ---

    @Test
    fun `every list starts switched on in merge mode with all new titles ticked`() {
        val session = typicalSession()
        assertTrue(session.isEnabled(TransferList.LIKED))
        assertEquals(ImportMode.MERGE, session.modeOf(TransferList.LIKED))
        assertTrue(session.isTicked(TransferList.LIKED, "tt1"))
        assertTrue(session.isTicked(TransferList.LIKED, "tt3"))
        assertEquals(2, session.addCount)
        assertEquals(0, session.removeCount)
        assertTrue(session.canConfirm)
    }

    @Test
    fun `a title the user already has is not a tickable row`() {
        assertFalse(typicalSession().isTicked(TransferList.LIKED, "tt2"))
    }

    // --- merge ticking ---

    @Test
    fun `unticking one title lowers the count`() {
        val session = typicalSession().toggleTitle(TransferList.LIKED, "tt1")
        assertFalse(session.isTicked(TransferList.LIKED, "tt1"))
        assertEquals(1, session.addCount)
    }

    @Test
    fun `select none leaves nothing to import and blocks confirm`() {
        val session = typicalSession().selectNone(TransferList.LIKED)
        assertEquals(0, session.addCount)
        assertFalse(session.canConfirm)
    }

    @Test
    fun `select all ticks everything again`() {
        val session = typicalSession().selectNone(TransferList.LIKED).selectAll(TransferList.LIKED)
        assertEquals(2, session.addCount)
    }

    @Test
    fun `ticking a title that is not new changes nothing`() {
        val session = typicalSession()
        assertEquals(session, session.toggleTitle(TransferList.LIKED, "tt2"))
        assertEquals(session, session.toggleTitle(TransferList.LIKED, "does-not-exist"))
    }

    @Test
    fun `ticks survive switching to replace and back`() {
        val session = typicalSession().toggleTitle(TransferList.LIKED, "tt1")
            .setMode(TransferList.LIKED, ImportMode.REPLACE).setMode(TransferList.LIKED, ImportMode.MERGE)
        assertFalse(session.isTicked(TransferList.LIKED, "tt1"))
        assertEquals(1, session.addCount)
    }

    // --- replace ---

    @Test
    fun `replace counts every added title and every removed title, ignoring ticks`() {
        val session = typicalSession().selectNone(TransferList.LIKED).setMode(TransferList.LIKED, ImportMode.REPLACE)
        assertEquals(2, session.addCount) // A and C
        assertEquals(1, session.removeCount) // X
        assertTrue(session.canConfirm)
    }

    @Test
    fun `replace with an identical list changes nothing and blocks confirm`() {
        val session = ImportSession.start(ImportPreview.build(file(liked = listOf(a, b)), current(liked = listOf(b, a))))
            .setMode(TransferList.LIKED, ImportMode.REPLACE)
        assertEquals(0, session.addCount)
        assertEquals(0, session.removeCount)
        assertFalse(session.canConfirm)
    }

    @Test
    fun `replace into an empty list only adds`() {
        val session = ImportSession.start(ImportPreview.build(file(liked = listOf(a, b)), current()))
            .setMode(TransferList.LIKED, ImportMode.REPLACE)
        assertEquals(2, session.addCount)
        assertEquals(0, session.removeCount)
    }

    // --- switches and two lists ---

    private fun twoListSession() = ImportSession.start(
        ImportPreview.build(file(liked = listOf(a, b), later = listOf(c, d, e)), current(later = listOf(x))),
    )

    @Test
    fun `counts add up over both lists`() {
        assertEquals(5, twoListSession().addCount)
    }

    @Test
    fun `a switched off list adds and removes nothing even in replace mode`() {
        val session = twoListSession().setMode(TransferList.WATCH_LATER, ImportMode.REPLACE)
            .setEnabled(TransferList.WATCH_LATER, false)
        assertEquals(2, session.addCount)
        assertEquals(0, session.removeCount)
    }

    @Test
    fun `each list keeps its own mode`() {
        val session = twoListSession().setMode(TransferList.WATCH_LATER, ImportMode.REPLACE)
        assertEquals(ImportMode.MERGE, session.modeOf(TransferList.LIKED))
        assertEquals(ImportMode.REPLACE, session.modeOf(TransferList.WATCH_LATER))
        assertEquals(1, session.removeCount)
    }

    @Test
    fun `with every list switched off confirm is blocked`() {
        val session = twoListSession().setEnabled(TransferList.LIKED, false).setEnabled(TransferList.WATCH_LATER, false)
        assertFalse(session.canConfirm)
        assertEquals(0, session.addCount)
    }

    // --- request handed to the importer ---

    @Test
    fun `the request contains only switched on lists with their mode and ticked ids`() {
        val session = twoListSession().toggleTitle(TransferList.LIKED, "tt1").setEnabled(TransferList.WATCH_LATER, false)
        val request = session.toRequest()
        assertEquals(setOf(TransferList.LIKED), request.actions.keys)
        val liked = request.actions.getValue(TransferList.LIKED)
        assertEquals(ImportMode.MERGE, liked.mode)
        assertEquals(setOf("tt2"), liked.tickedIds)
    }
}
