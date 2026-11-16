package com.tvguide.app.ui.settings

/** Where the value box of the Notification time row goes (design: appearance-v2, "Flexible row layout"). */
object RowLayoutRule {
    /** The value box stays at the end of the row when the row is at least this many text sizes wide. */
    const val MIN_ROW_WIDTH_IN_TEXT_SIZES = 22

    /**
     * True when the value box may sit at the end of the row; false when it must drop under the subtitle so the title is
     * never squeezed. [rowWidthDp] is the width of the whole row, [textSizeDp] the current body text size at the
     * owner's font scale (so large fonts drop the box sooner).
     */
    fun valueBoxAtEnd(rowWidthDp: Float, textSizeDp: Float): Boolean =
        rowWidthDp >= MIN_ROW_WIDTH_IN_TEXT_SIZES * textSizeDp
}
