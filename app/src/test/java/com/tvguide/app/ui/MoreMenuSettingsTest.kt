package com.tvguide.app.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Settings" is the LAST row of the More menu, with or without Disliked. Run as bottom sheet and as popup. */
@RunWith(RobolectricTestRunner::class)
abstract class MoreMenuSettingsTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected abstract val asPopup: Boolean

    private fun showMenu(dislikedCount: Int = 0, onOpenSettings: () -> Unit = {}, onOpenExportImport: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                MoreMenu(
                    asPopup = asPopup, dislikedCount = dislikedCount, collectionCount = 0, onDismiss = {},
                    onOpenDisliked = {}, onOpenCollections = {}, onOpenExportImport = onOpenExportImport, onOpenSettings = onOpenSettings, onOpenReleaseCalendar = {},
                )
            }
        }
    }

    private fun topOf(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `Settings is listed below Export and import`() {
        showMenu()
        assertTrue(topOf("Settings") > topOf("Export and import"))
    }

    @Test
    fun `Settings is still last when Disliked is shown`() {
        showMenu(dislikedCount = 3)
        assertTrue(topOf("Settings") > topOf("Export and import"))
        assertTrue(topOf("Settings") > topOf("Disliked"))
    }

    @Test
    fun `tapping Settings opens it and not Export and import`() {
        var settings = 0
        var export = 0
        showMenu(onOpenSettings = { settings++ }, onOpenExportImport = { export++ })
        compose.onNodeWithText("Settings").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(1, settings)
        assertEquals(0, export)
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MoreMenuSettingsSheetTest : MoreMenuSettingsTestBase() {
    override val asPopup = false
}

@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class MoreMenuSettingsPopupTest : MoreMenuSettingsTestBase() {
    override val asPopup = true
}
