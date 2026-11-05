package com.tvguide.app.domain.service

import com.tvguide.app.domain.model.Service
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Looks a show up on TVmaze by IMDb id and answers its streaming service.
 * Null means "no known service": TVmaze does not know the show (404) or it is on a channel that is not one of ours.
 * Problems (network errors, unreadable answers) are thrown.
 */
interface TvMazeLookupApi {
    suspend fun serviceByImdb(imdbId: String): Service?
}

/** Saved lookups (Room). A key that is present was looked up before; a null value = no known service. */
interface ServiceCache {
    suspend fun load(imdbIds: Collection<String>): Map<String, Service?>
    suspend fun save(entries: Map<String, Service?>)
}

/**
 * Finds the streaming service per IMDb id. Only ids that are not saved yet are looked up, in groups of
 * [LOOKUPS_PER_SECOND] with a pause of one second after each group (TVmaze allows about 20 calls per 10 seconds).
 * Every group is saved right away, so a cancelled run keeps what it already found.
 * A failed lookup (network error, unreadable answer) is left out of the result and not saved, so it is tried again later.
 */
class ServiceResolver(private val api: TvMazeLookupApi, private val cache: ServiceCache) {
    suspend fun resolve(imdbIds: List<String>): Map<String, Service?> {
        val wanted = imdbIds.distinct()
        val known = cache.load(wanted)
        val missing = wanted.filter { it !in known }

        val found = mutableMapOf<String, Service?>()
        missing.chunked(LOOKUPS_PER_SECOND).forEachIndexed { index, group ->
            if (index > 0) delay(ONE_SECOND_MILLIS)
            val groupResult = lookUpGroup(group)
            cache.save(groupResult)
            found += groupResult
        }
        return known + found
    }

    private suspend fun lookUpGroup(ids: List<String>): Map<String, Service?> {
        val result = mutableMapOf<String, Service?>()
        for (id in ids) {
            try {
                result[id] = api.serviceByImdb(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: Exception) {
                // left out on purpose: see class comment
            }
        }
        return result
    }

    private companion object {
        const val LOOKUPS_PER_SECOND = 5
        const val ONE_SECOND_MILLIS = 1_000L
    }
}
