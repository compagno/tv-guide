package com.tvguide.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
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
    fun `Home, Liked and Watch later navigation is shown on Home`() {
        show(NavigationStack())
        compose.onAllNodesWithText("Home").onFirst().assertExists()
        compose.onAllNodesWithText("Liked").onFirst().assertExists()
        compose.onAllNodesWithText("Watch later").onFirst().assertExists()
        compose.onAllNodesWithText("showing Home").onFirst().assertExists()
    }

    @Test
    fun `the detail screen hides the navigation`() {
        show(NavigationStack().open(detail))
        compose.onAllNodesWithText("showing Detail").onFirst().assertExists()
        compose.onAllNodesWithText("Home").assertCountEquals(0)
        compose.onAllNodesWithText("Liked").assertCountEquals(0)
        compose.onAllNodesWithText("Watch later").assertCountEquals(0)
    }

    @Test
    fun `detail opened from Liked also hides the navigation`() {
        show(NavigationStack().selectTopLevel(AppDestination.Liked).open(detail))
        compose.onAllNodesWithText("Liked").assertCountEquals(0)
    }

    @Test
    fun `the system Back button goes one screen back`() {
        val changes = mutableListOf<NavigationStack>()
        var backDispatcher: androidx.activity.OnBackPressedDispatcher? = null
        compose.setContent {
            backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            TvGuideTheme {
                AppShell(NavigationStack().open(detail), { changes += it }) { Text("content") }
            }
        }

        compose.runOnUiThread { backDispatcher!!.onBackPressed() }
        compose.waitForIdle()

        assertEquals(AppDestination.Home, changes.single().current)
    }

    @Test
    fun `tapping Liked reports the new stack`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack()) { changes += it }

        compose.onAllNodesWithText("Liked").onFirst().performClick()

        assertEquals(AppDestination.Liked, changes.single().current)
    }

    @Test
    fun `tapping Watch later reports the Watch later page`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack()) { changes += it }

        compose.onAllNodesWithText("Watch later").onFirst().performClick()

        assertEquals(AppDestination.WatchLater, changes.single().current)
    }

    @Test
    fun `the old My List label is gone`() {
        show(NavigationStack())
        compose.onAllNodesWithText("My List").assertCountEquals(0)
    }

    /** A counter that lives in `rememberSaveable`, like a scroll position, so we can see whether a screen kept its state. */
    @androidx.compose.runtime.Composable
    private fun Counter(label: String) {
        var count by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        Text("$label $count", modifier = androidx.compose.ui.Modifier.clickable { count++ })
    }

    @Test
    fun `a screen keeps its state while another screen is on top`() {
        var stack by mutableStateOf(NavigationStack())
        compose.setContent {
            TvGuideTheme {
                AppShell(stack, { stack = it }) { destination ->
                    if (destination is AppDestination.Detail) Counter("detail") else Counter("home")
                }
            }
        }
        compose.onNodeWithText("home 0").performClick()
        compose.runOnIdle { stack = stack.open(detail) }
        compose.onNodeWithText("detail 0").assertExists()
        compose.runOnIdle { stack = stack.back()!! }

        compose.onNodeWithText("home 1").assertExists()
    }

    @Test
    fun `a screen that was closed starts fresh when opened again`() {
        var stack by mutableStateOf(NavigationStack())
        compose.setContent {
            TvGuideTheme {
                AppShell(stack, { stack = it }) { destination ->
                    if (destination is AppDestination.Detail) Counter("detail") else Counter("home")
                }
            }
        }
        compose.runOnIdle { stack = stack.open(detail) }
        compose.onNodeWithText("detail 0").performClick()
        compose.onNodeWithText("detail 1").assertExists()
        compose.runOnIdle { stack = stack.back()!! }
        compose.waitForIdle()

        compose.runOnIdle { stack = stack.open(detail) }

        compose.onNodeWithText("detail 0").assertExists()
    }
}

/** Phone portrait: bottom bar. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class AppShellPortraitTest : AppShellTestBase()

/** Tablet landscape: navigation rail. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class AppShellTabletLandscapeTest : AppShellTestBase()