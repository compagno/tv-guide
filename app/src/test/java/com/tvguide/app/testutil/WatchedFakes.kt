package com.tvguide.app.testutil

import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.model.EpisodeRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [WatchedEpisodes]. Like the real store it keeps ONE episode per title: marking another episode of the
 * same title replaces the first one (see DataStoreWatchedEpisodesTest for the real behaviour).
 */
class InMemoryWatchedEpisodes(initial: Map<String, EpisodeRef> = emptyMap()) : WatchedEpisodes {
    private val state = MutableStateFlow(initial)
    override val watched: Flow<Map<String, EpisodeRef>> = state
    val current: Map<String, EpisodeRef> get() = state.value

    override suspend fun mark(titleId: String, episode: EpisodeRef) {
        state.value = state.value + (titleId to episode)
    }

    override suspend fun unmark(titleId: String) {
        state.value = state.value - titleId
    }
}
