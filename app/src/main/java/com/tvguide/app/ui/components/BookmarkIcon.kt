package com.tvguide.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// The core icon set has no bookmark, so it is drawn here with the same outline as the approved mockups
// (viewBox 24, "M6 3h12v18l-6-4.5L6 21z"). The colour comes from the Icon's tint, so black here is only a placeholder.

private fun bookmark(filled: Boolean): ImageVector = ImageVector.Builder(
    name = if (filled) "BookmarkFilled" else "BookmarkOutline",
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).path(
    fill = if (filled) SolidColor(Color.Black) else null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineJoin = StrokeJoin.Round,
) {
    moveTo(6f, 3f)
    horizontalLineTo(18f)
    verticalLineTo(21f)
    lineTo(12f, 16.5f)
    lineTo(6f, 21f)
    close()
}.build()

/** Bookmark icon used for "Watch later": outline when not saved, filled when saved. */
val BookmarkOutline: ImageVector = bookmark(filled = false)
val BookmarkFilled: ImageVector = bookmark(filled = true)
