package com.tvguide.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.exchange.MoreIcon
import com.tvguide.app.ui.notice.LocalMobileDataNoticeShown
import com.tvguide.app.ui.notice.MobileDataNoticeStrip
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Bar and rail labels never grow past this font scale, so they stay on one line at large system font sizes. */
private const val MAX_NAV_LABEL_FONT_SCALE = 1.3f

/** How long the "drag up to show the bar" hint pill stays. */
private const val HINT_MILLIS = 3_500L

/** The one-time hint pill: not shown yet, on screen now, already shown once. Saved over rotation. */
private enum class HintState { NOT_YET, SHOWING, DONE }

/**
 * The app frame: bottom bar (phones) or rail (tablets / landscape) with "Home", "Liked", "Watch later" and "More" (a menu),
 * plus the system Back button. The bar is on every page; with [autoHideBottomBar] it is only on Home and is revealed
 * elsewhere by a drag from the edge or a tap on the handle (rules in [BottomBarVisibility]).
 * While [mobileDataNoticeVisible] a strip above everything says mobile data is in use.
 * The Disliked page is dropped from the stack as soon as [dislikedCount] is 0 (the last dislike was removed).
 * [content] draws the current destination. Selecting a tab or pressing Back reports the new stack through
 * [onStackChange]. Which bar style is used comes from the window size class in `LocalLayoutSpec`.
 */
@Composable
fun AppShell(
    stack: NavigationStack,
    onStackChange: (NavigationStack) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    /** Disliked titles in both sections; null while still loading (the More entry is hidden and the page is never left). */
    dislikedCount: Int? = null,
    /** Number of collections, shown in the More menu. */
    collectionCount: Int = 0,
    /** Ids of the collections that exist; null while loading. A saved collection page of a deleted collection is dropped. */
    existingCollectionIds: Set<Long>? = null,
    /** Settings: the bottom bar is only on Home, elsewhere revealed on demand. */
    autoHideBottomBar: Boolean = false,
    /** True while the "Using mobile data" strip should show. */
    mobileDataNoticeVisible: Boolean = false,
    onTurnOffMobileData: () -> Unit = {},
    onDismissMobileDataNotice: () -> Unit = {},
    content: @Composable (AppDestination) -> Unit,
) {
    val layout = LocalLayoutSpec.current
    // The detail and Cast screens draw up to the very top themselves (their top bar covers the status bar area).
    val drawsUnderStatusBar = stack.current is AppDestination.Detail || stack.current is AppDestination.Cast
    // Detail and See all screens have no item of their own; Home stays highlighted for them.
    val selected = TopLevelItem.of(stack.current) ?: TopLevelItem.HOME
    var showMore by rememberSaveable { mutableStateOf(false) }
    val goHome = { onStackChange(stack.selectTopLevel(AppDestination.Home)) }
    val goLiked = { onStackChange(stack.selectTopLevel(AppDestination.Liked)) }
    val goWatchLater = { onStackChange(stack.selectTopLevel(AppDestination.WatchLater)) }
    val openMore = { showMore = true }

    val autoHide = rememberAutoHideState(autoHideBottomBar, stack.current, menuOpen = showMore)
    val barShown = BottomBarVisibility.isShown(autoHideBottomBar, stack.current, autoHide.reveal, autoHide.nowMillis)
    val handleShown = BottomBarVisibility.showsHandle(autoHideBottomBar, stack.current, autoHide.reveal, autoHide.nowMillis)
    // Off Home with auto-hide on, a solid strip ALWAYS keeps its place in the layout (hidden or revealed), so the page
    // never resizes; a revealed bar is drawn over the strip and the page instead of pushing them.
    val stripShown = BottomBarVisibility.reservesStrip(autoHideBottomBar, stack.current, autoHide.reveal, autoHide.nowMillis)

    // Only the visible strip is the touch target for the reveal gesture, and only while the bar is hidden.
    val revealStrip: (() -> Unit)? = if (handleShown) autoHide::revealBar else null

    val saveableStateHolder = rememberSaveableStateHolder()
    // A screen that left the stack for good forgets its saved state (scroll position, expanded text), so it starts
    // fresh when opened again and the holder does not collect state of screens that are gone.
    val keptKeys = remember { mutableSetOf<String>() }
    SideEffect {
        val currentKeys = stack.entries.map { it.toString() }.toSet()
        (keptKeys - currentKeys).forEach { saveableStateHolder.removeState(it) }
        keptKeys.clear()
        keptKeys.addAll(currentKeys)
    }

    // The Disliked page and its More entry only exist while something is disliked.
    LaunchedEffect(dislikedCount, stack) {
        val after = stack.leaveDislikedPageIfNoneLeft(dislikedCount)
        if (after !== stack) onStackChange(after)
    }

    // A collection page of a collection that no longer exists (deleted, or saved before a restart) is dropped.
    // Keyed on the ids only: a collection that was just created is opened a moment before the ids list learns about it.
    val latestStack by rememberUpdatedState(stack)
    LaunchedEffect(existingCollectionIds) {
        val after = latestStack.dropMissingCollections(existingCollectionIds)
        if (after !== latestStack) onStackChange(after)
    }

    BackHandler(enabled = stack.back() != null) { stack.back()?.let(onStackChange) }
    // Registered after the one above, so it wins: Back closes the open More menu first and leaves the page alone.
    BackHandler(enabled = showMore) { showMore = false }

    CompositionLocalProvider(LocalMobileDataNoticeShown provides mobileDataNoticeVisible) {
        Column(modifier.fillMaxSize().background(AppColors.Background)) {
            // The notice pushes the whole screen down (bar or rail included) and slides in over 220ms.
            AnimatedVisibility(
                visible = mobileDataNoticeVisible,
                enter = expandVertically(tween(Motion.STATE_CHANGE)),
                exit = shrinkVertically(tween(Motion.STATE_CHANGE)),
            ) {
                MobileDataNoticeStrip(onTurnOff = onTurnOffMobileData, onDismiss = onDismissMobileDataNotice, modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
            }
            // While the strip shows it already covers the status bar area, so the screen below must not add it again.
            val screenModifier = if (mobileDataNoticeVisible) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier
            Box(Modifier.weight(1f).fillMaxSize().then(screenModifier)) {
                Scaffold(
                    containerColor = AppColors.Background,
                    snackbarHost = snackbarHost,
                    bottomBar = {
                        if (!layout.useNavRail) {
                            if (stripShown) {
                                // Strip colour continues under the system navigation bar, like the open bar does.
                                Column(Modifier.background(AppColors.Surface)) {
                                    BottomBarStrip(vertical = false, onReveal = revealStrip)
                                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                                }
                            } else {
                                PhoneNavigationBar(selected, autoHide::onBarTouched, goHome, goLiked, goWatchLater, openMore)
                            }
                        }
                    },
                ) { padding ->
                    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
                    val contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction),
                        end = padding.calculateEndPadding(direction),
                        top = if (drawsUnderStatusBar) 0.dp else padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding(),
                    )
                    Row(Modifier.fillMaxSize().padding(contentPadding)) {
                        if (layout.useNavRail && stripShown) BottomBarStrip(vertical = true, onReveal = revealStrip)
                        if (layout.useNavRail && !stripShown) {
                            SideNavigationRail(selected, autoHide::onBarTouched, goHome, goLiked, goWatchLater, openMore)
                        }
                        // Each screen keeps its own remembered state (scroll positions) while another screen is on top,
                        // so Back returns to exactly where the user was. A tap outside the bar or scrolling down hides a
                        // revealed bar; neither consumes the gesture, so the screen still works normally.
                        Box(
                            Modifier.weight(1f).fillMaxSize()
                                .nestedScroll(autoHide.hideOnScrollDown)
                                .pointerInput(Unit) { detectPressesWithoutConsuming(autoHide::onOutsideTap) },
                        ) {
                            saveableStateHolder.SaveableStateProvider(key = stack.current.toString()) { content(stack.current) }
                        }
                    }
                }
                // The revealed bar (or rail) slides in OVER the strip and the page.
                if (stripShown) {
                    Box(Modifier.fillMaxSize()) {
                        if (layout.useNavRail) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = barShown,
                                modifier = Modifier.align(Alignment.CenterStart),
                                enter = slideInHorizontally(tween(Motion.STATE_CHANGE)) { -it },
                                exit = slideOutHorizontally(tween(Motion.STATE_CHANGE)) { -it },
                            ) { SideNavigationRail(selected, autoHide::onBarTouched, goHome, goLiked, goWatchLater, openMore) }
                        } else {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = barShown,
                                modifier = Modifier.align(Alignment.BottomCenter),
                                enter = slideInVertically(tween(Motion.STATE_CHANGE)) { it },
                                exit = slideOutVertically(tween(Motion.STATE_CHANGE)) { it },
                            ) { PhoneNavigationBar(selected, autoHide::onBarTouched, goHome, goLiked, goWatchLater, openMore) }
                        }
                    }
                }
                if (handleShown) {
                    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                        if (autoHide.hint == HintState.SHOWING) HintPill(layout.useNavRail, Modifier.align(Alignment.BottomCenter))
                    }
                }
                if (showMore) {
                    MoreMenu(
                        asPopup = layout.useNavRail,
                        dislikedCount = dislikedCount ?: 0,
                        collectionCount = collectionCount,
                        onDismiss = { showMore = false },
                        onOpenDisliked = {
                            showMore = false
                            onStackChange(stack.selectTopLevel(AppDestination.Disliked))
                        },
                        onOpenCollections = {
                            showMore = false
                            onStackChange(stack.selectTopLevel(AppDestination.Collections))
                        },
                        onOpenReleaseCalendar = {
                            showMore = false
                            onStackChange(stack.selectTopLevel(AppDestination.ReleaseCalendar))
                        },
                        onOpenExportImport = {
                            showMore = false
                            onStackChange(stack.selectTopLevel(AppDestination.ExportImport))
                        },
                        onOpenSettings = {
                            showMore = false
                            onStackChange(stack.selectTopLevel(AppDestination.Settings))
                        },
                    )
                }
            }
        }
    }
}

/** The bottom navigation bar of phones (in the layout on Home or without auto-hide; an overlay when revealed). */
@Composable
private fun PhoneNavigationBar(
    selected: TopLevelItem,
    onTouched: () -> Unit,
    goHome: () -> Unit,
    goLiked: () -> Unit,
    goWatchLater: () -> Unit,
    openMore: () -> Unit,
) {
    NavigationBar(Modifier.heightIn(min = Sizes.ListRowMinHeight).onAnyTouch(onTouched), containerColor = AppColors.Surface) {
        NavItem(selected == TopLevelItem.HOME, "Home", Icons.Filled.Home, goHome)
        NavItem(selected == TopLevelItem.LIKED, "Liked", Icons.Filled.ThumbUp, goLiked)
        NavItem(selected == TopLevelItem.WATCH_LATER, "Watch later", BookmarkFilled, goWatchLater)
        NavItem(selected == TopLevelItem.MORE, "More", MoreIcon, openMore)
    }
}

/** The navigation rail of tablets and landscape (More sits at the bottom). */
@Composable
private fun SideNavigationRail(
    selected: TopLevelItem,
    onTouched: () -> Unit,
    goHome: () -> Unit,
    goLiked: () -> Unit,
    goWatchLater: () -> Unit,
    openMore: () -> Unit,
) {
    NavigationRail(Modifier.onAnyTouch(onTouched), containerColor = AppColors.Surface) {
        RailItem(selected == TopLevelItem.HOME, "Home", Icons.Filled.Home, goHome)
        RailItem(selected == TopLevelItem.LIKED, "Liked", Icons.Filled.ThumbUp, goLiked)
        RailItem(selected == TopLevelItem.WATCH_LATER, "Watch later", BookmarkFilled, goWatchLater)
        Spacer(Modifier.weight(1f))
        RailItem(selected == TopLevelItem.MORE, "More", MoreIcon, openMore)
    }
}

/** The small "how to bring the bar back" pill shown once, for [HINT_MILLIS], the first time auto-hide hides the bar. */
@Composable
private fun HintPill(onRail: Boolean, modifier: Modifier = Modifier) {
    Text(
        if (onRail) "Drag in from the left edge to show the bar" else "Drag up from the bottom edge to show the bar",
        style = MaterialTheme.typography.labelLarge,
        color = AppColors.OnBackground,
        modifier = modifier.padding(bottom = Sizes.HintPillLift).clip(RoundedCornerShape(50)).background(AppColors.SurfaceHighest)
            .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    )
}

/**
 * The auto-hide bookkeeping of the bar: when it was revealed, a clock that moves on after the 4 seconds, and the one-time
 * hint. The rules themselves are in [BottomBarReveal] and [BottomBarVisibility] (plain, tested code). One instance lives
 * as long as the shell, so gesture callbacks created once never see stale values.
 */
private class AutoHideState(private val scope: CoroutineScope, hintHolder: MutableState<HintState>) {
    var reveal by mutableStateOf(BottomBarReveal())
    var nowMillis by mutableLongStateOf(0L)

    /** Where the one-time hint is; lives in `rememberSaveable` (see [rememberAutoHideState]) so a rotation does not repeat it. */
    var hint by hintHolder

    /** Reveals the bar (handle tap or drag) and starts the 4 seconds. */
    fun revealBar() {
        scope.launch {
            nowMillis = withFrameMillis { it }
            reveal = reveal.reveal(nowMillis)
        }
    }

    /** Something on the bar was touched: the 4 seconds start again. */
    fun onBarTouched() {
        scope.launch {
            nowMillis = withFrameMillis { it }
            reveal = reveal.touched(nowMillis)
        }
    }

    /** A tap anywhere outside the bar hides a revealed bar. */
    fun onOutsideTap() {
        if (reveal != BottomBarReveal()) reveal = reveal.hide()
    }

    /** Scrolling the page down also hides a revealed bar. */
    val hideOnScrollDown = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < 0f) onOutsideTap()
            return Offset.Zero
        }
    }
}

@Composable
private fun rememberAutoHideState(autoHide: Boolean, page: AppDestination, menuOpen: Boolean): AutoHideState {
    val scope = rememberCoroutineScope()
    val hintHolder = rememberSaveable { mutableStateOf(HintState.NOT_YET) }
    val state = remember { AutoHideState(scope, hintHolder) }
    // A hint that was on screen when the screen was recreated (rotation) is over: its timer is gone.
    LaunchedEffect(Unit) { if (state.hint == HintState.SHOWING) state.hint = HintState.DONE }
    // After 4 seconds untouched the clock moves on, which ends the reveal. While the More menu is open the bar is in
    // use, so the countdown waits and starts again (4 fresh seconds) when the menu closes.
    LaunchedEffect(state.reveal, menuOpen) {
        if (state.reveal == BottomBarReveal() || menuOpen) return@LaunchedEffect
        delay(BottomBarReveal.AUTO_HIDE_MILLIS)
        state.nowMillis = withFrameMillis { it }
    }
    // A page change hides the revealed bar.
    LaunchedEffect(page) { state.reveal = state.reveal.onPageChanged() }
    // The first time auto-hide hides the bar, the hint explains how to bring it back. It survives rotation but is not
    // stored on the device, so it shows once per app launch.
    val handleVisible = autoHide && page != AppDestination.Home && !state.reveal.isRevealed(state.nowMillis)
    LaunchedEffect(handleVisible) {
        if (!handleVisible || state.hint != HintState.NOT_YET) return@LaunchedEffect
        state.hint = HintState.SHOWING
        try {
            delay(HINT_MILLIS)
        } finally {
            // Also when this effect is cancelled early (the bar was revealed, the page changed): never stuck on SHOWING.
            state.hint = HintState.DONE
        }
    }
    return state
}

/** Calls [onTouch] for every finger press on this element, without consuming it. */
private fun Modifier.onAnyTouch(onTouch: () -> Unit): Modifier = pointerInput(Unit) { detectPressesWithoutConsuming(onTouch) }

/** Waits for finger presses in the Initial pass (before children) and reports them, leaving the event untouched. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectPressesWithoutConsuming(onPress: () -> Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press) onPress()
        }
    }
}

/** Runs the nav label at no more than [MAX_NAV_LABEL_FONT_SCALE] times the normal size, so it keeps fitting. */
@Composable
private fun NavLabel(label: String) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = minOf(density.fontScale, MAX_NAV_LABEL_FONT_SCALE))) {
        Text(label, maxLines = 1, overflow = TextOverflow.Clip) // never an ellipsis: the font cap keeps it fitting
    }
}

@Composable
private fun RowScope.NavItem(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        label = { NavLabel(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = AppColors.OnBackground,
            selectedTextColor = AppColors.OnBackground,
            indicatorColor = AppColors.Accent.copy(alpha = 0.35f),
            unselectedIconColor = AppColors.OnMuted,
            unselectedTextColor = AppColors.OnMuted,
        ),
    )
}

@Composable
private fun RailItem(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationRailItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        label = { NavLabel(label) },
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = AppColors.OnBackground,
            selectedTextColor = AppColors.OnBackground,
            indicatorColor = AppColors.Accent.copy(alpha = 0.35f),
            unselectedIconColor = AppColors.OnMuted,
            unselectedTextColor = AppColors.OnMuted,
        ),
    )
}
