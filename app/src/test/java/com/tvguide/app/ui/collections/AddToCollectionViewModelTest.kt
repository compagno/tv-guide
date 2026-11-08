package com.tvguide.app.ui.collections

import app.cash.turbine.test
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * The "Add to collection" button and sheet of the title detail screen: one tick row per collection, newest created
 * first, every tap applies at once (no Done needed), and a title can sit in several collections.
 */
class AddToCollectionViewModelTest {
    private val clock = MutableClock(Instant.parse("2026-11-07T10:00:00Z"))
    private val repository = CollectionRepository(InMemoryCollectionStore(), clock)
    private val viewModel = AddToCollectionViewModel(repository)

    private val andor = title("tt1", "Andor")

    private suspend fun make(name: String, vararg titles: Title): Long {
        val id = (repository.create(name) as CollectionResult.Saved).collection.id
        repository.addTitles(id, titles.toList())
        clock.advance(Duration.ofSeconds(1))
        return id
    }

    private suspend fun state() = viewModel.stateFor(andor).first()

    @Test
    fun `with no collections the label invites to add and the sheet has no rows`() = runTest {
        val state = state()
        assertEquals("Add to collection", state.buttonLabel)
        assertFalse(state.isInAny)
        assertTrue(state.rows.isEmpty())
    }

    @Test
    fun `rows are newest created first and tell which ones hold the title`() = runTest {
        make("Old", andor)
        make("New")
        val rows = state().rows
        assertEquals(listOf("New", "Old"), rows.map { it.collection.name })
        assertEquals(listOf(false, true), rows.map { it.containsTitle })
    }

    @Test
    fun `the label names one collection and counts several`() = runTest {
        make("Sunday night", andor)
        assertEquals("In Sunday night", state().buttonLabel)
        make("Road trip", andor)
        assertEquals("In 2 collections", state().buttonLabel)
        assertTrue(state().isInAny)
    }

    @Test
    fun `tapping a row adds the title at once and says so`() = runTest {
        val id = make("Sunday night")
        val message = viewModel.toggle(id, andor)
        assertEquals("Added to \"Sunday night\"", message)
        assertEquals("In Sunday night", state().buttonLabel)
    }

    @Test
    fun `tapping a ticked row removes the title again`() = runTest {
        val id = make("Sunday night", andor)
        val message = viewModel.toggle(id, andor)
        assertEquals("Removed from \"Sunday night\"", message)
        assertEquals("Add to collection", state().buttonLabel)
    }

    @Test
    fun `a title can be in several collections at the same time`() = runTest {
        val a = make("A")
        val b = make("B")
        viewModel.toggle(a, andor)
        viewModel.toggle(b, andor)
        assertEquals(listOf(true, true), state().rows.map { it.containsTitle })
    }

    @Test
    fun `the state follows changes while the sheet is open`() = runTest {
        val id = make("A")
        viewModel.stateFor(andor).test {
            assertEquals("Add to collection", awaitItem().buttonLabel)
            viewModel.toggle(id, andor)
            assertEquals("In A", awaitItem().buttonLabel)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `New collection creates it with the title inside and says so`() = runTest {
        val result = viewModel.createWithTitle("Spy nights", andor)
        assertTrue(result is CollectionResult.Saved)
        assertEquals("In Spy nights", state().buttonLabel)
    }

    @Test
    fun `New collection with a duplicate name is rejected and adds the title nowhere`() = runTest {
        make("Spy nights")
        val result = viewModel.createWithTitle("spy NIGHTS", andor)
        assertEquals(CollectionResult.Rejected(NameProblem.DUPLICATE), result)
        assertEquals("Add to collection", state().buttonLabel)
    }

    @Test
    fun `toggling in a collection that was deleted meanwhile changes nothing`() = runTest {
        val id = make("A")
        repository.delete(id)
        assertEquals(null, viewModel.toggle(id, andor))
        assertTrue(repository.observeAll().first().isEmpty())
    }
}
