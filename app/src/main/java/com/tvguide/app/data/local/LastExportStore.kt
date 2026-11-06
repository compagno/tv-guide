package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.tvguide.app.domain.exchange.LastExport
import com.tvguide.app.domain.exchange.LastExportStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** [LastExportStore] in DataStore. A half-stored value (only the time or only the count) counts as no export. */
class DataStoreLastExportStore(private val dataStore: DataStore<Preferences>) : LastExportStore {
    private val atKey = longPreferencesKey("last_export_at")
    private val countKey = intPreferencesKey("last_export_count")

    override val lastExport: Flow<LastExport?> = dataStore.data.map { stored ->
        val at = stored[atKey]
        val count = stored[countKey]
        if (at == null || count == null) null else LastExport(Instant.ofEpochMilli(at), count)
    }

    override suspend fun record(export: LastExport) {
        dataStore.edit {
            it[atKey] = export.at.toEpochMilli()
            it[countKey] = export.titleCount
        }
    }
}
