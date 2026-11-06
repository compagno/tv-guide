package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.ranking.TitleRelevance
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDate

/** One numbered page of a Cinemeta "top" list. [isLast] is decided on the RAW page, before any filtering. */
data class TopPage(val titles: List<Title>, val isLast: Boolean)

/** Fetches ONE numbered page of a "top" request. Implementations: Cinemeta (+ the English-only wrapper). */
interface CatalogPageSource {
    suspend fun fetchPage(request: ScanRequest.Top, page: Int): TopPage
}

/** Why [TopPager.loadMore] stopped. */
enum class PagerStatus {
    /** More pages may exist; ask again when the user scrolls further. */
    HAS_MORE,

    /** The catalog has no more pages. */
    END_OF_CATALOG,

    /** [TopPager.MAX_PAGES] pages are loaded: the most we ever fetch per section. */
    CAP_REACHED,

    /** Not on Wi-Fi: nothing was fetched. */
    NOT_ON_WIFI,

    /** A page could not be loaded; [PagerResult.nextPage] is the page to retry. */
    FAILED,
}

/** [newTitles] are visible titles not seen before; [nextPage] is where the next call must continue. */
data class PagerResult(val newTitles: List<Title>, val nextPage: Int, val status: PagerStatus)

/**
 * Lazy loading for the See all (Top) list: loads the pages AFTER the ones the scan already fetched.
 * Applies the same rules as the Top row (filters, premiered and not ended). A page can add 0 visible titles,
 * so one call keeps fetching pages until [TARGET_NEW_TITLES] are found, the catalog ends or the cap is hit.
 */
class TopPager(
    private val pages: CatalogPageSource,
    /** Looks up streaming services; only used for TV while a service filter is active. */
    private val serviceEnricher: ServiceEnricher?,
    private val cache: TitleCache,
    private val network: NetworkStatus,
    private val clock: Clock,
) {
    /** Loads from [fromPage] on. [knownIds] are the titles already on screen (never returned again). */
    suspend fun loadMore(kind: TitleKind, filters: Filters, fromPage: Int, knownIds: Set<String>): PagerResult {
        if (!network.isOnWifi()) return PagerResult(emptyList(), fromPage, PagerStatus.NOT_ON_WIFI)

        val activeFilters = filters.forKind(kind)
        val requests = ScanPlanner.plan(kind, activeFilters).filterIsInstance<ScanRequest.Top>()
        val seen = knownIds.toMutableSet()
        val found = mutableListOf<Title>()
        var page = fromPage

        while (page < MAX_PAGES && found.size < TARGET_NEW_TITLES) {
            val fetched = try {
                fetchVisibleTitles(kind, activeFilters, requests, page)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: Exception) {
                saveToCache(kind, found)
                return PagerResult(found, page, PagerStatus.FAILED) // a retry starts at this page again
            }
            found += fetched.titles.filter { seen.add(it.id) }
            page++
            if (fetched.isLast) {
                saveToCache(kind, found)
                return PagerResult(found, page, PagerStatus.END_OF_CATALOG)
            }
        }
        saveToCache(kind, found)
        return PagerResult(found, page, if (page >= MAX_PAGES) PagerStatus.CAP_REACHED else PagerStatus.HAS_MORE)
    }

    /** One page for all requests (one per genre), interleaved, relevant, enriched and filtered. */
    private suspend fun fetchVisibleTitles(kind: TitleKind, filters: Filters, requests: List<ScanRequest.Top>, page: Int): TopPage {
        val answers = requests.map { pages.fetchPage(it, page) }
        val interleaved = interleaveByRank(answers.map { it.titles })
        val relevant = if (kind == TitleKind.TV) interleaved.filter { TitleRelevance.isRelevant(it, LocalDate.now(clock)) } else interleaved
        val needsServices = kind == TitleKind.TV && filters.services.isNotEmpty()
        val withServices = if (needsServices && serviceEnricher != null) serviceEnricher.withServices(relevant) else relevant
        return TopPage(withServices.filter { filters.matches(it) }, isLast = answers.all { it.isLast })
    }

    /**
     * Round robin: rank 1 of each list, then rank 2 of each, and so on; a title already taken is skipped.
     * This keeps popularity order and avoids a long run of one genre.
     */
    private fun interleaveByRank(lists: List<List<Title>>): List<Title> {
        val longest = lists.maxOfOrNull { it.size } ?: 0
        val result = mutableListOf<Title>()
        val taken = mutableSetOf<String>()
        for (rank in 0 until longest) {
            for (list in lists) {
                val title = list.getOrNull(rank) ?: continue
                if (taken.add(title.id)) result += title
            }
        }
        return result
    }

    /** Reads the cache NOW (not before the network wait) so a scan that finished meanwhile is not overwritten. */
    private suspend fun saveToCache(kind: TitleKind, titles: List<Title>) {
        if (titles.isEmpty()) return
        val saved = cache.load(kind)
        val savedIds = saved.map { it.id }.toSet()
        cache.replaceAll(kind, saved + titles.filter { it.id !in savedIds })
    }

    companion object {
        /** 10 pages of 50 titles: about 500 titles per section. */
        const val MAX_PAGES = 10

        /** One call stops fetching once it found this many new visible titles (about two rows of posters). */
        const val TARGET_NEW_TITLES = 20
    }
}
