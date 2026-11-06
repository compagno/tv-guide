package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRemote
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.detail.TvCastSource
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.service.TvMazeLookupApi
import kotlinx.coroutines.CancellationException

/**
 * Detail data from the free sources: Cinemeta /meta for every title; for TV shows also the streaming service
 * (TVmaze lookup), the episode list and the cast with photos (TVmaze; Cinemeta cast names if TVmaze has none).
 * At most [TitleDetails.MAX_CAST] cast members. The trailer is the YouTube link from Cinemeta.
 * Network problems are thrown, so a saved copy is never replaced by a poorer one (except the cast, which falls back).
 */
class RemoteTitleDetails(
    private val cinemeta: CinemetaSearchApi,
    private val serviceLookup: TvMazeLookupApi,
    private val episodes: EpisodeSource,
    private val casts: TvCastSource,
) : TitleDetailsRemote {
    override suspend fun fetch(ref: TitleRef): TitleDetails? {
        val json = cinemeta.meta(ref.kind, ref.id) ?: return null
        val fromCinemeta = CinemetaParser.parseDetails(json, ref.kind) ?: return null
        val details = if (ref.kind == TitleKind.TV) addTvMazeData(fromCinemeta) else fromCinemeta
        return details.copy(cast = details.cast.take(TitleDetails.MAX_CAST))
    }

    private suspend fun addTvMazeData(details: TitleDetails): TitleDetails {
        val service = serviceLookup.serviceByImdb(details.title.id)
        val allEpisodes = episodes.episodes(details.title)
        val tvMazeCast = castOrEmpty(details.title)
        return details.copy(
            title = details.title.copy(service = service),
            episodes = allEpisodes,
            cast = tvMazeCast.ifEmpty { details.cast },
        )
    }

    /** Cast is a nice extra: if TVmaze fails here, the Cinemeta names are used instead of failing the whole screen. */
    private suspend fun castOrEmpty(title: Title): List<CastMember> = try {
        casts.cast(title)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        emptyList()
    }
}
