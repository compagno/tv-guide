package com.tvguide.app.domain.model

/**
 * The user's filter selection. Empty set = "no restriction" for that group.
 * A title must match both groups when both are used.
 */
data class Filters(
    val services: Set<Service> = emptySet(),
    val genres: Set<String> = emptySet(),
) {
    /** Number shown on the filter button badge. */
    val activeCount: Int get() = services.size + genres.size

    /** True when a title passes every active group. */
    fun matches(title: Title): Boolean = matchesService(title) && matchesGenre(title)

    private fun matchesService(title: Title): Boolean = services.isEmpty() || title.service in services

    private fun matchesGenre(title: Title): Boolean {
        if (genres.isEmpty()) return true
        return title.genres.any { titleGenre -> genres.any { it.equals(titleGenre, ignoreCase = true) } }
    }

    /** Adds [service] if absent, removes it if present. */
    fun toggleService(service: Service): Filters =
        copy(services = if (service in services) services - service else services + service)

    /** Adds [genre] if absent, removes it if present (case-insensitive). */
    fun toggleGenre(genre: String): Filters {
        val existing = genres.firstOrNull { it.equals(genre, ignoreCase = true) }
        return copy(genres = if (existing != null) genres - existing else genres + genre)
    }

    /** The filters that really apply to [kind]: movies have no service filter, only genres. */
    fun forKind(kind: TitleKind): Filters = if (kind == TitleKind.MOVIE) copy(services = emptySet()) else this

    companion object {
        val NONE = Filters()
    }
}
