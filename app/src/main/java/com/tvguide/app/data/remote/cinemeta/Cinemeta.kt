package com.tvguide.app.data.remote.cinemeta

import com.tvguide.app.data.remote.LenientJson
import com.tvguide.app.data.remote.asDouble
import com.tvguide.app.data.remote.asObject
import com.tvguide.app.data.remote.asText
import com.tvguide.app.data.remote.asTextList
import com.tvguide.app.data.remote.leadingYear
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.CatalogPageSource
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.TopPage
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Raw Cinemeta catalog call: `/catalog/<type>/top[/genre=<g>][&skip=<n>].json`. */
interface CinemetaCatalogApi {
    suspend fun top(kind: TitleKind, genre: String?, skip: Int): String
}

/** A parsed catalog page: the usable titles and how many entries the server really sent. */
data class CatalogPage(val titles: List<Title>, val rawEntryCount: Int)

/** Reads Cinemeta JSON leniently: one odd entry never loses the others. */
object CinemetaParser {
    /** Titles of a catalog or search answer. @throws com.tvguide.app.data.remote.CatalogParseException if [json] is not a JSON object. */
    fun parseCatalog(json: String, kind: TitleKind): List<Title> = parseCatalogPage(json, kind).titles

    /** Same as [parseCatalog] but also tells how many entries the server sent (0 means the end of the list). */
    fun parseCatalogPage(json: String, kind: TitleKind): CatalogPage {
        val metas = LenientJson.parseObject(json)["metas"] as? JsonArray ?: return CatalogPage(emptyList(), 0)
        return CatalogPage(metas.mapNotNull { (it as? JsonObject)?.let { meta -> parseMeta(meta, kind) } }, metas.size)
    }

    /** `/catalog/<type>/top/search=<q>.json` hits: only id, name, poster and year are known, genres usually not. */
    fun parseSearchResults(json: String, kind: TitleKind): List<Title> = parseCatalog(json, kind)

    /** `/meta/<type>/<imdbId>.json`; null when the answer has no usable meta. */
    fun parseMeta(json: String, kind: TitleKind): Title? {
        val meta = LenientJson.parseObject(json)["meta"].asObject() ?: return null
        return parseMeta(meta, kind)
    }

    /**
     * `/meta/<type>/<imdbId>.json` as detail data: the title plus overview ("description"), runtime in minutes
     * ("49 min", "2h 28min"), cast names ("cast" list) and the first YouTube trailer ("trailers" with type "Trailer").
     * Blank or unreadable values become null. Episodes are not part of Cinemeta data.
     */
    fun parseDetails(json: String, kind: TitleKind): TitleDetails? {
        val meta = LenientJson.parseObject(json)["meta"].asObject() ?: return null
        val title = parseMeta(meta, kind) ?: return null
        return TitleDetails(
            title = title,
            overview = meta["description"].asText()?.trim()?.ifEmpty { null },
            runtimeMinutes = parseRuntimeMinutes(meta["runtime"].asText()),
            cast = meta["cast"].asTextList().map { it.trim() }.filter { it.isNotEmpty() }.map { CastMember(it, null, null) },
            trailerUrl = firstTrailerUrl(meta["trailers"]),
        )
    }

    /** "49 min" -> 49, "2h 28min" -> 148, "1h" -> 60; anything else (empty, "N/A") -> null. */
    private fun parseRuntimeMinutes(text: String?): Int? {
        val match = RUNTIME_PATTERN.matchEntire(text.orEmpty().trim()) ?: return null
        val hours = match.groupValues[1].toIntOrNull()
        val minutes = match.groupValues[2].toIntOrNull()
        if (hours == null && minutes == null) return null
        return (hours ?: 0) * MINUTES_PER_HOUR + (minutes ?: 0)
    }

    /**
     * The first entry of type "Trailer" whose source looks like a YouTube id (letters, digits, "_" and "-", 6 to 15
     * characters) becomes a watch link. Clips and odd values are skipped, so a strange answer can never inject a link.
     */
    private fun firstTrailerUrl(trailers: kotlinx.serialization.json.JsonElement?): String? {
        val youtubeId = (trailers as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.filter { it["type"].asText() == "Trailer" }
            ?.mapNotNull { it["source"].asText() }
            ?.firstOrNull { YOUTUBE_ID_PATTERN.matches(it) }
        return youtubeId?.let { "https://www.youtube.com/watch?v=$it" }
    }

    private val YOUTUBE_ID_PATTERN = Regex("[A-Za-z0-9_-]{6,15}")
    private val RUNTIME_PATTERN = Regex("""(?:(\d+)\s*h)?\s*(?:(\d+)\s*m(?:in)?)?""")
    private const val MINUTES_PER_HOUR = 60

    private fun parseMeta(meta: JsonObject, kind: TitleKind): Title? {
        val id = meta["imdb_id"].asText() ?: meta["id"].asText() ?: return null
        val name = meta["name"].asText() ?: return null
        val released = meta["released"].asText()?.take(DATE_LENGTH)?.takeIf { it.leadingYear() != null }
        val releaseInfo = meta["releaseInfo"].asText() ?: meta["year"].asText()
        return Title(
            id = id,
            kind = kind,
            name = name,
            service = null, // Cinemeta does not say where a title streams
            genres = meta["genres"].asTextList().ifEmpty { meta["genre"].asTextList() },
            imageUrl = meta["poster"].asText(),
            year = releaseInfo.leadingYear(),
            rating = meta["imdbRating"].asText()?.toDoubleOrNull() ?: meta["imdbRating"].asDouble(),
            // Movies keep it too: the list pages rank recent releases by it.
            premiered = released,
            isEnded = kind == TitleKind.TV && meta["status"].asText().equals("Ended", ignoreCase = true),
            country = meta["country"].asText(),
            runtimeMinutes = parseRuntimeMinutes(meta["runtime"].asText()),
        )
    }

    /** "2022-02-18T00:00:00.000Z" -> "2022-02-18". */
    private const val DATE_LENGTH = 10
}

/**
 * Fetches [ScanRequest.Top]: up to [MAX_PAGES] pages of [PAGE_SIZE] from Cinemeta's "top" catalog, in Cinemeta's order.
 * Only an EMPTY page (raw entry count 0) ends the list: Cinemeta sends short pages (45-49 entries) mid-catalog and the
 * catalog continues after them. The raw count is used, not the parsed one, so unparseable entries never end paging.
 */
class CinemetaTopSource(private val api: CinemetaCatalogApi) : CatalogSource, CatalogPageSource {
    override suspend fun fetch(request: ScanRequest): List<Title> {
        require(request is ScanRequest.Top) { "Cinemeta top source can only fetch Top requests, got $request" }
        val titles = mutableListOf<Title>()
        for (pageNumber in 0 until MAX_PAGES) {
            val page = CinemetaParser.parseCatalogPage(api.top(request.kind, request.genre, pageNumber * PAGE_SIZE), request.kind)
            titles += page.titles
            if (page.rawEntryCount == 0) break
        }
        return titles.distinctBy { it.id }
    }

    /** ONE numbered page (0 = first), used by lazy loading. Only an empty raw page is the last one (short pages happen mid-catalog). */
    override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
        val parsed = CinemetaParser.parseCatalogPage(api.top(request.kind, request.genre, page * PAGE_SIZE), request.kind)
        return TopPage(parsed.titles, isLast = parsed.rawEntryCount == 0)
    }

    companion object {
        const val PAGE_SIZE = 50
        const val MAX_PAGES = 3
    }
}
