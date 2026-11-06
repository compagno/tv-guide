package com.tvguide.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app frame shows the bottom bar (phones) or rail (tablets, landscape) everywhere except on the detail screen. */
@RunWith(RobolectricTestRunner::class)
abstract class AppShellTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val detail = AppDestination.Detail(TitleRef("tt1", TitleKind.TV))

    private fun show(stack: NavigationStack, onChange: (NavigationStack) -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                AppShell(stack, onChange) { destination -> Text("showing ${destination::class.simpleName}") }
            }
        }
    }

    @Test
    fun `Home and My List navigation is shown on Home`() {
        show(NavigationStack())
        compose.onAllNodesWithText("Home").onFirst().assertExists()
        compose.onAllNodesWithText("My List").onFirst().assertExists()
        compose.onAllNodesWithText("showing Home").onFirst().assertExists()
    }

    @Test
    fun `the detail screen hides the navigation`() {
        show(NavigationStack().open(detail))
        compose.onAllNodesWithText("showing Detail").onFirst().assertExists()
        compose.onAllNodesWithText("Home").assertCountEquals(0)
        compose.onAllNodesWithText("My List").assertCountEquals(0)
    }

    @Test
    fun `detail opened from My List also hides the navigation`() {
        show(NavigationStack().selectTopLevel(AppDestination.MyList).open(detail))
        compose.onAllNodesWithText("My List").assertCountEquals(0)
    }

    @Test
    fun `tapping My List reports the new stack`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack()) { changes += it }

        compose.onAllNodesWithText("My List").onFirst().performClick()

        assertEquals(AppDestination.MyList, changes.single().current)
    }
}

/** Phone portrait: bottom bar. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class AppShellPortraitTest : AppShellTestBase()

/** Tablet landscape: navigation rail. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class AppShellTabletLandscapeTest : AppShellTestBase()
