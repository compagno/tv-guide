package com.tvguide.app.data.remote.wikidata

import com.tvguide.app.data.remote.CatalogParseException
import com.tvguide.app.data.remote.LenientJson
import com.tvguide.app.data.remote.asObject
import com.tvguide.app.data.remote.asText
import com.tvguide.app.data.remote.leadingYear
import com.tvguide.app.domain.cast.Credit
import com.tvguide.app.domain.cast.MovieCreditsSource
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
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

/** Raw Wikidata entity search (`wbsearchentities`) on www.wikidata.org: finds people by name. */
interface WikidataSearchApi {
    suspend fun searchPeople(name: String): String
}

/** One work (film or series) with a cast statement of a Wikidata person. */
data class WikidataWork(
    val personId: String,
    val imdbId: String,
    val name: String?,
    val year: Int?,
    val languages: Set<String>,
    val countries: Set<String>,
    val isFilm: Boolean,
)

/** The SPARQL text for the works of some Wikidata people. */
object WikidataCreditsQuery {
    /** Only ids of this shape go into the query text, so a strange id can never change the query. */
    private val personIdShape = Regex("Q\\d+")

    /** The query for the works (with IMDb id) of the given people; ids that are not `Q<digits>` are dropped. */
    fun build(personIds: List<String>): String {
        val values = personIds.filter { personIdShape.matches(it) }.joinToString(" ") { "wd:$it" }
        // P161 = cast member, P345 = IMDb id, P577 = publication date, P364 = original language, P495 = country of origin,
        // P31 / P279* of Q11424 = a film. One row per work: dates, languages and countries are folded together.
        return "SELECT ?person ?imdb (SAMPLE(?filmLabel) AS ?name) (MIN(?date) AS ?released) " +
            "(GROUP_CONCAT(DISTINCT ?langLabel; separator=\"|\") AS ?languages) " +
            "(GROUP_CONCAT(DISTINCT ?countryLabel; separator=\"|\") AS ?countries) (MAX(?isFilmFlag) AS ?isFilm) " +
            "WHERE { VALUES ?person { $values } ?person wdt:P31 wd:Q5 . ?film wdt:P161 ?person ; wdt:P345 ?imdb . " +
            "OPTIONAL { ?film wdt:P577 ?date } OPTIONAL { ?film wdt:P364 ?lang } OPTIONAL { ?film wdt:P495 ?country } " +
            "BIND(EXISTS { ?film wdt:P31/wdt:P279* wd:Q11424 } AS ?isFilmFlag) " +
            "SERVICE wikibase:label { bd:serviceParam wikibase:language \"en\". " +
            "?film rdfs:label ?filmLabel . ?lang rdfs:label ?langLabel . ?country rdfs:label ?countryLabel . } } " +
            "GROUP BY ?person ?imdb"
    }
}

/** Reads the Wikidata answers used for movie credits. */
object WikidataCreditsParser {
    /** Ids of the entries whose English label equals [name] (ignoring case and spaces); other matches are dropped. */
    fun parsePersonIds(json: String, name: String): List<String> {
        val entries = LenientJson.parseObject(json)["search"] as? JsonArray ?: return emptyList()
        return entries.mapNotNull { entry ->
            val item = entry as? JsonObject ?: return@mapNotNull null
            val label = item["label"].asText() ?: return@mapNotNull null
            item["id"].asText()?.takeIf { label.trim().equals(name.trim(), ignoreCase = true) }
        }
    }

    /** One [WikidataWork] per SPARQL row; rows without an IMDb id or person are skipped. */
    fun parseWorks(json: String): List<WikidataWork> {
        val bindings = LenientJson.parseObject(json)["results"].asObject()?.get("bindings") as? JsonArray
            ?: throw CatalogParseException("Not a SPARQL result")
        return bindings.mapNotNull { (it as? JsonObject)?.let(::parseWork) }
    }

    private fun parseWork(row: JsonObject): WikidataWork? {
        val personId = row.value("person")?.substringAfterLast('/') ?: return null
        val imdbId = row.value("imdb") ?: return null
        return WikidataWork(
            personId = personId,
            imdbId = imdbId,
            // Wikidata answers the item id (Q123) when a film has no English label: that is not a name.
            name = row.value("name")?.takeUnless { placeholderLabel.matches(it) },
            year = row.value("released").leadingYear(),
            languages = row.value("languages").splitList(),
            countries = row.value("countries").splitList(),
            isFilm = row.value("isFilm") == "true",
        )
    }

    private val placeholderLabel = Regex("Q\\d+")

    private fun JsonObject.value(key: String): String? = this[key].asObject()?.get("value").asText()

    private fun String?.splitList(): Set<String> = this?.split("|")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
}

/**
 * Movie credits from Wikidata. People are found by exact name, then their films (cast member statements with an IMDb id)
 * are listed. A name can belong to several people, so one person is chosen: the one whose works include the title the
 * owner came from, or (when TVmaze already confirmed the person) the only one with works. Otherwise nothing is shown.
 * Posters come from Cinemeta's picture host by IMDb id.
 */
class WikidataMovieCreditsSource(
    private val search: WikidataSearchApi,
    private val sparql: WikidataApi,
) : MovieCreditsSource {
    companion object {
        /** At most this many same-name people go into the film query. */
        const val MAX_CANDIDATES = 10

        /** Cinemeta's picture host: a poster by IMDb id, no extra request needed. */
        private const val POSTER_URL = "https://images.metahub.space/poster/medium/%s/img"
    }

    override suspend fun movieCredits(person: PersonRef, origin: TitleRef, tvMazeConfirmed: Boolean): List<Credit> {
        val candidates = WikidataCreditsParser.parsePersonIds(search.searchPeople(person.name), person.name).take(MAX_CANDIDATES)
        if (candidates.isEmpty()) return emptyList()
        val worksByPerson = WikidataCreditsParser.parseWorks(sparql.sparql(WikidataCreditsQuery.build(candidates))).groupBy { it.personId }
        val chosen = choosePerson(worksByPerson, origin, tvMazeConfirmed) ?: return emptyList()
        return chosen.filter { it.isFilm && it.name != null }.distinctBy { it.imdbId }.map(::toCredit)
    }

    /** The one person whose works include [origin]; failing that, the only person with works when TVmaze vouches for them. */
    private fun choosePerson(worksByPerson: Map<String, List<WikidataWork>>, origin: TitleRef, tvMazeConfirmed: Boolean): List<WikidataWork>? {
        val onOrigin = worksByPerson.values.filter { works -> works.any { it.imdbId == origin.id } }
        if (onOrigin.size == 1) return onOrigin.single()
        if (onOrigin.isEmpty() && tvMazeConfirmed && worksByPerson.size == 1) return worksByPerson.values.single()
        return null
    }

    private fun toCredit(work: WikidataWork) = Credit(
        title = Title(
            id = work.imdbId,
            kind = TitleKind.MOVIE,
            name = checkNotNull(work.name) { "works without a name are filtered out before" },
            service = null,
            genres = emptyList(),
            imageUrl = POSTER_URL.format(work.imdbId),
            year = work.year,
            rating = null,
            // Comma separated, the form the English-only rule reads.
            country = work.countries.joinToString(", ").ifEmpty { null },
        ),
        role = null,
        originalLanguages = work.languages,
    )
}

/** Retrofit description: `GET w/api.php?action=wbsearchentities` on www.wikidata.org. */
interface WikidataSearchService {
    @GET("w/api.php?action=wbsearchentities&language=en&type=item&format=json&limit=20")
    suspend fun search(@Query("search") name: String): String
}

/** [WikidataSearchApi] over Retrofit. */
class RetrofitWikidataSearchApi(private val service: WikidataSearchService) : WikidataSearchApi {
    override suspend fun searchPeople(name: String): String = service.search(name)
}
