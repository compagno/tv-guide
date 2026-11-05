package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** The filters decide how much is fetched: never more than the user can see. */
class ScanPlannerTest {
    /** Written out on purpose: the six services the design offers. Adding a service must update this test. */
    private val allSixTvRequests: List<ScanRequest> = listOf(
        ScanRequest.TvService(Service.NETFLIX),
        ScanRequest.TvService(Service.HBO),
        ScanRequest.TvService(Service.APPLE_TV_PLUS),
        ScanRequest.TvService(Service.PRIME_VIDEO),
        ScanRequest.TvService(Service.DISNEY_PLUS),
        ScanRequest.TvService(Service.HULU),
    )

    @Test
    fun `tv without filters fetches every service once`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters.NONE)
        assertEquals(allSixTvRequests.toSet(), plan.toSet())
        assertEquals("no duplicate requests", 6, plan.size)
    }

    @Test
    fun `tv with selected services fetches only those`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(services = setOf(Service.NETFLIX, Service.HULU)))
        assertEquals(
            setOf(ScanRequest.TvService(Service.NETFLIX), ScanRequest.TvService(Service.HULU)),
            plan.toSet(),
        )
        assertEquals(2, plan.size)
    }

    @Test
    fun `tv genre filter does not narrow the fetch because TVmaze cannot filter by genre`() {
        val plan = ScanPlanner.plan(TitleKind.TV, Filters(genres = setOf("Drama")))
        assertEquals(allSixTvRequests.toSet(), plan.toSet())
        assertEquals(6, plan.size)
    }

    @Test
    fun `movies without filters fetch one top list`() {
        assertEquals(listOf(ScanRequest.MovieTop), ScanPlanner.plan(TitleKind.MOVIE, Filters.NONE))
    }

    @Test
    fun `movies with genres fetch one list per genre and no general list`() {
        val plan = ScanPlanner.plan(TitleKind.MOVIE, Filters(genres = setOf("Horror", "Action")))
        assertEquals(
            setOf(ScanRequest.MovieGenre("Horror"), ScanRequest.MovieGenre("Action")),
            plan.toSet(),
        )
        assertEquals(2, plan.size)
    }

    @Test
    fun `movie service filter cannot be fetched so the general list is used`() {
        val plan = ScanPlanner.plan(TitleKind.MOVIE, Filters(services = setOf(Service.NETFLIX)))
        assertEquals(listOf(ScanRequest.MovieTop), plan)
    }

    @Test
    fun `movie plan ignores services but still uses genres`() {
        val plan = ScanPlanner.plan(
            TitleKind.MOVIE,
            Filters(services = setOf(Service.NETFLIX), genres = setOf("Horror")),
        )
        assertEquals(listOf<ScanRequest>(ScanRequest.MovieGenre("Horror")), plan)
    }
}
