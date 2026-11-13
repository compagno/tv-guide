package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.episodes.EpisodeInfoResolver
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/** Works out what the home widget shows from saved data only (Room and DataStore, never the network). */
class WidgetItemsProvider(
    private val taste: TasteRepository,
    private val details: TitleDetailsStore,
    private val watched: WatchedEpisodes,
    private val clock: Clock,
) {
    /** A qualifying show with the date used for ordering. */
    private data class Candidate(val item: WidgetItem, val date: LocalDate)

    /** Liked shows with a NEW or UPCOMING episode, ordered and capped. */
    suspend fun load(): WidgetContent {
        val today = LocalDate.now(clock)
        val marks = watched.watched.first()
        val liked = taste.observe(TitleKind.TV, Taste.LIKED).first()
        val candidates = liked.mapNotNull { show -> candidateFor(show, today, marks[show.id]) }

        // Why the same order everywhere: NEW before UPCOMING; ties by name so the widget does not jump around.
        val newOnes = candidates.filter { it.item.kind == WidgetItemKind.NEW }
            .sortedWith(
                compareBy<Candidate> { it.item.watched } // a watched NEW episode goes last, like on the Liked page
                    .thenByDescending { it.date }
                    .then(BY_NAME),
            )
        val upcoming = candidates.filter { it.item.kind == WidgetItemKind.UPCOMING }
            .sortedWith(compareBy<Candidate> { it.date }.then(BY_NAME))

        val all = (newOnes + upcoming).map { it.item }
        return WidgetContent(all.take(WidgetContent.MAX_ITEMS), totalCount = all.size)
    }

    private suspend fun candidateFor(show: Title, today: LocalDate, mark: EpisodeRef?): Candidate? {
        val episodes = details.load(show.id)?.details?.episodes ?: return null
        val info = EpisodeInfoResolver.resolve(episodes, today)
        return newCandidate(show, info, mark) ?: upcomingCandidate(show, info)
    }

    private fun newCandidate(show: Title, info: EpisodeInfo, mark: EpisodeRef?): Candidate? {
        val episode = info.newEpisode ?: return null
        val airedOn = info.latestAiredDate ?: return null
        val item = WidgetItem(
            titleId = show.id, titleName = show.name, posterUrl = show.imageUrl, kind = WidgetItemKind.NEW,
            chip = NEW_CHIP, watched = WatchedEpisodes.isNewEpisodeWatched(episode, mark),
        )
        return Candidate(item, airedOn)
    }

    private fun upcomingCandidate(show: Title, info: EpisodeInfo): Candidate? {
        val next = info.upcoming ?: return null // an episode without a known date never gets here
        val item = WidgetItem(
            titleId = show.id, titleName = show.name, posterUrl = show.imageUrl, kind = WidgetItemKind.UPCOMING,
            chip = WidgetDateText.chip(next.date),
        )
        return Candidate(item, next.date)
    }

    private companion object {
        const val NEW_CHIP = "NEW"
        val BY_NAME = compareBy<Candidate>({ it.item.titleName.lowercase() }, { it.item.titleId })
    }
}
