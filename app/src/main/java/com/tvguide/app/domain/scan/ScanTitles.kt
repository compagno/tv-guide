package com.tvguide.app.domain.scan

import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CancellationException
import java.time.Clock

/**
 * Runs one scan: plan, apply the policy, fetch, save, and fall back to saved data on any problem.
 * Returned titles = everything saved for the section (newly fetched first, then older saved ones).
 */
class ScanTitles(
    private val source: CatalogSource,
    private val cache: TitleCache,
    private val log: ScanLog,
    private val network: NetworkStatus,
    private val clock: Clock,
    /** Looks up the streaming service of TV titles; used only while a service filter is active. */
    private val serviceEnricher: ServiceEnricher? = null,
) : TitleScanner {
    override suspend fun savedTitles(kind: TitleKind): List<Title> = cache.load(kind)

    override suspend fun scan(kind: TitleKind, filters: Filters): ScanOutcome {
        val plan = ScanPlanner.plan(kind, filters)
        val now = clock.instant()
        val saved = cache.load(kind)

        val outcome = when (val decision = ScanPolicy.decide(plan, log.lastScans(kind), now, network.isOnWifi())) {
            is ScanDecision.UseSavedData -> ScanOutcome(saved, ScanStatus.UsedSavedData(decision.reason))
            is ScanDecision.Fetch -> fetchAndSave(kind, decision.requests, saved)
        }
        return addServicesIfNeeded(kind, filters, outcome)
    }

    /**
     * The service filter needs to know each show's service, which only TVmaze knows. So while a TV service filter
     * is active (and we are on Wi-Fi) the titles are enriched, even when the fetch itself was skipped (24h rule);
     * lookups already done are saved, so this is cheap after the first time.
     * A failed lookup keeps the titles as they are.
     */
    private suspend fun addServicesIfNeeded(kind: TitleKind, filters: Filters, outcome: ScanOutcome): ScanOutcome {
        val enricher = serviceEnricher ?: return outcome
        if (kind != TitleKind.TV || filters.services.isEmpty() || !network.isOnWifi()) return outcome
        val enriched = try {
            enricher.withServices(outcome.titles)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            return outcome
        }
        if (enriched != outcome.titles) cache.replaceAll(kind, enriched)
        return outcome.copy(titles = enriched)
    }

    private suspend fun fetchAndSave(kind: TitleKind, requests: List<ScanRequest>, saved: List<Title>): ScanOutcome {
        val fetched = mutableListOf<Title>()
        val succeeded = mutableSetOf<ScanRequest>()
        var anyFailed = false

        for (request in requests) {
            try {
                fetched += source.fetch(request)
                succeeded += request
            } catch (cancelled: CancellationException) {
                throw cancelled // the screen went away: stop, this is not a failed scan
            } catch (problem: Exception) {
                anyFailed = true
            }
        }

        // Newly fetched titles replace saved ones with the same id and come first.
        val fresh = fetched.distinctBy { it.id }
        val freshIds = fresh.map { it.id }.toSet()
        val merged = fresh + saved.filter { it.id !in freshIds }

        if (succeeded.isNotEmpty()) {
            cache.replaceAll(kind, merged)
            log.record(kind, succeeded, clock.instant())
        }
        val status = if (anyFailed) ScanStatus.UsedSavedData(SavedDataReason.SCAN_FAILED) else ScanStatus.Fresh
        return ScanOutcome(if (succeeded.isNotEmpty()) merged else saved, status)
    }
}
