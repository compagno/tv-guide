package com.tvguide.app.ui.home

import com.tvguide.app.domain.favourites.FavouriteChange
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.suggest.Suggestion

/** A favourite with its episode information (movies always have none). */
data class FavouriteItem(val title: Title, val episodeInfo: EpisodeInfo)

/**
 * Everything the Home screen draws.
 * [top], [suggested] and [favourites] hold the FULL lists (used by "See all" / My List).
 * Carousels draw the `...Preview` versions, capped at [CAROUSEL_MAX_ITEMS]. The cap lives here,
 * not in Compose, so it is unit-testable; Compose just renders what it is given.
 */
data class HomeUiState(
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
    val filtersExpanded: Boolean = false,
    val searchQuery: String = "",
    /** True while a scan is running (skeletons / status pill). */
    val isScanning: Boolean = true,
    /** Set when saved data is shown instead of a fresh scan. */
    val savedDataReason: SavedDataReason? = null,
    val hero: List<HeroItem> = emptyList(),
    val favourites: List<FavouriteItem> = emptyList(),
    val suggested: List<Suggestion> = emptyList(),
    val top: List<Title> = emptyList(),
    /** Null when the user is not searching. */
    val searchResults: List<Title>? = null,
    /** True once after a scan finished with fresh data; the screen shows "Up to date" and then calls consumeUpToDate. */
    val showUpToDate: Boolean = false,
    /** The last favourite change, shown in the snackbar with Undo. */
    val lastFavouriteChange: FavouriteChange? = null,
) {
    /** The offline indicator is shown only when the reason is "not on Wi-Fi". */
    val isOffline: Boolean get() = savedDataReason == SavedDataReason.NOT_ON_WIFI

    val topPreview: List<Title> get() = top.forCarousel()
    val suggestedPreview: List<Suggestion> get() = suggested.forCarousel()
    val favouritesPreview: List<FavouriteItem> get() = favourites.forCarousel()
}
