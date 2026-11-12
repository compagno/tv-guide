package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaCatalogApi
import com.tvguide.app.data.remote.tvmaze.TvMazeApi
import com.tvguide.app.data.remote.tvmaze.TvMazeCastApi
import com.tvguide.app.data.remote.tvmaze.TvMazePeopleApi
import com.tvguide.app.data.remote.tvmaze.TvMazeShowIdLookup
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.SearchCandidateSource
import com.tvguide.app.domain.search.TitleDetailsSource
import com.tvguide.app.domain.service.TvMazeLookupApi
import com.tvguide.app.data.remote.cinemeta.CinemetaParser
import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** Retrofit description of the TVmaze calls we use. Answers are raw JSON text, parsed by [TvMazeParser]. */
interface TvMazeService {
    @GET("shows/{id}/episodes")
    suspend fun episodes(@Path("id") showId: Long): String

    @GET("shows/{id}/cast")
    suspend fun cast(@Path("id") showId: Long): String

    @GET("people/{id}/castcredits?embed[]=show&embed[]=character")
    suspend fun castCredits(@Path("id") personId: Long): String

    @GET("search/people")
    suspend fun searchPeople(@Query("q") query: String): String

    @GET("search/shows")
    suspend fun search(@Query("q") query: String): String

    @GET("lookup/shows")
    suspend fun lookup(@Query("imdb") imdbId: String): String
}

/**
 * Retrofit description of the Cinemeta calls we use. [extra] is the optional part after "top", already escaped,
 * e.g. "/genre=Comedy&skip=50" or "/search=the%20bear" (it contains characters Retrofit must not escape again).
 */
interface CinemetaService {
    @GET("catalog/{type}/top{extra}.json")
    suspend fun top(@Path("type") type: String, @Path(value = "extra", encoded = true) extra: String): String

    @GET("meta/{type}/{id}.json")
    suspend fun meta(@Path("type") type: String, @Path("id") imdbId: String): String
}

/** Cinemeta names its sections "series" and "movie". */
private fun TitleKind.cinemetaType(): String = if (this == TitleKind.TV) "series" else "movie"

/** Percent-encodes a path value; a space becomes %20 (URLEncoder alone would write +). */
private fun escapeForPath(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

/** Cinemeta over Retrofit: catalog (top, genre, skip), search and meta. */
class CinemetaRemote(private val service: CinemetaService) : CinemetaCatalogApi, CinemetaSearchApi {
    override suspend fun top(kind: TitleKind, genre: String?, skip: Int): String {
        val options = listOfNotNull(
            genre?.let { "genre=${escapeForPath(it)}" },
            if (skip > 0) "skip=$skip" else null,
        )
        val extra = if (options.isEmpty()) "" else "/" + options.joinToString("&")
        return service.top(kind.cinemetaType(), extra)
    }

    override suspend fun search(kind: TitleKind, query: String): String =
        service.top(kind.cinemetaType(), "/search=${escapeForPath(query)}")

    override suspend fun meta(kind: TitleKind, imdbId: String): String? = try {
        service.meta(kind.cinemetaType(), imdbId)
    } catch (notFound: HttpException) {
        if (notFound.code() == 404) null else throw notFound
    }
}

/**
 * TVmaze over Retrofit: episodes, search and lookup by IMDb id. The lookup answers null on 404
 * (TVmaze does not know the show).
 */
class TvMazeRemote(private val service: TvMazeService) : TvMazeApi, TvMazeSearchApi, TvMazeLookupApi, TvMazeShowIdLookup, TvMazeCastApi, TvMazePeopleApi {
    override suspend fun castCredits(personId: Long): String = service.castCredits(personId)

    override suspend fun searchPeople(name: String): String = service.searchPeople(name)

    override suspend fun cast(showId: Long): String = service.cast(showId)

    override suspend fun episodes(showId: Long): String = service.episodes(showId)

    override suspend fun searchShows(query: String): String = service.search(query)

    override suspend fun serviceByImdb(imdbId: String): Service? = lookupJson(imdbId)?.let { TvMazeParser.parseService(it) }

    override suspend fun showIdByImdb(imdbId: String): Long? = lookupJson(imdbId)?.let { TvMazeParser.parseShowId(it) }

    /**
     * `/lookup/shows` answers by IMDb id. The service, the show id and the cast all start from this one answer, and
     * TVmaze allows few calls per second, so every answer is remembered while the app runs, "not found" (null) too.
     * A failure (network, server error) is NOT remembered, so the next try asks again.
     */
    private suspend fun lookupJson(imdbId: String): String? {
        lookups[imdbId]?.let { return it.json }
        val json = try {
            service.lookup(imdbId)
        } catch (notFound: HttpException) {
            if (notFound.code() == 404) null else throw notFound
        }
        lookups[imdbId] = RememberedLookup(json)
        return json
    }

    /** A remembered answer; [json] is null when TVmaze does not know the show (a map cannot hold null values). */
    private class RememberedLookup(val json: String?)

    private val lookups = ConcurrentHashMap<String, RememberedLookup>()
}

/** Raw Cinemeta search and meta calls. [meta] is null when Cinemeta answers 404. */
interface CinemetaSearchApi {
    suspend fun search(kind: TitleKind, query: String): String
    suspend fun meta(kind: TitleKind, imdbId: String): String?
}

/** Raw TVmaze search call. */
interface TvMazeSearchApi {
    suspend fun searchShows(query: String): String
}

/** Cinemeta search hits of one section as candidates. */
class CinemetaSearchSource(private val api: CinemetaSearchApi) : SearchCandidateSource {
    override suspend fun search(kind: TitleKind, query: String): List<Title> =
        CinemetaParser.parseSearchResults(api.search(kind, query), kind)
}

/** TVmaze search hits as candidates (TV only; movies give an empty list without a call). */
class TvMazeSearchSource(private val api: TvMazeSearchApi) : SearchCandidateSource {
    override suspend fun search(kind: TitleKind, query: String): List<Title> =
        if (kind == TitleKind.TV) TvMazeParser.parseSearch(api.searchShows(query)) else emptyList()
}

/** Cinemeta /meta as details; null when Cinemeta has none. */
class CinemetaDetailsSource(private val api: CinemetaSearchApi) : TitleDetailsSource {
    override suspend fun details(kind: TitleKind, imdbId: String): Title? =
        api.meta(kind, imdbId)?.let { CinemetaParser.parseMeta(it, kind) }
}

/**
 * Adds a User-Agent to every request: a normal browser-like one ([defaultAgent], Cinemeta answers 403 to unusual
 * agents such as the Python default), or a special one for hosts listed in [agentByHost]
 * (Wikidata asks clients to identify themselves descriptively).
 */
class UserAgentInterceptor(
    private val defaultAgent: String,
    private val agentByHost: Map<String, String> = emptyMap(),
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val agent = agentByHost[request.url.host] ?: defaultAgent
        return chain.proceed(request.newBuilder().header("User-Agent", agent).build())
    }
}

/**
 * TVmaze allows about 20 calls per 10 seconds and answers 429 when we are too fast.
 * On 429 we wait a moment and try once more.
 */
class RetryOnRateLimitInterceptor(private val waitMillis: Long = 1_500) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val first = chain.proceed(chain.request())
        if (first.code != 429) return first
        first.close()
        Thread.sleep(waitMillis)
        return chain.proceed(chain.request())
    }
}
