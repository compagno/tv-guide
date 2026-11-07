package com.tvguide.app.ui.home

import com.tvguide.app.domain.favourites.FavouriteItem
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.SavedDataReason
import com.tvguide.app.domain.suggest.BecauseRow
import com.tvguide.app.domain.taste.TasteChange

/**
 * Everything the Home screen draws.
 * [top], [becauseRows] and [liked] hold the FULL lists (used by "See all" and the Liked page).
 * Carousels draw the `...Preview` versions, capped at [CAROUSEL_MAX_ITEMS]. The cap lives here,
 * not in Compose, so it is unit-testable; Compose just renders what it is given.
 */
data class HomeUiState(
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
    val filtersExpanded: Boolean = false,
    /** True while a scan is running (skeletons / status pill). */
    val isScanning: Boolean = true,
    /** Set when saved data is shown instead of a fresh scan. */
    val savedDataReason: SavedDataReason? = null,
    val hero: List<HeroItem> = emptyList(),
    /** The Liked list of this section, sorted by `MyListSorter`. */
    val liked: List<FavouriteItem> = emptyList(),
    /** Ids of the disliked titles of this section, so cards can be marked when "Show disliked" is on. */
    val dislikedIds: Set<String> = emptySet(),
    /** The "Because you liked" rows (up to 3), each with all its titles. */
    val becauseRows: List<BecauseRow> = emptyList(),
    val top: List<Title> = emptyList(),
    /** True once after a scan finished with fresh data; the screen shows "Up to date" and then calls consumeUpToDate. */
    val showUpToDate: Boolean = false,
    /** The last like / dislike change, shown in the snackbar with Undo. */
    val lastTasteChange: TasteChange? = null,
    /**
     * True once the rows of the current section were built from real data (also when nothing is liked). Rows that
     * appear before this are simply there (app start, section switch); only a change after it animates.
     */
    val rowsLoaded: Boolean = false,
    /** Show the one-time "Like a title to get suggestions" hint on the hero Like button. */
    val showLikeHint: Boolean = false,
) {
    /**
     * Nothing to draw yet and a scan is running: the hero, the Because rows and Top show grey placeholders instead of
     * empty rows. Once the scan is done, empty rows show their normal "nothing here" text.
     */
    val showSkeletons: Boolean get() = isScanning && hero.isEmpty() && becauseRows.isEmpty() && top.isEmpty()

    /** The offline indicator is shown only when the reason is "not on Wi-Fi". */
    val isOffline: Boolean get() = savedDataReason == SavedDataReason.NOT_ON_WIFI

    val topPreview: List<Title> get() = top.forCarousel()
    /** The rows as drawn on Home: each row capped at [CAROUSEL_MAX_ITEMS] titles. */
    val becauseRowsPreview: List<BecauseRow> get() = becauseRows.map { it.copy(titles = it.titles.forCarousel()) }

    /** The row of the liked title [likedId] (for its "See all" page), or null when it is gone. */
    fun becauseRow(likedId: String): BecauseRow? = becauseRows.firstOrNull { it.becauseOf.id == likedId }
    val likedPreview: List<FavouriteItem> get() = liked.forCarousel()
}
