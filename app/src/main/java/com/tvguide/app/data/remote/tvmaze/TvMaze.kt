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
import com.tvguide.app.domain.ranking.TopRanking
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Raw TVmaze calls returning JSON text.
 * [showsPage] page 0 is the first page we want to read, page 1 the next, and so on
 * (the real implementation decides which TVmaze pages these are).
 */
interface TvMazeApi {
    /** One page of shows as a JSON array; an empty array `[]` means there are no more pages. */
    suspend fun showsPage(page: Int): String

    /** `GET /shows/{id}/episodes` */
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
        )
    }

    /** Episodes without a number (specials) are skipped. */
    fun parseEpisodes(json: String): List<Episode> =
        LenientJson.parseArray(json).mapNotNull { element ->
            val episode = element as? JsonObject ?: return@mapNotNull null
            val season = episode["season"].asInt() ?: return@mapNotNull null
            val number = episode["number"].asInt() ?: return@mapNotNull null
            Episode(season, number, parseDate(episode["airdate"].asText()))
        }

    private fun parseDate(text: String?): LocalDate? = try {
        text?.let { LocalDate.parse(it) }
    } catch (notADate: DateTimeParseException) {
        null
    }
}

/**
 * Fetches [ScanRequest.TvService] requests from TVmaze: only shows of that service, in [TopRanking] order
 * (popularity, rating, newest), no duplicates. Nothing is filtered out here. Any other request type is a programming error.
 * Parsed pages are remembered while the app runs so six service requests read each page only once.
 */
class TvMazeCatalogSource(private val api: TvMazeApi) : CatalogSource {
    private val pageCache = mutableMapOf<Int, List<Title>>()

    override suspend fun fetch(request: ScanRequest): List<Title> {
        require(request is ScanRequest.TvService) { "TVmaze can only fetch TV requests, got $request" }
        val matching = allPages().filter { it.service == request.service }
        // Ended and unaired shows are kept (and saved) so search can find them; the Home screen hides them
        // from Top, Hero and Suggested (see HomeViewModel).
        return matching.distinctBy { it.id }.sortedWith(TopRanking.comparator)
    }

    private suspend fun allPages(): List<Title> = buildList {
        for (page in 0 until MAX_PAGES) {
            val titles = pageCache[page] ?: TvMazeParser.parseShows(api.showsPage(page)).also { pageCache[page] = it }
            if (titles.isEmpty()) break
            addAll(titles)
        }
    }

    private companion object {
        /** Safety limit so a misbehaving server cannot make us read forever (250 shows per page). */
        const val MAX_PAGES = 8
    }
}

/** Episode lists from TVmaze. */
class TvMazeEpisodeSource(private val api: TvMazeApi) : EpisodeSource {
    override suspend fun episodes(title: Title): List<Episode> {
        if (title.kind != TitleKind.TV) return emptyList()
        val showId = title.id.removePrefix("tv").toLongOrNull() ?: return emptyList()
        return TvMazeParser.parseEpisodes(api.episodes(showId))
    }
}
