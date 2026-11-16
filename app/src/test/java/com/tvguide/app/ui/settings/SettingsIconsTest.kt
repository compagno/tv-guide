package com.tvguide.app.ui.settings

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bug: the clock and palette rows showed an empty tile. A vector icon only draws if its paths have a fill colour; the
 * outlines were added without one, so the glyph was invisible.
 */
class SettingsIconsTest {
    private fun paths(node: VectorNode): List<VectorPath> = when (node) {
        is VectorPath -> listOf(node)
        is VectorGroup -> node.flatMap { paths(it) }
        else -> emptyList()
    }

    private fun check(name: String, icon: ImageVector) {
        val all = paths(icon.root)
        assertTrue("$name has a path", all.isNotEmpty())
        all.forEach { assertTrue("$name path must have a fill, or nothing is drawn", it.fill != null) }
        assertTrue("$name has outline commands", all.all { it.pathData.isNotEmpty() })
    }

    @Test
    fun `the clock icon draws something`() = check("Clock", SettingsIcons.Clock)

    @Test
    fun `the palette icon draws something`() = check("Palette", SettingsIcons.Palette)

    @Test
    fun `the keyboard icon draws something`() = check("Keyboard", SettingsIcons.Keyboard)

    @Test
    fun `the icons are 24 by 24 so they fit the tile like the bell and info icons`() {
        listOf(SettingsIcons.Clock, SettingsIcons.Palette, SettingsIcons.Keyboard).forEach {
            assertEquals(24f, it.viewportWidth, 0.001f)
            assertEquals(24f, it.viewportHeight, 0.001f)
        }
    }
}
