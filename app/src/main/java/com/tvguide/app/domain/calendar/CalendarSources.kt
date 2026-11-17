package com.tvguide.app.domain.calendar

import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.TitleScanner
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import kotlinx.coroutines.flow.first

/** Gives the calendar the saved titles of one section. */
interface CalendarSourceReader {
    suspend fun load(kind: TitleKind): List<CalendarSource>
}

/**
 * Reads SAVED data only: Liked titles, the saved scan titles, and the saved episodes of each show. It never scans and never
 * uses the network, so the calendar is as fresh as the last scan and the last time a show's details were saved.
 */
class SavedCalendarSources(
    private val taste: TasteRepository,
    private val scanner: TitleScanner,
    private val details: TitleDetailsStore,
) : CalendarSourceReader {
    override suspend fun load(kind: TitleKind): List<CalendarSource> {
        val liked = taste.observe(kind, Taste.LIKED).first()
        val likedIds = liked.map { it.id }.toSet()
        val others = scanner.savedTitles(kind).filter { it.id !in likedIds }.distinctBy { it.id }
        return liked.map { CalendarSource(it, isLiked = true, episodes = episodesOf(it.id, kind)) } +
            others.map { CalendarSource(it, isLiked = false, episodes = episodesOf(it.id, kind)) }
    }

    private suspend fun episodesOf(id: String, kind: TitleKind) =
        if (kind == TitleKind.TV) details.load(id)?.details?.episodes.orEmpty() else emptyList()
}
