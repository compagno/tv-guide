package com.tvguide.app.data.local.db

import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

// Saved detail copies keep their episode and cast lists as JSON text in one column each: the lists are only
// ever read and written as a whole, so a separate table would add complexity for no benefit.

private fun String?.toJson(): JsonPrimitive = if (this == null) JsonNull else JsonPrimitive(this)

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun List<Episode>.toEpisodesJson(): String = JsonArray(
    map { episode ->
        JsonObject(
            mapOf(
                "season" to JsonPrimitive(episode.season),
                "number" to JsonPrimitive(episode.number),
                "airdate" to episode.airdate?.toString().toJson(),
                "name" to episode.name.toJson(),
            ),
        )
    },
).toString()

internal fun String.toEpisodes(): List<Episode> = parseObjects().mapNotNull { entry ->
    val season = (entry["season"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
    val number = (entry["number"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
    Episode(season, number, entry.text("airdate")?.toLocalDateOrNull(), entry.text("name"))
}

internal fun List<CastMember>.toCastJson(): String = JsonArray(
    map { person ->
        JsonObject(
            mapOf(
                "name" to JsonPrimitive(person.name),
                "character" to person.character.toJson(),
                "photoUrl" to person.photoUrl.toJson(),
            ),
        )
    },
).toString()

internal fun String.toCast(): List<CastMember> = parseObjects().mapNotNull { entry ->
    val name = entry.text("name") ?: return@mapNotNull null
    CastMember(name, entry.text("character"), entry.text("photoUrl"))
}

/** A damaged column gives an empty list instead of a crash: the next refresh writes it again. */
private fun String.parseObjects(): List<JsonObject> = try {
    (Json.parseToJsonElement(this) as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
} catch (problem: IllegalArgumentException) {
    emptyList()
}

private fun String.toLocalDateOrNull(): LocalDate? = try {
    LocalDate.parse(this)
} catch (notADate: DateTimeParseException) {
    null
}

private fun kindOf(name: String): TitleKind = TitleKind.entries.firstOrNull { it.name == name } ?: TitleKind.TV

internal fun Title.toWatchLaterEntity(addedAtMillis: Long) = WatchLaterTitleEntity(
    id = id, kind = kind.name, name = name, service = service?.name, genres = genres.joinGenres(),
    imageUrl = imageUrl, year = year, rating = rating, popularity = popularity, premiered = premiered,
    isEnded = isEnded, addedAtMillis = addedAtMillis,
)

internal fun WatchLaterTitleEntity.toTitle() = Title(
    id = id, kind = kindOf(kind), name = name, service = serviceFromName(service), genres = genres.splitGenres(),
    imageUrl = imageUrl, year = year, rating = rating, popularity = popularity, premiered = premiered, isEnded = isEnded,
)

internal fun SavedTitleDetails.toEntity() = TitleDetailsEntity(
    id = details.title.id, kind = details.title.kind.name, name = details.title.name,
    service = details.title.service?.name, genres = details.title.genres.joinGenres(),
    imageUrl = details.title.imageUrl, year = details.title.year, rating = details.title.rating,
    premiered = details.title.premiered, isEnded = details.title.isEnded, overview = details.overview,
    runtimeMinutes = details.runtimeMinutes, episodesJson = details.episodes.toEpisodesJson(),
    castJson = details.cast.toCastJson(), trailerUrl = details.trailerUrl, savedAtMillis = savedAt.toEpochMilli(),
)

internal fun TitleDetailsEntity.toSavedDetails() = SavedTitleDetails(
    details = TitleDetails(
        title = Title(
            id = id, kind = kindOf(kind), name = name, service = serviceFromName(service), genres = genres.splitGenres(),
            imageUrl = imageUrl, year = year, rating = rating, premiered = premiered, isEnded = isEnded,
        ),
        overview = overview, runtimeMinutes = runtimeMinutes, episodes = episodesJson.toEpisodes(),
        cast = castJson.toCast(), trailerUrl = trailerUrl,
    ),
    savedAt = Instant.ofEpochMilli(savedAtMillis),
)
