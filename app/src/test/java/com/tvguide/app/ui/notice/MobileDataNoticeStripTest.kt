package com.tvguide.app.ui.notice

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The "Using mobile data" strip (design docs/designs/settings-and-nav). Whether it is shown is decided elsewhere
 * (see MobileDataNoticeTest); this is only the strip itself: wording, short wording on 360dp portrait, two actions.
 */
@RunWith(RobolectricTestRunner::class)
abstract class MobileDataNoticeStripTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected fun show(onTurnOff: () -> Unit = {}, onDismiss: () -> Unit = {}) {
        compose.setContent { TvGuideTheme { MobileDataNoticeStrip(onTurnOff = onTurnOff, onDismiss = onDismiss) } }
    }

    @Test
    fun `Turn off reports once and Dismiss reports once, independently`() {
        var turnOff = 0
        var dismiss = 0
        show(onTurnOff = { turnOff++ }, onDismiss = { dismiss++ })

        compose.onNodeWithText("Turn off").performClick()
        assertEquals(1 to 0, turnOff to dismiss)
        compose.onNodeWithContentDescription("Dismiss notice").performClick()
        assertEquals(1 to 1, turnOff to dismiss)
    }
}

/** Wide enough for the full sentence. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class MobileDataNoticeStripPhoneTest : MobileDataNoticeStripTestBase() {
    @Test
    fun `the full sentence is shown`() {
        show()
        compose.onNodeWithText("Using mobile data because Wi-Fi is unavailable").assertExists()
        compose.onAllNodesWithText("Using mobile data (no Wi-Fi)").assertCountEquals(0)
    }
}

/** A 360dp portrait phone uses the short sentence so nothing is cut off. */
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port")
class MobileDataNoticeStripSmallPhoneTest : MobileDataNoticeStripTestBase() {
    @Test
    fun `the short sentence is shown`() {
        show()
        compose.onNodeWithText("Using mobile data (no Wi-Fi)").assertExists()
        compose.onAllNodesWithText("Using mobile data because Wi-Fi is unavailable").assertCountEquals(0)
    }
}
