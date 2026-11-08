package com.tvguide.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.components.BookmarkFilled
import com.tvguide.app.ui.exchange.MoreIcon
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec

/**
 * The app frame: bottom bar (phones) or rail (tablets / landscape) with "Home", "Liked", "Watch later" and "More" (a menu), hidden while
 * [NavigationStack.showsNavigation] is false (detail screen), plus the system Back button.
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
    content: @Composable (AppDestination) -> Unit,
) {
    val layout = LocalLayoutSpec.current
    val showNavigation = stack.showsNavigation
    // Detail and See all screens have no item of their own; Home stays highlighted for them.
    val selected = TopLevelItem.of(stack.current) ?: TopLevelItem.HOME
    var showMore by rememberSaveable { mutableStateOf(false) }
    val goHome = { onStackChange(stack.selectTopLevel(AppDestination.Home)) }
    val goLiked = { onStackChange(stack.selectTopLevel(AppDestination.Liked)) }
    val goWatchLater = { onStackChange(stack.selectTopLevel(AppDestination.WatchLater)) }
    val openMore = { showMore = true }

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

    Scaffold(
        modifier = modifier,
        containerColor = AppColors.Background,
        snackbarHost = snackbarHost,
        bottomBar = {
            if (showNavigation && !layout.useNavRail) {
                NavigationBar(Modifier.heightIn(min = 64.dp), containerColor = AppColors.Surface) {
                    NavItem(selected == TopLevelItem.HOME, "Home", Icons.Filled.Home, goHome)
                    NavItem(selected == TopLevelItem.LIKED, "Liked", Icons.Filled.ThumbUp, goLiked)
                    NavItem(selected == TopLevelItem.WATCH_LATER, "Watch later", BookmarkFilled, goWatchLater)
                    NavItem(selected == TopLevelItem.MORE, "More", MoreIcon, openMore)
                }
            }
        },
    ) { padding ->
        // The detail screen draws up to the very top itself (its top bar covers the status bar area); a gap above the
        // bar would let scrolled content show through. Every other screen keeps the status bar padding.
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            top = if (showNavigation) padding.calculateTopPadding() else 0.dp,
            bottom = padding.calculateBottomPadding(),
        )
        Row(Modifier.fillMaxSize().padding(contentPadding)) {
            if (showNavigation && layout.useNavRail) {
                NavigationRail(containerColor = AppColors.Surface) {
                    RailItem(selected == TopLevelItem.HOME, "Home", Icons.Filled.Home, goHome)
                    RailItem(selected == TopLevelItem.LIKED, "Liked", Icons.Filled.ThumbUp, goLiked)
                    RailItem(selected == TopLevelItem.WATCH_LATER, "Watch later", BookmarkFilled, goWatchLater)
                    Spacer(Modifier.weight(1f)) // More sits at the bottom of the rail
                    RailItem(selected == TopLevelItem.MORE, "More", MoreIcon, openMore)
                }
            }
            // Each screen keeps its own remembered state (scroll positions) while another screen is on top,
            // so Back returns to exactly where the user was.
            Box(Modifier.weight(1f).fillMaxSize()) {
                saveableStateHolder.SaveableStateProvider(key = stack.current.toString()) { content(stack.current) }
            }
        }
        if (showMore && showNavigation) {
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
                onOpenExportImport = {
                    showMore = false
                    onStackChange(stack.selectTopLevel(AppDestination.ExportImport))
                },
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = AppColors.OnBackground,
            selectedTextColor = AppColors.OnBackground,
            indicatorColor = AppColors.Accent.copy(alpha = 0.35f),
            unselectedIconColor = AppColors.OnMuted,
            unselectedTextColor = AppColors.OnMuted,
        ),
    )
}
