package com.tvguide.app.ui.calendar

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner radii, sizes and strengths used by the release calendar pieces (values from the approved design). */
internal object CalendarStyle {
    /** Add to calendar card (tablet and landscape) and the bottom sheet's top corners. */
    val SheetCorner = 28.dp

    /** The card is never taller than this, so it scrolls on short windows. */
    val CardMaxHeight = 560.dp

    /** Release row card. */
    val RowShape = RoundedCornerShape(16.dp)

    /** Day cell, option rows and the info note. */
    val CellShape = RoundedCornerShape(12.dp)

    /** Poster in a release row. */
    val PosterShape = RoundedCornerShape(10.dp)

    /** Kind badge and cell chips. */
    val ChipShape = RoundedCornerShape(6.dp)

    /** Accent over the surface behind the selected day. */
    const val SELECTED_DAY_TINT = 0.28f

    /** Accent behind the "New series" badge. */
    const val NEW_SERIES_TINT = 0.35f

    /** Tint behind a title chip in a wide cell. */
    const val CHIP_TINT = 0.24f

    /** Chip of a release that is already out. */
    const val OUT_CHIP_ALPHA = 0.6f

    /** Dot of a release that is already out. */
    const val OUT_DOT_ALPHA = 0.5f

    /** The create button when there is nothing to add. */
    const val DISABLED_ALPHA = 0.45f
}
