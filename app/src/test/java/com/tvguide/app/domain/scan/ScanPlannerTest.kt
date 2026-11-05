package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Both sections now read Cinemeta "top" lists. The filters decide how much is fetched: never more than the user can see.
 * The service filter is NOT part of the fetch plan: it is applied afterwards by looking up services per title.
 */
class ScanPlannerTest {
    @Test
    fun `tv without filters fetches one top list`() {
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, null)), ScanPlanner.plan(TitleKind.TV, Filters.NONE))
    }

    @Test
    fun `movies without filters fetch one top list`() {
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.MOVIE, null)), ScanPlanner.plan(TitleKind.MOVIE, Filters.NONE))
    }

    @Test
    fun `tv with genres fetches one list per genre and no general list`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(genres = setOf("Drama", "Comedy")))
        assertEquals(
            setOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, "Drama"), ScanRequest.Top(TitleKind.TV, "Comedy")),
            plan.toSet(),
        )
        assertEquals("no duplicate requests", 2, plan.size)
    }

    @Test
    fun `movies with genres fetch one list per genre and no general list`() {
        val plan = ScanPlanner.plan(TitleKind.MOVIE, Filters(genres = setOf("Horror", "Action")))
        assertEquals(
            setOf<ScanRequest>(ScanRequest.Top(TitleKind.MOVIE, "Horror"), ScanRequest.Top(TitleKind.MOVIE, "Action")),
            plan.toSet(),
        )
        assertEquals(2, plan.size)
    }

    @Test
    fun `tv service filter does not change the fetch`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(services = setOf(Service.NETFLIX, Service.HULU)))
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, null)), plan)
    }

    @Test
    fun `tv service filter combined with a genre fetches only that genre`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(services = setOf(Service.NETFLIX), genres = setOf("Drama")))
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, "Drama")), plan)
    }

    @Test
    fun `movie with only a service filter fetches the general list`() {
        val plan = ScanPlanner.plan(TitleKind.MOVIE, Filters(services = setOf(Service.NETFLIX)))
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.MOVIE, null)), plan)
    }

    @Test
    fun `an empty genre text is not special, it is planned like any other genre`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(genres = setOf("")))
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.TV, "")), plan)
    }

    @Test
    fun `movie plan ignores services but still uses genres`() {
        val plan = ScanPlanner.plan(
            TitleKind.MOVIE,
            Filters(services = setOf(Service.NETFLIX), genres = setOf("Horror")),
        )
        assertEquals(listOf<ScanRequest>(ScanRequest.Top(TitleKind.MOVIE, "Horror")), plan)
    }
}
