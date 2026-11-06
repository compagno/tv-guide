package com.tvguide.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The app frame: bottom bar (phones) or rail (tablets / landscape) with "Home" and "My List", hidden while
 * [NavigationStack.showsNavigation] is false (detail screen), plus the system Back button.
 * [content] draws the current destination. Selecting a tab or pressing Back reports the new stack through
 * [onStackChange]. STUB: written test-first (the real TvGuideApp will use it).
 */
@Composable
fun AppShell(
    stack: NavigationStack,
    onStackChange: (NavigationStack) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (AppDestination) -> Unit,
): Unit = TODO("Title detail feature")
