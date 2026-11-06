package com.tvguide.app.data.remote

import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TvCastSource
import com.tvguide.app.domain.detail.TitleDetailsRemote
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.service.TvMazeLookupApi

/**
 * Detail data from the free sources: Cinemeta /meta for every title; for TV shows also the streaming service
 * (TVmaze lookup), the episode list and the cast with photos (TVmaze; Cinemeta cast names if TVmaze has none).
 * At most 12 cast members. The trailer is the YouTube link from Cinemeta. Any network problem is thrown, so a saved copy is never
 * replaced by a poorer one. STUB: written test-first.
 */
class RemoteTitleDetails(
    private val cinemeta: CinemetaSearchApi,
    private val serviceLookup: TvMazeLookupApi,
    private val episodes: EpisodeSource,
    private val casts: TvCastSource,
) : TitleDetailsRemote {
    override suspend fun fetch(ref: TitleRef): TitleDetails? = TODO("Title detail feature")
}
