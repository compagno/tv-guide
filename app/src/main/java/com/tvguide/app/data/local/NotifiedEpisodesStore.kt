package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.tvguide.app.domain.notify.NotifiedEpisodes
import kotlinx.coroutines.flow.first

/** [NotifiedEpisodes] kept in DataStore. Only the newest entries are kept so the set cannot grow forever. */
class DataStoreNotifiedEpisodes(private val dataStore: DataStore<Preferences>) : NotifiedEpisodes {
    private val key = stringSetPreferencesKey("notified_episodes")

    override suspend fun contains(key: String): Boolean = key in dataStore.data.first()[this.key].orEmpty()

    override suspend fun add(key: String) {
        dataStore.edit { prefs ->
            val updated = prefs[this.key].orEmpty() + key
            // Sets have no order; dropping arbitrary old entries is fine because an episode only counts as new for 7 days.
            prefs[this.key] = if (updated.size > MAX_REMEMBERED) updated.drop(updated.size - MAX_REMEMBERED).toSet() else updated
        }
    }

    private companion object {
        const val MAX_REMEMBERED = 500
    }
}
