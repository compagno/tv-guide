package com.tvguide.app.ui.home

/** Small pure rules of the Home screen that are easy to test on their own. */
object BackToTopPolicy {
    /** The arrow appears once the user scrolled further than this many dp. */
    const val THRESHOLD_DP = 700f

    fun shouldShow(scrollOffsetDp: Float): Boolean = scrollOffsetDp > THRESHOLD_DP
}

/** A carousel shows at most this many items; "See all" shows the rest. */
const val CAROUSEL_MAX_ITEMS = 12

/** The first [CAROUSEL_MAX_ITEMS] items, in order. */
fun <T> List<T>.forCarousel(): List<T> = take(CAROUSEL_MAX_ITEMS)

/** How far down the user has scrolled, tracked from scroll events. */
object ScrollDistance {
    /**
     * New distance in dp after a scroll event that consumed [consumedYPx] pixels.
     * Scrolling down gives a negative [consumedYPx]. Never below 0, and exactly 0 whenever the list
     * cannot scroll back any further (that is the top), which corrects any drift.
     */
    fun next(currentDp: Float, consumedYPx: Float, density: Float, canScrollBackward: Boolean): Float {
        if (!canScrollBackward) return 0f
        return (currentDp - consumedYPx / density).coerceAtLeast(0f)
    }
}

/** Every See all list shows at most this many titles. The limit is never shown on screen. */
object SeeAllLimit {
    const val MAX_TITLES = 500

    /** The first [MAX_TITLES] titles of [titles]. */
    fun <T> cap(titles: List<T>): List<T> = titles.take(MAX_TITLES)
}
