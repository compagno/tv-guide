package com.tvguide.app.data.remote.tvmaze

import com.tvguide.app.data.remote.LenientJson
import com.tvguide.app.data.remote.asDouble
import com.tvguide.app.data.remote.asInt
import com.tvguide.app.data.remote.asLong
import com.tvguide.app.data.remote.asObject
import com.tvguide.app.data.remote.asText
import com.tvguide.app.data.remote.asTextList
import com.tvguide.app.data.remote.leadingYear
import com.tvguide.app.data.remote.serviceFromChannelName
import com.tvguide.app.data.remote.toHttps
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.cast.Credit
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.cast.TvCredits
import com.tvguide.app.domain.cast.TvCreditsSource
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.detail.TvCastSource
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Raw TVmaze episode call: `GET /shows/{id}/episodes`. */
interface TvMazeApi {
    suspend fun episodes(showId: Long): String
}

/** Reads TVmaze JSON leniently: one broken entry never loses the others. */
object TvMazeParser {
    /** @throws com.tvguide.app.data.remote.CatalogParseException if [json] is not a JSON array at all. */
    fun parseShows(json: String): List<Title> =
        LenientJson.parseArray(json).mapNotNull { (it as? JsonObject)?.let(::parseShow) }

    private fun parseShow(show: JsonObject): Title? {
        val id = show["id"].asLong() ?: return null
        val name = show["name"].asText() ?: return null
        val channel = show["network"].asObject()?.get("name").asText()
        val webChannel = show["webChannel"].asObject()?.get("name").asText()
        return Title(
            id = "tv$id",
            kind = TitleKind.TV,
            name = name,
            service = serviceFromChannelName(channel) ?: serviceFromChannelName(webChannel),
            genres = show["genres"].asTextList(),
            imageUrl = show["image"].asObject()?.get("medium").asText()?.toHttps(),
            year = show["premiered"].asText().leadingYear(),
            rating = show["rating"].asObject()?.get("average").asDouble(),
            popularity = show["weight"].asInt(),
            premiered = show["premiered"].asText()?.takeIf { it.leadingYear() != null },
            isEnded = show["status"].asText().equals("Ended", ignoreCase = true),
            runtimeMinutes = runtimeOf(show),
        )
    }

    /** Average episode length: TVmaze's `averageRuntime`, else `runtime`; null when missing or not positive. */
    private fun runtimeOf(show: JsonObject): Int? =
        (show["averageRuntime"].asInt() ?: show["runtime"].asInt())?.takeIf { it > 0 }

    /**
     * `/search/shows` hits. The title id is the IMDb id so hits can be merged with Cinemeta;
     * shows without an IMDb id are skipped. Language and service are filled in when TVmaze knows them.
     */
    fun parseSearch(json: String): List<Title> =
        LenientJson.parseArray(json).mapNotNull { hit -> hit.asObject()?.get("show").asObject()?.let(::parseSearchHit) }

    private fun parseSearchHit(show: JsonObject): Title? {
        val imdbId = show["externals"].asObject()?.get("imdb").asText() ?: return null
        val name = show["name"].asText() ?: return null
        return Title(
            id = imdbId,
            kind = TitleKind.TV,
            name = name,
            service = serviceOf(show),
            genres = show["genres"].asTextList(),
            imageUrl = show["image"].asObject()?.get("medium").asText()?.toHttps(),
            year = show["premiered"].asText().leadingYear(),
            rating = show["rating"].asObject()?.get("average").asDouble(),
            premiered = show["premiered"].asText()?.takeIf { it.leadingYear() != null },
            isEnded = show["status"].asText().equals("Ended", ignoreCase = true),
            language = show["language"].asText(),
            runtimeMinutes = runtimeOf(show),
        )
    }

    /** The service of one show answer (`/lookup/shows`); null when the channel is not one of ours. */
    fun parseService(json: String): Service? = serviceOf(LenientJson.parseObject(json))

    /** The TVmaze id of one show answer; null when missing. */
    fun parseShowId(json: String): Long? = LenientJson.parseObject(json)["id"].asLong()

    private fun serviceOf(show: JsonObject): Service? {
        val channel = show["network"].asObject()?.get("name").asText()
        val webChannel = show["webChannel"].asObject()?.get("name").asText()
        return serviceFromChannelName(channel) ?: serviceFromChannelName(webChannel)
    }

    /**
     * `/shows/{id}/cast`: person name, character name and photo (medium, else original). Blank values become null;
     * entries without a person name are skipped.
     */
    fun parseCast(json: String): List<CastMember> =
        LenientJson.parseArray(json).mapNotNull { element ->
            val entry = element as? JsonObject ?: return@mapNotNull null
            val person = entry["person"].asObject() ?: return@mapNotNull null
            val name = person["name"].asText()?.trim()?.ifEmpty { null } ?: return@mapNotNull null
            val image = person["image"].asObject()
            val photo = (image?.get("medium").asText() ?: image?.get("original").asText())?.toHttps()
            CastMember(
                name = name,
                character = entry["character"].asObject()?.get("name").asText()?.trim()?.ifEmpty { null },
                photoUrl = photo,
                tvMazeId = person["id"].asLong(),
            )
        }

    /**
     * `/people/{id}/castcredits?embed[]=show&embed[]=character`: one [Credit] per show. Shows without an IMDb id are
     * skipped (the detail screen needs it). A show listed twice (several characters) becomes one credit with the roles
     * joined by ", ". Language and country are kept for the English-only rule.
     */
    fun parseCastCredits(json: String): List<Credit> {
        val credits = LinkedHashMap<String, Credit>()
        for (element in LenientJson.parseArray(json)) {
            val credit = (element as? JsonObject)?.let(::parseCastCredit) ?: continue
            val earlier = credits[credit.title.id]
            credits[credit.title.id] = if (earlier == null) credit else earlier.copy(role = joinRoles(earlier.role, credit.role))
        }
        return credits.values.toList()
    }

    private fun joinRoles(first: String?, second: String?): String? =
        listOfNotNull(first, second).distinct().joinToString(", ").ifEmpty { null }

    private fun parseCastCredit(entry: JsonObject): Credit? {
        val embedded = entry["_embedded"].asObject() ?: return null
        val show = embedded["show"].asObject() ?: return null
        val imdbId = show["externals"].asObject()?.get("imdb").asText() ?: return null
        val name = show["name"].asText() ?: return null
        val country = show["network"].asObject()?.get("country").asObject()?.get("name").asText()
            ?: show["webChannel"].asObject()?.get("country").asObject()?.get("name").asText()
        val character = embedded["character"].asObject()?.get("name").asText()
            ?: entry["_links"].asObject()?.get("character").asObject()?.get("name").asText()
        val title = Title(
            id = imdbId,
            kind = TitleKind.TV,
            name = name,
            service = serviceOf(show),
            genres = show["genres"].asTextList(),
            imageUrl = show["image"].asObject()?.get("medium").asText()?.toHttps(),
            year = show["premiered"].asText().leadingYear(),
            rating = show["rating"].asObject()?.get("average").asDouble(),
            premiered = show["premiered"].asText()?.takeIf { it.leadingYear() != null },
            isEnded = show["status"].asText().equals("Ended", ignoreCase = true),
            country = country,
            language = show["language"].asText(),
        )
        return Credit(title, character?.trim()?.ifEmpty { null })
    }

    /** `/search/people` hits (id, name, photo). Entries without an id or name are skipped. */
    fun parsePeopleSearch(json: String): List<PersonHit> =
        LenientJson.parseArray(json).mapNotNull { hit ->
            val person = hit.asObject()?.get("person").asObject() ?: return@mapNotNull null
            val id = person["id"].asLong() ?: return@mapNotNull null
            val name = person["name"].asText()?.trim()?.ifEmpty { null } ?: return@mapNotNull null
            PersonHit(id, name, person["image"].asObject()?.get("medium").asText()?.toHttps())
        }

    /** Episodes without a number (specials) are skipped. */
    fun parseEpisodes(json: String): List<Episode> =
        LenientJson.parseArray(json).mapNotNull { element ->
            val episode = element as? JsonObject ?: return@mapNotNull null
            val season = episode["season"].asInt() ?: return@mapNotNull null
            val number = episode["number"].asInt() ?: return@mapNotNull null
            Episode(season, number, parseDate(episode["airdate"].asText()), episode["name"].asText()?.trim()?.ifEmpty { null })
        }

    private fun parseDate(text: String?): LocalDate? = try {
        text?.let { LocalDate.parse(it) }
    } catch (notADate: DateTimeParseException) {
        null
    }
}

/** Finds the TVmaze show id behind an IMDb id (`/lookup/shows?imdb=`); null when TVmaze does not know the show. */
interface TvMazeShowIdLookup {
    suspend fun showIdByImdb(imdbId: String): Long?
}

/**
 * Episode lists from TVmaze. Titles are identified by IMDb id, so the TVmaze show id is found first
 * (the lookup answer is remembered by `TvMazeRemote`, so asking again costs no request).
 */
class TvMazeEpisodeSource(private val api: TvMazeApi, private val lookup: TvMazeShowIdLookup) : EpisodeSource {
    override suspend fun episodes(title: Title): List<Episode> {
        if (title.kind != TitleKind.TV || !title.id.startsWith("tt")) return emptyList()
        val showId = lookup.showIdByImdb(title.id) ?: return emptyList()
        return TvMazeParser.parseEpisodes(api.episodes(showId))
    }
}

/** Raw TVmaze cast call (`/shows/{id}/cast`). */
interface TvMazeCastApi {
    suspend fun cast(showId: Long): String
}

/** Cast from TVmaze, found by IMDb id like [TvMazeEpisodeSource]. Movies and unknown shows give an empty list. */
class TvMazeCastSource(private val api: TvMazeCastApi, private val lookup: TvMazeShowIdLookup) : TvCastSource {
    override suspend fun cast(title: Title): List<CastMember> {
        if (title.kind != TitleKind.TV || !title.id.startsWith("tt")) return emptyList()
        val showId = lookup.showIdByImdb(title.id) ?: return emptyList()
        return TvMazeParser.parseCast(api.cast(showId))
    }
}

/** One `/search/people` hit. */
data class PersonHit(val id: Long, val name: String, val photoUrl: String?)

/** Raw TVmaze people calls. */
interface TvMazePeopleApi {
    suspend fun castCredits(personId: Long): String
    suspend fun searchPeople(name: String): String
}

/**
 * TV credits from TVmaze. With a TVmaze id the credits are fetched directly. Without one the person is searched by
 * name (at most [MAX_NAME_CANDIDATES] exact name matches) and accepted only when their credits contain the title the
 * owner came from, so a different person with the same name is never shown. A movie origin cannot confirm anyone.
 */
class TvMazeCreditsSource(private val api: TvMazePeopleApi) : TvCreditsSource {
    override suspend fun tvCredits(person: PersonRef, origin: TitleRef): TvCredits {
        person.tvMazeId?.let { id -> return TvCredits(TvMazeParser.parseCastCredits(api.castCredits(id)), found = true, tvMazeId = id) }
        // A movie cannot confirm a person on TVmaze, so searching would only produce an unverifiable guess.
        if (origin.kind != TitleKind.TV) return NOT_FOUND
        val wanted = person.name.trim()
        val candidates = TvMazeParser.parsePeopleSearch(api.searchPeople(wanted))
            .filter { it.name.equals(wanted, ignoreCase = true) }
            .take(MAX_NAME_CANDIDATES)
        for (candidate in candidates) {
            val credits = TvMazeParser.parseCastCredits(api.castCredits(candidate.id))
            if (credits.any { it.title.id == origin.id }) return TvCredits(credits, found = true, tvMazeId = candidate.id)
        }
        return NOT_FOUND
    }

    companion object {
        const val MAX_NAME_CANDIDATES = 3
        private val NOT_FOUND = TvCredits(emptyList(), found = false, tvMazeId = null)
    }
}
