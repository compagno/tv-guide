package com.tvguide.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.ui.home.HomeActions
import com.tvguide.app.ui.home.HomeScreen
import com.tvguide.app.ui.home.HomeViewModel
import com.tvguide.app.ui.home.MyListScreen
import com.tvguide.app.ui.home.SeeAllList
import com.tvguide.app.ui.home.SeeAllScreen
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchViewModel
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The screens of the app. Navigation is just "which one is showing" because there are only a few. */
private enum class Screen { HOME, MY_LIST, SEE_ALL_TOP, SEE_ALL_SUGGESTED }

private fun SeeAllList.toScreen(): Screen = when (this) {
    SeeAllList.FAVOURITES -> Screen.MY_LIST // Favourites "See all" opens My List
    SeeAllList.SUGGESTED -> Screen.SEE_ALL_SUGGESTED
    SeeAllList.TOP -> Screen.SEE_ALL_TOP
}

/**
 * Root composable: navigation (bottom bar or rail), snackbar with Undo, and the current screen.
 * Which navigation style is used comes from the window size class in [LocalLayoutSpec].
 */
@Composable
fun TvGuideApp(viewModel: HomeViewModel = hiltViewModel(), searchViewModel: SearchViewModel = hiltViewModel()) {
    val layout = LocalLayoutSpec.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollDistance = com.tvguide.app.ui.home.rememberScrollDistanceState() // survives rotation and other screens
    val gridState = rememberLazyGridState() // kept here so Home keeps its scroll position after See all / My List
    var screenName by rememberSaveable { mutableStateOf(Screen.HOME.name) }
    val screen = Screen.valueOf(screenName)
    fun open(target: Screen) { screenName = target.name }

    BackHandler(enabled = screen != Screen.HOME) { open(Screen.HOME) }

    // Favourite changes show a snackbar with Undo for 3 seconds.
    LaunchedEffect(state.lastFavouriteChange) {
        val change = state.lastFavouriteChange ?: return@LaunchedEffect
        val message = (if (change.added) "Added to Favourites: " else "Removed from Favourites: ") + change.title.name
        val autoDismiss = launch {
            delay(Motion.SNACKBAR_MS)
            snackbarHost.currentSnackbarData?.dismiss()
        }
        val result = snackbarHost.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
        autoDismiss.cancel()
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastFavouriteChange()
        else viewModel.dismissFavouriteMessage()
    }

    // "Up to date" appears once after each successful scan.
    LaunchedEffect(state.showUpToDate) {
        if (!state.showUpToDate) return@LaunchedEffect
        viewModel.consumeUpToDate()
        // Do not replace a favourite message that is already showing.
        if (snackbarHost.currentSnackbarData == null) snackbarHost.showSnackbar("Up to date")
    }

    val actions = HomeActions(
        onSelectKind = viewModel::selectKind,
        onSearchChange = searchViewModel::setQuery,
        onToggleFilterPanel = viewModel::toggleFiltersPanel,
        onToggleService = viewModel::toggleService,
        onToggleGenre = viewModel::toggleGenre,
        onClearFilters = viewModel::clearFilters,
        onToggleFavourite = viewModel::toggleFavourite,
        // No dead controls: the placeholder says which feature will own the details page.
        onTitleClick = { scope.launch { snackbarHost.showSnackbar("Title details are coming in a later feature") } },
        onSeeAll = { open(it.toScreen()) },
    )
    val searchActions = SearchActions(
        onRetry = searchViewModel::retry,
        onSearchWithMobileData = searchViewModel::searchWithMobileData,
        onDeclineMobileData = searchViewModel::declineMobileData,
        onToggleFavourite = viewModel::toggleFavourite,
    )
    val inHomeGroup = screen != Screen.MY_LIST

    Scaffold(
        containerColor = AppColors.Background,
        snackbarHost = { SnackbarHost(snackbarHost) { data -> AppSnackbar(data) } },
        bottomBar = {
            if (!layout.useNavRail) {
                NavigationBar(Modifier.heightIn(min = 64.dp), containerColor = AppColors.Surface) {
                    NavItem(inHomeGroup, "Home", Icons.Filled.Home) { open(Screen.HOME) }
                    NavItem(!inHomeGroup, "My List", Icons.Filled.Favorite) { open(Screen.MY_LIST) }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (layout.useNavRail) {
                NavigationRail(containerColor = AppColors.Surface) {
                    RailItem(inHomeGroup, "Home", Icons.Filled.Home) { open(Screen.HOME) }
                    RailItem(!inHomeGroup, "My List", Icons.Filled.Favorite) { open(Screen.MY_LIST) }
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                when (screen) {
                    Screen.HOME -> HomeScreen(state, search, actions, searchActions, gridState, scrollDistance)
                    Screen.MY_LIST -> MyListScreen(state, actions, onBack = { open(Screen.HOME) })
                    Screen.SEE_ALL_TOP -> SeeAllScreen(SeeAllList.TOP, state, actions, onBack = { open(Screen.HOME) })
                    Screen.SEE_ALL_SUGGESTED -> SeeAllScreen(SeeAllList.SUGGESTED, state, actions, onBack = { open(Screen.HOME) })
                }
            }
        }
    }
}

/** Snackbar in the app's colours: raised surface, rounded, accent "Undo". */
@Composable
private fun AppSnackbar(data: SnackbarData) {
    Snackbar(
        snackbarData = data,
        shape = MaterialTheme.shapes.medium,
        containerColor = AppColors.SurfaceHighest,
        contentColor = AppColors.OnBackground,
        actionColor = AppColors.Accent,
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label) },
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
        label = { Text(label) },
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = AppColors.OnBackground,
            selectedTextColor = AppColors.OnBackground,
            indicatorColor = AppColors.Accent.copy(alpha = 0.35f),
            unselectedIconColor = AppColors.OnMuted,
            unselectedTextColor = AppColors.OnMuted,
        ),
    )
}
