package com.tvguide.app.ui.theme

/** The quick colours offered next to "Original" for Like, NEW, star and the alert colours (docs/designs/appearance-v3). */
object ColourPresets {
    /** Twelve opaque ARGB colours: reds, oranges, yellow, greens, blues. */
    val ALL: List<Int> = listOf(
        0xFFFF4D79, 0xFFD81B60, 0xFFFF5A5F, 0xFFB3261E, 0xFFFF8A3D, 0xFFFFB020,
        0xFFFFE14D, 0xFF4CD6A0, 0xFF1B7F4B, 0xFF5EC8FF, 0xFF0B6A99, 0xFF6C8CFF,
    ).map { it.toInt() }
}
