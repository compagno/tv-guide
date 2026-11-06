package com.tvguide.app.domain.scan

import com.tvguide.app.domain.language.EnglishOnlyRule
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.search.MovieLanguageSource
import com.tvguide.app.domain.service.ServiceResolver
import kotlinx.coroutines.CancellationException

/** Fills in the streaming service of TV titles (only used while a service filter is active). */
interface ServiceEnricher {
    suspend fun withServices(titles: List<Title>): List<Title>
}

/** [ServiceEnricher] that asks the [ServiceResolver]; titles whose lookup failed keep the service they had. */
class ResolverServiceEnricher(private val resolver: ServiceResolver) : ServiceEnricher {
    override suspend fun withServices(titles: List<Title>): List<Title> {
        val services = resolver.resolve(titles.map { it.id })
        return titles.map { title -> if (title.id in services) title.copy(service = services[title.id]) else title }
    }
}

/**
 * Applies the owner's English-only rule to a fetched catalog:
 * TV by Cinemeta country (the catalog has no language), movies by Wikidata languages (one batched question).
 * If Wikidata cannot be reached, movies fall back to the country rule.
 */
class EnglishOnlyCatalogSource(
    private val inner: CatalogSource,
    private val movieLanguages: MovieLanguageSource,
) : CatalogSource {
    override suspend fun fetch(request: ScanRequest): List<Title> {
        val titles = inner.fetch(request)
        if (titles.isEmpty()) return titles
        return when (titles.first().kind) {
            TitleKind.TV -> titles.filter { EnglishOnlyRule.keepSeries(it.language, it.country) }
            TitleKind.MOVIE -> {
                val languages = languagesOrEmpty(titles.map { it.id })
                titles.filter { EnglishOnlyRule.keepMovie(languages[it.id], it.country) }
            }
        }
    }

    private suspend fun languagesOrEmpty(imdbIds: List<String>): Map<String, Set<String>> =
        movieLanguagesOrEmpty(movieLanguages, imdbIds)
}

/** Same English-only rule as [EnglishOnlyCatalogSource], for ONE page. The "last page" flag is kept as it came. */
class EnglishOnlyPageSource(
    private val inner: CatalogPageSource,
    private val movieLanguages: MovieLanguageSource,
) : CatalogPageSource {
    override suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage {
        val raw = inner.fetchPage(request, page)
        if (raw.titles.isEmpty()) return raw
        val kept = when (request.kind) {
            TitleKind.TV -> raw.titles.filter { EnglishOnlyRule.keepSeries(it.language, it.country) }
            TitleKind.MOVIE -> {
                val languages = movieLanguagesOrEmpty(movieLanguages, raw.titles.map { it.id })
                raw.titles.filter { EnglishOnlyRule.keepMovie(languages[it.id], it.country) }
            }
        }
        return raw.copy(titles = kept)
    }
}

/** Wikidata languages, or nothing when Wikidata cannot be reached (then the country decides). */
private suspend fun movieLanguagesOrEmpty(source: MovieLanguageSource, imdbIds: List<String>): Map<String, Set<String>> = try {
    source.originalLanguages(imdbIds)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (problem: Exception) {
    emptyMap() // no language information: the country decides
}
