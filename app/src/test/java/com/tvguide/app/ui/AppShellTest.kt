package com.tvguide.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.performSemanticsAction
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `the detail screen keeps the navigation visible so Home is one tap away`() {
        show(NavigationStack().open(detail))
        compose.onAllNodesWithText("showing Detail").onFirst().assertExists()
        compose.onAllNodesWithText("Home").onFirst().assertExists()
        compose.onAllNodesWithText("Liked").onFirst().assertExists()
        compose.onAllNodesWithText("Watch later").onFirst().assertExists()
    }

    @Test
    fun `the Cast page keeps the navigation visible too`() {
        val cast = AppDestination.Cast(com.tvguide.app.domain.cast.PersonRef("Emilia Clarke", 1L, null), TitleRef("tt1", TitleKind.TV))
        show(NavigationStack().open(detail).open(cast))
        compose.onAllNodesWithText("Home").onFirst().assertExists()
    }

    @Test
    fun `tapping Home on a detail screen goes straight to Home`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack().selectTopLevel(AppDestination.Liked).open(detail)) { changes += it }

        compose.onAllNodesWithText("Home").onFirst().performClick()

        assertEquals(listOf(AppDestination.Home), changes.single().entries)
    }

    @Test
    fun `regression guard, already green - tapping the tab that is already open changes nothing`() {
        val changes = mutableListOf<NavigationStack>()
        val onLiked = NavigationStack().selectTopLevel(AppDestination.Liked)
        show(onLiked) { changes += it }

        compose.onAllNodesWithText("Liked").onFirst().performClick()

        // Either nothing is reported, or the very same stack is; a changed stack would be a new behaviour.
        assertTrue("stack must stay the same, got $changes", changes.isEmpty() || changes.all { it == onLiked })
    }

    @Test
    fun `with auto-hide on the detail screen has no bar but a handle to bring it back`() {
        compose.setContent {
            TvGuideTheme {
                AppShell(NavigationStack().open(detail), {}, autoHideBottomBar = true) { Text("showing Detail") }
            }
        }
        compose.onAllNodesWithText("Home").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Show navigation").assertCountEquals(1)
    }

    @Test
    fun `with auto-hide on the bar stays on Home`() {
        compose.setContent {
            TvGuideTheme {
                AppShell(NavigationStack(), {}, autoHideBottomBar = true) { Text("showing Home") }
            }
        }
        compose.onAllNodesWithText("Liked").onFirst().assertExists()
        compose.onAllNodesWithContentDescription("Show navigation").assertCountEquals(0)
    }

    @Test
    fun `with auto-hide on tapping the handle reveals the bar`() {
        compose.setContent {
            TvGuideTheme {
                AppShell(NavigationStack().selectTopLevel(AppDestination.Liked), {}, autoHideBottomBar = true) { Text("showing Liked") }
            }
        }
        compose.onNodeWithContentDescription("Show navigation").performClick()
        compose.onAllNodesWithText("Home").onFirst().assertExists()
    }

    /**
     * Hit area of the hidden bar (owner request 2026-11-17): only a touch ON the 16dp strip reveals the bar; a tap
     * just above it (20dp) belongs to the page. Runs for the phone (strip at the bottom) and the tablet (strip at the left).
     */
    private fun showLikedWithClickablePage(pageTaps: MutableList<Int>) {
        compose.setContent {
            // The tests do not get a window size class by themselves, so give the shell the one that matches the screen.
            val config = androidx.compose.ui.platform.LocalConfiguration.current
            val widthClass = if (config.screenWidthDp >= 600) androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Expanded
            else androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Compact
            androidx.compose.runtime.CompositionLocalProvider(
                com.tvguide.app.ui.theme.LocalLayoutSpec provides com.tvguide.app.ui.theme.LayoutSpec.from(widthClass, config.screenHeightDp.dp),
            ) {
            TvGuideTheme {
                AppShell(NavigationStack().selectTopLevel(AppDestination.Liked), {}, autoHideBottomBar = true) {
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.fillMaxSize().testTag("page").clickable { pageTaps += 1 },
                    )
                }
            }
            }
        }
    }

    /** A touch point [distanceDp] from the bar's own edge: bottom edge on phones, left edge with a rail (width of 600dp or more). */
    private fun edgePoint(distanceDp: Float): androidx.compose.ui.geometry.Offset {
        val size = compose.onRoot().fetchSemanticsNode().size
        val distancePx = distanceDp * compose.density.density
        val widthDp = size.width / compose.density.density
        return if (widthDp >= 600f) androidx.compose.ui.geometry.Offset(distancePx, size.height / 2f)
        else androidx.compose.ui.geometry.Offset(size.width / 2f, size.height - distancePx)
    }

    @Test
    fun `a tap 20dp above the strip reaches the page and does not reveal the bar`() {
        val pageTaps = mutableListOf<Int>()
        showLikedWithClickablePage(pageTaps)
        compose.onRoot().performTouchInput { click(edgePoint(20f)) }
        compose.waitForIdle()
        assertEquals(1, pageTaps.size)
        compose.onAllNodesWithText("Home").assertCountEquals(0)
    }

    @Test
    fun `a tap on the strip reveals the bar and the page gets nothing`() {
        val pageTaps = mutableListOf<Int>()
        showLikedWithClickablePage(pageTaps)
        compose.onRoot().performTouchInput { click(edgePoint(8f)) }
        compose.waitForIdle()
        compose.onAllNodesWithText("Home").onFirst().assertExists()
        assertEquals(0, pageTaps.size)
    }

    @Test
    fun `sliding away from the edge on the strip reveals the bar`() {
        val pageTaps = mutableListOf<Int>()
        showLikedWithClickablePage(pageTaps)
        val start = edgePoint(8f)
        val onRail = compose.onRoot().fetchSemanticsNode().size.width / compose.density.density >= 600f
        val towardsPage = if (onRail) {
            androidx.compose.ui.geometry.Offset(start.x + 120f, start.y) // rail: slide to the right
        } else {
            androidx.compose.ui.geometry.Offset(start.x, start.y - 120f) // phone: slide up
        }
        compose.onRoot().performTouchInput { swipe(start, towardsPage, durationMillis = 200) }
        compose.waitForIdle()
        compose.onAllNodesWithText("Home").onFirst().assertExists()
    }

    /**
     * Auto-hide timing and outside taps. Dragging up from the bottom edge is NOT tested here: a swipe from the system
     * gesture edge is not reliable in Robolectric, so QA checks the drag on a device; the handle tap above reaches the
     * same reveal code.
     */
    /** Lets the 220 ms slide finish: small clock steps with a sync in between, so every state change is picked up. */
    private fun settleAnimations() {
        repeat(10) {
            compose.mainClock.advanceTimeBy(100)
            compose.waitForIdle()
        }
    }

    private fun showAutoHideOnLiked() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                AppShell(NavigationStack().selectTopLevel(AppDestination.Liked), {}, autoHideBottomBar = true) { Text("showing Liked") }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Show navigation").performClick()
        compose.mainClock.advanceTimeBy(500) // slide-in
    }

    @Test
    fun `a revealed bar is still there just before 4 seconds`() {
        showAutoHideOnLiked()
        compose.mainClock.advanceTimeBy(3_000)
        compose.onAllNodesWithText("Home").onFirst().assertExists()
    }

    @Test
    fun `a revealed bar hides again after 4 seconds untouched`() {
        showAutoHideOnLiked()
        compose.mainClock.advanceTimeBy(4_000 + 500) // 4s of waiting plus the slide-out
        compose.onAllNodesWithText("Home").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Show navigation").assertCountEquals(1)
    }

    @Test
    fun `the hint pill shows at first, and once it was cut short it never comes back`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme {
                AppShell(NavigationStack().selectTopLevel(AppDestination.Liked), {}, autoHideBottomBar = true) { Text("showing Liked") }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Drag up from the bottom edge to show the bar").assertExists()

        // Revealing the bar cuts the 3.5 seconds short; when the bar hides again the pill must stay gone.
        compose.onNodeWithContentDescription("Show navigation").performClick()
        settleAnimations()
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()

        compose.onAllNodesWithContentDescription("Show navigation").assertCountEquals(1)
        compose.onAllNodesWithText("Drag up from the bottom edge to show the bar").assertCountEquals(0)
    }

    @Test
    fun `the 4 second timer does not hide the bar while the More menu is open`() {
        showAutoHideOnLiked()
        compose.onAllNodesWithText("More").onFirst().performClick()
        compose.waitForIdle()

        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()

        compose.onAllNodesWithText("Home").onFirst().assertExists()
    }

    @Test
    fun `a tap outside the bar hides it at once`() {
        showAutoHideOnLiked()
        compose.onNodeWithText("showing Liked").performClick()
        settleAnimations()
        compose.onAllNodesWithText("Home").assertCountEquals(0)
    }

    @Test
    fun `a page change hides a revealed bar`() {
        var stack by mutableStateOf(NavigationStack().selectTopLevel(AppDestination.Liked))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvGuideTheme { AppShell(stack, { stack = it }, autoHideBottomBar = true) { Text("showing page") } }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Show navigation").performClick()
        settleAnimations()

        compose.runOnIdle { stack = stack.open(detail) }
        settleAnimations()

        compose.onAllNodesWithText("Home").assertCountEquals(0)
    }

    @Test
    fun `the Settings page keeps the bar visible with More selected and Home not`() {
        show(NavigationStack().open(AppDestination.Settings))
        compose.onAllNodesWithText("showing Settings").onFirst().assertExists()
        compose.onNode(androidx.compose.ui.test.hasText("More") and androidx.compose.ui.test.isSelectable()).assertIsSelected()
        compose.onNode(androidx.compose.ui.test.hasText("Home") and androidx.compose.ui.test.isSelectable()).assertIsNotSelected()
    }

    @Test
    fun `choosing Settings in the More menu opens it and closes the menu`() {
        val changes = mutableListOf<NavigationStack>()
        show(NavigationStack()) { changes += it }
        compose.onAllNodesWithText("More").onFirst().performClick()
        // A real touch does not reach the bottom sheet window in Robolectric, so use the semantic click.
        compose.onNodeWithText("Settings").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)

        assertEquals(AppDestination.Settings, changes.last().current)
        compose.onAllNodesWithText("Export and import").assertCountEquals(0)
    }

    @Test
    fun `the system Back button closes the More menu without leaving the page`() {
        var backDispatcher: androidx.activity.OnBackPressedDispatcher? = null
        val changes = mutableListOf<NavigationStack>()
        compose.setContent {
            backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            TvGuideTheme { AppShell(NavigationStack().open(detail), { changes += it }) { Text("content") } }
        }
        compose.onAllNodesWithText("More").onFirst().performClick()
        compose.onNodeWithText("Settings").assertExists()

        compose.runOnUiThread { backDispatcher!!.onBackPressed() }
        compose.waitForIdle()

        compose.onAllNodesWithText("Settings").assertCountEquals(0)
        assertTrue("Back only closed the menu", changes.isEmpty())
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
    private fun showWithNotice(stack: NavigationStack) {
        compose.setContent {
            TvGuideTheme {
                AppShell(stack, {}, mobileDataNoticeVisible = true, onTurnOffMobileData = {}, onDismissMobileDataNotice = {}) { Text("content") }
            }
        }
    }

    @Test
    fun `the mobile data notice shows on Home when asked`() {
        showWithNotice(NavigationStack())
        compose.onNodeWithText("Turn off").assertExists()
        compose.onNodeWithContentDescription("Dismiss notice").assertExists()
    }

    @Test
    fun `the mobile data notice shows on the detail screen too`() {
        showWithNotice(NavigationStack().open(detail))
        compose.onNodeWithText("Turn off").assertExists()
    }

    @Test
    fun `no notice by default`() {
        show(NavigationStack())
        compose.onAllNodesWithText("Turn off").assertCountEquals(0)
    }

    @Test
    fun `the notice buttons are passed through`() {
        var turnedOff = 0
        var dismissed = 0
        compose.setContent {
            TvGuideTheme {
                AppShell(
                    NavigationStack(), {}, mobileDataNoticeVisible = true,
                    onTurnOffMobileData = { turnedOff++ }, onDismissMobileDataNotice = { dismissed++ },
                ) { Text("content") }
            }
        }
        compose.onNodeWithText("Turn off").performClick()
        compose.onNodeWithContentDescription("Dismiss notice").performClick()
        assertEquals(1 to 1, turnedOff to dismissed)
    }

}

/** Phone portrait: bottom bar. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class AppShellPortraitTest : AppShellTestBase()

/** Tablet landscape: navigation rail. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class AppShellTabletLandscapeTest : AppShellTestBase()