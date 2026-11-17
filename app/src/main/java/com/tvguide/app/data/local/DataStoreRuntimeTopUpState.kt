package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.tvguide.app.domain.watchlist.RuntimeTopUpState
import kotlinx.coroutines.flow.first

/** [RuntimeTopUpState] kept in DataStore under `runtime_topup_done`. */
class DataStoreRuntimeTopUpState(private val dataStore: DataStore<Preferences>) : RuntimeTopUpState {
    private val key = booleanPreferencesKey("runtime_topup_done")

    override suspend fun isDone(): Boolean = dataStore.data.first()[key] ?: false

    override suspend fun markDone() {
        dataStore.edit { it[key] = true }
    }
}
