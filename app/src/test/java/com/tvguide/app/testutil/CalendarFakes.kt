package com.tvguide.app.testutil

import com.tvguide.app.domain.calendar.CalendarSource
import com.tvguide.app.domain.calendar.CalendarSourceReader
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import java.time.LocalDate

/** A show that has [dates] as episode air dates (season 1, numbered from 1 unless [firstNumber] says otherwise). */
fun episodesOn(vararg dates: LocalDate, season: Int = 1, firstNumber: Int = 1): List<Episode> =
    dates.mapIndexed { index, date -> Episode(season, firstNumber + index, date) }

/** A movie with its release date in the `premiered` field (how Cinemeta titles carry it). */
fun movie(id: String, name: String = id, releasedOn: String? = null, genres: List<String> = emptyList()): Title =
    title(id, name, kind = TitleKind.MOVIE, genres = genres, premiered = releasedOn)

/** Calendar source reader that returns what the test gives it per section. [gate] can hold the answer back. */
class FakeCalendarSourceReader(
    private val sources: Map<TitleKind, List<CalendarSource>> = emptyMap(),
    private val gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null,
) : CalendarSourceReader {
    val asked = mutableListOf<TitleKind>()
    override suspend fun load(kind: TitleKind): List<CalendarSource> {
        asked += kind
        gate?.await()
        return sources[kind].orEmpty()
    }
}
