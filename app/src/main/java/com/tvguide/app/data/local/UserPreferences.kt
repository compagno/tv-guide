package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What is remembered between app launches: the current section and the filter selection. An older app version also
 * stored "my_list_mode"; that value is simply ignored.
 */
data class UserPreferences(
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
)

/** Persistence of [UserPreferences]. */
interface UserPreferencesStore {
    val preferences: Flow<UserPreferences>
    suspend fun setKind(kind: TitleKind)
    suspend fun setFilters(filters: Filters)
}

/** DataStore-backed implementation. Unknown stored values are ignored instead of crashing. */
class DataStoreUserPreferencesStore(private val dataStore: DataStore<Preferences>) : UserPreferencesStore {
    private val kindKey = stringPreferencesKey("section_kind")
    private val servicesKey = stringSetPreferencesKey("filter_services")
    private val genresKey = stringSetPreferencesKey("filter_genres")
    private val showDislikedKey = booleanPreferencesKey("filter_show_disliked")

    override val preferences: Flow<UserPreferences> = dataStore.data.map { stored ->
        UserPreferences(
            kind = TitleKind.entries.firstOrNull { it.name == stored[kindKey] } ?: TitleKind.TV,
            filters = Filters(
                services = stored[servicesKey].orEmpty().mapNotNull { name -> Service.entries.firstOrNull { it.name == name } }.toSet(),
                genres = stored[genresKey].orEmpty(),
                showDisliked = stored[showDislikedKey] ?: false,
            ),
        )
    }

    override suspend fun setKind(kind: TitleKind) {
        dataStore.edit { it[kindKey] = kind.name }
    }

    override suspend fun setFilters(filters: Filters) {
        dataStore.edit {
            it[servicesKey] = filters.services.map { service -> service.name }.toSet()
            it[genresKey] = filters.genres
            it[showDislikedKey] = filters.showDisliked
        }
    }
}
