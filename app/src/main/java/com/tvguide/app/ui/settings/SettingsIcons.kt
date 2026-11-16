package com.tvguide.app.ui.settings

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

/** Icons that are not in the core icon set, drawn from the same 24 x 24 outlines as the approved mockup. */
internal object SettingsIcons {
    /** Clock (Notification time, and "switch to dial"). */
    val Clock: ImageVector by lazy { icon("Clock", "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm4.2 14.2L11 13V7h1.5v5.2l4.5 2.7z") }

    /** Palette (Theme and accent colour). */
    val Palette: ImageVector by lazy {
        icon(
            "Palette",
            "M12 3a9 9 0 0 0 0 18c1.1 0 1.8-.9 1.5-2-.3-1 .4-2 1.5-2H17a4 4 0 0 0 4-4c0-5-4-10-9-10zM7.5 12a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm3-4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm5 0a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3z",
        )
    }

    /** Keyboard (switch the time picker to typed input). */
    val Keyboard: ImageVector by lazy {
        icon(
            "Keyboard",
            "M20 5H4a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2zM11 8h2v2h-2zm0 3h2v2h-2zM8 8h2v2H8zm0 3h2v2H8zm-1 3h10v2H7zm9-6h2v2h-2zm0 3h2v2h-2z",
        )
    }

    private fun icon(name: String, pathData: String): ImageVector = materialIcon(name) {
        materialPath { addPath(addPathNodes(pathData)) }
    }
}
