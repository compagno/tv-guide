package com.tvguide.app.domain.watchlist

/**
 * The sort choices of the Watch later and Liked pages. [SMART] is the existing "most current first" order
 * (`MyListSorter`); the others sort by one field. [label] is the text of the menu and of the chip.
 */
enum class WatchlistSort(val label: String) {
    SMART("Smart order"),
    YEAR_NEWEST("Year: newest first"),
    YEAR_OLDEST("Year: oldest first"),
    RATING_HIGHEST("Rating: highest first"),
    RATING_LOWEST("Rating: lowest first"),
    RUNTIME_SHORTEST("Runtime: shortest first"),
    RUNTIME_LONGEST("Runtime: longest first"),
}
