package com.tvguide.app.domain.cast

/** Rules for what the Cast page shows: order, captions and the count line. */
object CreditsLists {
    private val newestYearFirstThenName: Comparator<Credit> =
        compareBy<Credit> { it.title.year == null } // titles without a year go last
            .thenByDescending { it.title.year }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.name }

    /** Newest first by year; titles without a year come last; equal years sort by name. */
    fun newestFirst(credits: List<Credit>): List<Credit> = credits.sortedWith(newestYearFirstThenName)

    /** "2019 - Role"; only the year or only the role when the other is missing; empty when both are missing. */
    fun caption(credit: Credit): String =
        listOfNotNull(credit.title.year?.toString(), credit.role?.trim()?.ifEmpty { null }).joinToString(" - ")

    /** "8 TV shows - 4 movies" (singular for 1); "Movies only, TV credits not found" when [PersonCredits.tvFound] is false. */
    fun countLine(credits: PersonCredits): String {
        if (!credits.tvFound) return "Movies only, TV credits not found"
        val shows = credits.tv.size
        val movies = credits.movies.size
        return "$shows ${if (shows == 1) "TV show" else "TV shows"} - $movies ${if (movies == 1) "movie" else "movies"}"
    }
}
