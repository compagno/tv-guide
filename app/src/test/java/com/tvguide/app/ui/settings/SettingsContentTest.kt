package com.tvguide.app.ui.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Settings page (design docs/designs/settings-and-nav). Contract: each switch row is ONE toggleable element
 * (role Switch) that contains its label; the back arrow has the content description "Back". Changes apply at once.
 */
@RunWith(RobolectricTestRunner::class)
abstract class SettingsContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val mobileDataLabel = "Always use mobile data when Wi-Fi is unavailable"
    private val autoHideLabel = "Auto-hide bottom bar when not on Home"

    private fun show(
        state: SettingsUiState = SettingsUiState(useMobileData = false, autoHideBottomBar = false),
        onMobileData: (Boolean) -> Unit = {},
        onAutoHide: (Boolean) -> Unit = {},
        onNotifications: () -> Unit = {},
        onPickTime: () -> Unit = {},
        onAppearance: () -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        compose.setContent {
            TvGuideTheme {
                SettingsContent(
                    state = state, versionName = "1.0", notificationTimeText = "18:00", nextAlertText = "Next alert: today at 18:00",
                    onUseMobileDataChange = onMobileData, onAutoHideBottomBarChange = onAutoHide,
                    onOpenNotificationSettings = onNotifications, onPickNotificationTime = onPickTime,
                    onOpenAppearance = onAppearance, onBack = onBack,
                )
            }
        }
    }

    private fun switchRow(label: String) = compose.onNode(hasText(label) and isToggleable())

    @Test
    fun `the page shows its title, groups and rows`() {
        show()
        listOf("Settings", "Data", "Navigation", "Alerts", "Appearance", mobileDataLabel, autoHideLabel, "New-episode notifications", "Notification time", "Theme and accent colour")
            .forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("About").assertCountEquals(2) // the group title and its row
    }

    @Test
    fun `the notification time row shows the next alert and the time, and opens the picker`() {
        var opened = 0
        show(onPickTime = { opened++ })
        compose.onNodeWithText("Next alert: today at 18:00").assertExists()
        compose.onNodeWithText("18:00").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `the appearance row shows the choice and opens the Appearance page`() {
        var opened = 0
        show(state = SettingsUiState(appearance = Appearance(AccentChoice.TEAL, BackgroundChoice.AMOLED)), onAppearance = { opened++ })
        compose.onNodeWithText("Teal - AMOLED black").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `about shows the app version`() {
        show()
        compose.onNodeWithText("1.0", substring = true).assertExists()
    }

    @Test
    fun `both switches are off by default`() {
        show()
        switchRow(mobileDataLabel).assertIsOff()
        switchRow(autoHideLabel).assertIsOff()
    }

    @Test
    fun `switches show the saved state`() {
        show(SettingsUiState(useMobileData = true, autoHideBottomBar = false))
        switchRow(mobileDataLabel).assertIsOn()
        switchRow(autoHideLabel).assertIsOff()
    }

    @Test
    fun `tapping the mobile data row asks to turn it on, and only that setting`() {
        val calls = mutableListOf<String>()
        show(onMobileData = { calls += "mobile:$it" }, onAutoHide = { calls += "hide:$it" })
        switchRow(mobileDataLabel).performClick()
        assertEquals(listOf("mobile:true"), calls)
    }

    @Test
    fun `tapping a row that is on asks to turn it off`() {
        val calls = mutableListOf<Boolean>()
        show(SettingsUiState(useMobileData = false, autoHideBottomBar = true), onAutoHide = { calls += it })
        switchRow(autoHideLabel).performClick()
        assertEquals(listOf(false), calls)
    }

    @Test
    fun `tapping New-episode notifications opens the Android settings`() {
        var opened = 0
        show(onNotifications = { opened++ })
        compose.onNodeWithText("New-episode notifications").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `the back arrow goes back`() {
        var backs = 0
        show(onBack = { backs++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SettingsContentPhoneTest : SettingsContentTestBase()

@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class SettingsContentTabletTest : SettingsContentTestBase()
