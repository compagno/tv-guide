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

/**
 * The More menu with the Release calendar row (design docs/designs/release-calendar): between Collections and
 * Export and import, a plain row with no tag or highlight, subtitle "Month view of what is coming".
 */
@RunWith(RobolectricTestRunner::class)
abstract class MoreMenuReleaseCalendarTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected abstract val asPopup: Boolean

    private fun showMenu(onOpenReleaseCalendar: () -> Unit = {}, onOpenCollections: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                MoreMenu(
                    asPopup = asPopup, dislikedCount = 0, collectionCount = 1, onDismiss = {},
                    onOpenDisliked = {}, onOpenCollections = onOpenCollections, onOpenExportImport = {}, onOpenSettings = {},
                    onOpenReleaseCalendar = onOpenReleaseCalendar,
                )
            }
        }
    }

    private fun topOf(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `the row is listed with its subtitle`() {
        showMenu()
        compose.onNodeWithText("Release calendar").assertExists()
        compose.onNodeWithText("Month view of what is coming").assertExists()
    }

    @Test
    fun `the order is Collections, Release calendar, Export and import, Settings`() {
        showMenu()
        assertTrue(topOf("Collections") < topOf("Release calendar"))
        assertTrue(topOf("Release calendar") < topOf("Export and import"))
        assertTrue(topOf("Export and import") < topOf("Settings"))
    }

    @Test
    fun `tapping the row opens the calendar and nothing else`() {
        var calendar = 0
        var collections = 0
        showMenu(onOpenReleaseCalendar = { calendar++ }, onOpenCollections = { collections++ })
        compose.onNodeWithText("Release calendar").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(1, calendar)
        assertEquals(0, collections)
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MoreMenuReleaseCalendarSheetTest : MoreMenuReleaseCalendarTestBase() {
    override val asPopup = false
}

@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class MoreMenuReleaseCalendarPopupTest : MoreMenuReleaseCalendarTestBase() {
    override val asPopup = true
}
