package com.tvguide.app.ui

/**
 * Whether a revealed bottom bar is still revealed, as plain data (no clock inside: the time is passed in, so it is easy
 * to test). A reveal lasts [AUTO_HIDE_MILLIS] after the last reveal or touch.
 */
data class BottomBarReveal(private val lastActiveAtMillis: Long? = null) {
    /** Reveals the bar (a drag up or a tap on the handle) and restarts the countdown. */
    fun reveal(nowMillis: Long): BottomBarReveal = BottomBarReveal(nowMillis)

    /** The bar was touched: restart the countdown, but only while it is still revealed (a late touch revives nothing). */
    fun touched(nowMillis: Long): BottomBarReveal = if (isRevealed(nowMillis)) BottomBarReveal(nowMillis) else this

    /** Hides the bar at once: a tap outside it or scrolling down. */
    fun hide(): BottomBarReveal = BottomBarReveal()

    /** The page changed: the bar hides. */
    fun onPageChanged(): BottomBarReveal = hide()

    /** True while the bar is revealed. */
    fun isRevealed(nowMillis: Long): Boolean {
        val since = lastActiveAtMillis ?: return false
        return nowMillis - since < AUTO_HIDE_MILLIS
    }

    companion object {
        /** A revealed bar hides again after this long untouched. */
        const val AUTO_HIDE_MILLIS = 4_000L
    }
}

/** The rules for when the bottom bar / rail is on screen. */
object BottomBarVisibility {
    /**
     * Default (auto-hide off): the bar is on every page, so Home is always one tap away. Auto-hide on: only on Home,
     * elsewhere only while [reveal] is active.
     */
    fun isShown(autoHide: Boolean, page: AppDestination, reveal: BottomBarReveal, nowMillis: Long): Boolean =
        !autoHide || page == AppDestination.Home || reveal.isRevealed(nowMillis)

    /** Thickness of the solid strip that marks the hidden bar (height on phones, width beside the rail). */
    const val STRIP_DP = 16

    /**
     * True when a touch counts as "on the strip": [distanceFromEdgeDp] is measured from the bar's OWN screen edge (the
     * bottom edge for the bottom bar, the left edge for the rail) towards the page. Only the visible strip reacts, so a
     * touch just above (or beside) it belongs to the page. Owner request 2026-11-17: there is no larger invisible zone.
     */
    fun hitsStrip(distanceFromEdgeDp: Float): Boolean = distanceFromEdgeDp >= 0f && distanceFromEdgeDp < STRIP_DP

    /**
     * True while the solid strip takes its own space in the layout: whenever auto-hide applies (on, and not on Home),
     * whether the bar is hidden or revealed. A revealed bar is drawn over the strip, so the page never resizes.
     * [reveal] and [nowMillis] are not needed for this rule; they stay so callers keep one signature for the bar rules.
     */
    @Suppress("UNUSED_PARAMETER")
    fun reservesStrip(autoHide: Boolean, page: AppDestination, reveal: BottomBarReveal, nowMillis: Long): Boolean =
        autoHide && page != AppDestination.Home

    /** The small handle at the bottom edge shows exactly where auto-hide has hidden the bar. */
    fun showsHandle(autoHide: Boolean, page: AppDestination, reveal: BottomBarReveal, nowMillis: Long): Boolean =
        autoHide && !isShown(autoHide, page, reveal, nowMillis)
}
