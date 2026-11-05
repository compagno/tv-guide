package com.tvguide.app.domain.search

import com.tvguide.app.domain.language.EnglishOnlyRule
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** [matches] pass the English-only rule and the filters; [filteredOut] = English titles hidden only by the filters. */
data class OnlineSearchResult(val matches: List<Title>, val filteredOut: Int)

/**
 * One online search, step by step:
 * 1. Cinemeta and TVmaze are asked at the same time. If one fails and the other finds nothing the search fails
 *    (so the user can retry); if the other finds something we use it.
 * 2. Hits are merged by IMDb id (Cinemeta first, then TVmaze-only hits).
 * 3. The first [DETAILS_LIMIT] hits get their details from Cinemeta (genres, rating, country). Later hits stay as they are.
 * 4. The English-only rule is applied. Later hits therefore survive only when TVmaze confirmed English.
 * 5. The current filters are applied.
 */
class OnlineSearch(
    private val cinemeta: SearchCandidateSource,
    private val tvMaze: SearchCandidateSource,
    private val details: TitleDetailsSource,
    private val movieLanguages: MovieLanguageSource,
) {
    suspend fun search(query: String, kind: TitleKind, filters: Filters): OnlineSearchResult {
        val merged = askBothSources(query, kind)
        val enriched = addDetailsToFirstHits(kind, merged)
        val english = keepEnglish(kind, enriched)
        val matches = english.filter { filters.forKind(kind).matches(it) }
        return OnlineSearchResult(matches, filteredOut = english.size - matches.size)
    }

    // ---- 1 and 2: ask and merge --------------------------------------------------------------------

    private suspend fun askBothSources(query: String, kind: TitleKind): List<Title> = coroutineScope {
        val fromCinemeta = async { attempt { cinemeta.search(kind, query) } }
        val fromTvMaze = async { attempt { tvMaze.search(kind, query) } }
        val cinemetaResult = fromCinemeta.await()
        val tvMazeResult = fromTvMaze.await()

        val failure = cinemetaResult.exceptionOrNull() ?: tvMazeResult.exceptionOrNull()
        val hits = mergeById(cinemetaResult.getOrDefault(emptyList()), tvMazeResult.getOrDefault(emptyList()))
        if (failure != null && hits.isEmpty()) throw failure
        hits
    }

    /** Like runCatching, but a cancelled search is never turned into a result. */
    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        Result.failure(problem)
    }

    /** Cinemeta wins for name, poster and year; TVmaze adds service and language and fills gaps. */
    private fun mergeById(fromCinemeta: List<Title>, fromTvMaze: List<Title>): List<Title> {
        val tvMazeById = fromTvMaze.associateBy { it.id }
        val cinemetaIds = fromCinemeta.map { it.id }.toSet()
        val combined = fromCinemeta.map { hit -> tvMazeById[hit.id]?.let { combine(hit, it) } ?: hit }
        return (combined + fromTvMaze.filter { it.id !in cinemetaIds }).distinctBy { it.id }
    }

    private fun combine(cinemetaHit: Title, tvMazeHit: Title) = cinemetaHit.copy(
        service = tvMazeHit.service,
        language = tvMazeHit.language,
        genres = cinemetaHit.genres.ifEmpty { tvMazeHit.genres },
        imageUrl = cinemetaHit.imageUrl ?: tvMazeHit.imageUrl,
        year = cinemetaHit.year ?: tvMazeHit.year,
        rating = cinemetaHit.rating ?: tvMazeHit.rating,
        premiered = cinemetaHit.premiered ?: tvMazeHit.premiered,
        isEnded = cinemetaHit.isEnded || tvMazeHit.isEnded,
    )

    // ---- 3: details ----------------------------------------------------------------------------------

    private suspend fun addDetailsToFirstHits(kind: TitleKind, hits: List<Title>): List<Title> = coroutineScope {
        val first = hits.take(DETAILS_LIMIT).map { hit -> async { addDetails(kind, hit) } }.awaitAll()
        first + hits.drop(DETAILS_LIMIT)
    }

    /** A failing details call only costs this title its extra information. */
    private suspend fun addDetails(kind: TitleKind, hit: Title): Title {
        val found = attempt { details.details(kind, hit.id) }.getOrNull() ?: return hit
        return hit.copy(
            genres = found.genres.ifEmpty { hit.genres },
            rating = found.rating ?: hit.rating,
            country = found.country ?: hit.country,
            imageUrl = hit.imageUrl ?: found.imageUrl,
            year = hit.year ?: found.year,
            premiered = found.premiered ?: hit.premiered,
            isEnded = found.isEnded || hit.isEnded,
        )
    }

    // ---- 4: English only -----------------------------------------------------------------------------

    private suspend fun keepEnglish(kind: TitleKind, titles: List<Title>): List<Title> = when (kind) {
        TitleKind.TV -> titles.filter { EnglishOnlyRule.keepSeries(it.language, it.country) }
        TitleKind.MOVIE -> {
            val languages = movieLanguagesOrEmpty(titles.map { it.id })
            titles.filter { EnglishOnlyRule.keepMovie(languages[it.id], it.country) }
        }
    }

    /** If Wikidata cannot be reached the country rule decides (owner decision). */
    private suspend fun movieLanguagesOrEmpty(imdbIds: List<String>): Map<String, Set<String>> {
        if (imdbIds.isEmpty()) return emptyMap()
        return attempt { movieLanguages.originalLanguages(imdbIds) }.getOrDefault(emptyMap())
    }

    private companion object {
        /** Only this many hits get a (slower) details call. */
        const val DETAILS_LIMIT = 10
    }
}
