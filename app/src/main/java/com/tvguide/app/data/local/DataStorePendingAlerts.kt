package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.notify.NewEpisodeAlert
import com.tvguide.app.domain.notify.PendingAlerts
import kotlinx.coroutines.flow.first

/**
 * [PendingAlerts] in DataStore. Only what the notification needs is kept: show id, show name, season and episode.
 * One string, one line per alert: "season|number|id|name". The name goes last because it is the part that could contain
 * the separator (a line break in a name is replaced by a space).
 */
class DataStorePendingAlerts(private val dataStore: DataStore<Preferences>) : PendingAlerts {
    private val key = stringPreferencesKey("pending_alerts")

    override suspend fun add(alerts: List<NewEpisodeAlert>) {
        dataStore.edit { prefs ->
            val held = parse(prefs[key].orEmpty()).toMutableList()
            alerts.filter { new -> held.none { sameEpisode(it, new) } }.forEach { held += it }
            prefs[key] = encode(held)
        }
    }

    override suspend fun all(): List<NewEpisodeAlert> = parse(dataStore.data.first()[key].orEmpty())

    override suspend fun remove(alerts: List<NewEpisodeAlert>) {
        dataStore.edit { prefs ->
            prefs[key] = encode(parse(prefs[key].orEmpty()).filter { held -> alerts.none { sameEpisode(held, it) } })
        }
    }

    private fun sameEpisode(a: NewEpisodeAlert, b: NewEpisodeAlert) = a.title.id == b.title.id && a.episode == b.episode

    private fun encode(alerts: List<NewEpisodeAlert>): String = alerts.joinToString(LINE) {
        listOf(it.episode.season, it.episode.number, it.title.id, it.title.name.replace(LINE, " ")).joinToString(SEPARATOR)
    }

    private fun parse(text: String): List<NewEpisodeAlert> = text.split(LINE).mapNotNull { line ->
        val parts = line.split(SEPARATOR, limit = PARTS)
        val season = parts.getOrNull(0)?.toIntOrNull()
        val number = parts.getOrNull(1)?.toIntOrNull()
        if (parts.size == PARTS && season != null && number != null) {
            // Alerts are only ever made for TV shows; the other Title fields are not needed to show a notification.
            val title = Title(parts[2], TitleKind.TV, parts[3], null, emptyList(), null, null, null)
            NewEpisodeAlert(title, EpisodeRef(season, number))
        } else {
            null
        }
    }

    private companion object {
        const val SEPARATOR = "|"
        const val LINE = "\n"
        const val PARTS = 4
    }
}
