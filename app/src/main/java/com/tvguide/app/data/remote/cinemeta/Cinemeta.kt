package com.tvguide.app.data.remote.cinemeta

import com.tvguide.app.data.remote.LenientJson
import com.tvguide.app.data.remote.asDouble
import com.tvguide.app.data.remote.asText
import com.tvguide.app.data.remote.asTextList
import com.tvguide.app.data.remote.leadingYear
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Raw Cinemeta call returning JSON text. */
interface CinemetaApi {
    /** `GET /catalog/movie/top.json` or, with a genre, `/catalog/movie/top/genre=<genre>.json`. */
    suspend fun topMovies(genre: String?): String
}

/** Reads Cinemeta JSON leniently. */
object CinemetaParser {
    /** @throws com.tvguide.app.data.remote.CatalogParseException if [json] is not a JSON object at all. */
    fun parseMovies(json: String): List<Title> {
        val metas = LenientJson.parseObject(json)["metas"] as? JsonArray ?: return emptyList()
        return metas.mapNotNull { (it as? JsonObject)?.let(::parseMovie) }
    }

    private fun parseMovie(meta: JsonObject): Title? {
        val id = meta["id"].asText() ?: return null
        val name = meta["name"].asText() ?: return null
        return Title(
            id = id,
            kind = TitleKind.MOVIE,
            name = name,
            service = null, // Cinemeta does not say where a movie streams
            genres = meta["genres"].asTextList(),
            imageUrl = meta["poster"].asText(),
            year = meta["releaseInfo"].asText().leadingYear(),
            rating = meta["imdbRating"].asText()?.toDoubleOrNull() ?: meta["imdbRating"].asDouble(),
        )
    }
}

/** Fetches [ScanRequest.MovieTop] and [ScanRequest.MovieGenre] requests from Cinemeta (keeps its order). */
class CinemetaCatalogSource(private val api: CinemetaApi) : CatalogSource {
    override suspend fun fetch(request: ScanRequest): List<Title> {
        val genre = when (request) {
            ScanRequest.MovieTop -> null
            is ScanRequest.MovieGenre -> request.genre
            is ScanRequest.TvService -> throw IllegalArgumentException("Cinemeta can only fetch movie requests, got $request")
        }
        return CinemetaParser.parseMovies(api.topMovies(genre))
    }
}
