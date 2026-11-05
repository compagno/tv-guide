package com.tvguide.app.ui.theme

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSpecTest {
    private fun phone(height: Int = 800) = LayoutSpec.from(WindowWidthSizeClass.Compact, height.dp)

    @Test
    fun `hero title grows with the width between 24 and 38sp`() {
        assertEquals(24f, phone().heroTitleSize(300.dp).value, 0.01f) // 7% = 21 -> floor 24
        assertEquals(28.7f, phone().heroTitleSize(410.dp).value, 0.1f)
        assertEquals(38f, LayoutSpec.from(WindowWidthSizeClass.Medium, 800.dp).heroTitleSize(700.dp).value, 0.01f) // 49 -> cap 38
    }

    @Test
    fun `hero title is 42sp on expanded windows and 24sp on short landscape phones`() {
        assertEquals(42f, LayoutSpec.from(WindowWidthSizeClass.Expanded, 800.dp).heroTitleSize(1200.dp).value, 0.01f)
        assertEquals(24f, phone(height = 360).heroTitleSize(600.dp).value, 0.01f)
    }

    @Test
    fun `hero poster is 34 percent of the width but at most 132dp`() {
        assertEquals(111.52f, phone().heroPosterWidth(328.dp).value, 0.05f)
        assertEquals(132f, phone().heroPosterWidth(600.dp).value, 0.01f)
    }

    @Test
    fun `short windows get the shallow hero and normal ones do not`() {
        assertEquals(220f, phone(height = 360).heroHeight(600.dp).value, 0.01f)
        assertEquals(340f, phone().heroHeight(300.dp).value, 0.01f)
        assertEquals(420f, phone().heroHeight(600.dp).value, 0.01f)
    }

    @Test
    fun `nav rail starts at the medium width class`() {
        assertFalse(phone().useNavRail)
        assertTrue(LayoutSpec.from(WindowWidthSizeClass.Medium, 800.dp).useNavRail)
    }
}
