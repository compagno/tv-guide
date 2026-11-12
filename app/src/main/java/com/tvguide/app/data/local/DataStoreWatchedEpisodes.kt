package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.model.EpisodeRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [WatchedEpisodes] in DataStore (one small value, so no database migration is needed). Each entry is
 * "season|number|titleId"; the title id goes last because it is the only part that could contain a separator.
 */
class DataStoreWatchedEpisodes(private val dataStore: DataStore<Preferences>) : WatchedEpisodes {
    private val key = stringSetPreferencesKey("watched_episodes")

    override val watched: Flow<Map<String, EpisodeRef>> = dataStore.data.map { prefs -> parse(prefs[key].orEmpty()) }

    override suspend fun mark(titleId: String, episode: EpisodeRef) {
        dataStore.edit { prefs ->
            prefs[key] = prefs[key].orEmpty().filterNot { entryTitleId(it) == titleId }.toSet() + encode(titleId, episode)
        }
    }

    override suspend fun unmark(titleId: String) {
        dataStore.edit { prefs ->
            prefs[key] = prefs[key].orEmpty().filterNot { entryTitleId(it) == titleId }.toSet()
        }
    }

    private fun encode(titleId: String, episode: EpisodeRef) = "${episode.season}$SEPARATOR${episode.number}$SEPARATOR$titleId"

    private fun entryTitleId(entry: String): String? = entry.split(SEPARATOR, limit = PARTS).getOrNull(PARTS - 1)

    private fun parse(entries: Set<String>): Map<String, EpisodeRef> = entries.mapNotNull { entry ->
        val parts = entry.split(SEPARATOR, limit = PARTS)
        val season = parts.getOrNull(0)?.toIntOrNull()
        val number = parts.getOrNull(1)?.toIntOrNull()
        if (parts.size == PARTS && season != null && number != null) parts[2] to EpisodeRef(season, number) else null
    }.toMap()

    private companion object {
        const val SEPARATOR = "|"
        const val PARTS = 3
    }
}
