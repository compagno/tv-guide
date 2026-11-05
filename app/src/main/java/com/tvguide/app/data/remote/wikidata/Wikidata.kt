package com.tvguide.app.data.remote.wikidata

import com.tvguide.app.data.remote.CatalogParseException
import com.tvguide.app.data.remote.LenientJson
import com.tvguide.app.data.remote.asObject
import com.tvguide.app.data.remote.asText
import com.tvguide.app.domain.search.MovieLanguageSource
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

/** Raw Wikidata call: runs a SPARQL query and returns the JSON result text. */
interface WikidataApi {
    suspend fun sparql(query: String): String
}

/** Builds the SPARQL text that asks for the original languages of a batch of IMDb ids. */
object WikidataQuery {
    /** Only ids of this shape go into the query text, so a strange id can never change the query. */
    private val imdbIdShape = Regex("tt\\d+")

    fun build(imdbIds: List<String>): String {
        val values = imdbIds.filter { imdbIdShape.matches(it) }.joinToString(" ") { "\"$it\"" }
        // P345 = IMDb id, P364 = original language of work. OPTIONAL keeps movies that have no language statement.
        return "SELECT ?imdb ?langLabel WHERE { VALUES ?imdb { $values } ?item wdt:P345 ?imdb . " +
            "OPTIONAL { ?item wdt:P364 ?lang . } " +
            "SERVICE wikibase:label { bd:serviceParam wikibase:language \"en\". } }"
    }
}

/** Reads the SPARQL JSON result. */
object WikidataParser {
    /** Language labels per IMDb id. An id with an entry but no language maps to an empty set. */
    fun parseLanguages(json: String): Map<String, Set<String>> {
        val bindings = LenientJson.parseObject(json)["results"].asObject()?.get("bindings") as? JsonArray
            ?: throw CatalogParseException("Not a SPARQL result")
        val languages = mutableMapOf<String, MutableSet<String>>()
        for (binding in bindings.mapNotNull { it as? JsonObject }) {
            val imdbId = binding["imdb"].asObject()?.get("value").asText() ?: continue
            val set = languages.getOrPut(imdbId) { mutableSetOf() }
            binding["langLabel"].asObject()?.get("value").asText()?.let { set += it }
        }
        return languages
    }
}

/** Asks Wikidata in batches of [BATCH_SIZE] ids (one question per batch) and merges the answers. */
class WikidataLanguageSource(private val api: WikidataApi) : MovieLanguageSource {
    override suspend fun originalLanguages(imdbIds: List<String>): Map<String, Set<String>> {
        val merged = mutableMapOf<String, Set<String>>()
        for (batch in imdbIds.distinct().chunked(BATCH_SIZE)) {
            merged += WikidataParser.parseLanguages(api.sparql(WikidataQuery.build(batch)))
        }
        return merged
    }

    companion object {
        const val BATCH_SIZE = 100
    }
}

/** Retrofit description: `GET sparql?query=..&format=json`. Wikidata asks for a descriptive Accept header. */
interface WikidataService {
    @GET("sparql")
    @Headers("Accept: application/sparql-results+json")
    suspend fun sparql(@Query("query") query: String, @Query("format") format: String): String
}

/** [WikidataApi] over Retrofit. */
class RetrofitWikidataApi(private val service: WikidataService) : WikidataApi {
    override suspend fun sparql(query: String): String = service.sparql(query, "json")
}
