package com.tvguide.app.ui

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.ui.components.AppSnackbar
import com.tvguide.app.ui.components.tasteMessage
import com.tvguide.app.ui.detail.TitleDetailScreen
import com.tvguide.app.ui.home.HomeActions
import com.tvguide.app.ui.home.HomeScreen
import com.tvguide.app.ui.home.HomeViewModel
import com.tvguide.app.ui.home.SeeAllList
import com.tvguide.app.ui.home.SeeAllScreen
import com.tvguide.app.ui.home.SeeAllTopScreen
import com.tvguide.app.ui.mylist.MyListScreen
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchViewModel
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root composable: the navigation stack, the shared snackbar (Undo) and the current screen.
 * The stack is saved as text so rotation and process death return to the same screen (including the detail title).
 */
@Composable
fun TvGuideApp(viewModel: HomeViewModel = hiltViewModel(), searchViewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val scrollDistance = com.tvguide.app.ui.home.rememberScrollDistanceState() // survives rotation and other screens
    val gridState = rememberLazyGridState() // kept here so Home keeps its scroll position after other screens
    var savedStack by rememberSaveable { mutableStateOf(NavigationStack().toSaved()) }
    var nextOpenId by rememberSaveable { mutableIntStateOf(1) }
    val stack = NavigationStack.fromSaved(savedStack)
    fun show(newStack: NavigationStack) { savedStack = newStack.toSaved() }

    // Like and dislike changes made on Home show a snackbar with Undo for 3 seconds.
    LaunchedEffect(state.lastTasteChange) {
        val change = state.lastTasteChange ?: return@LaunchedEffect
        val message = tasteMessage(change)
        val autoDismiss = launch {
            delay(Motion.SNACKBAR_MS)
            snackbarHost.currentSnackbarData?.dismiss()
        }
        val result = snackbarHost.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
        autoDismiss.cancel()
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastTasteChange()
        else viewModel.dismissTasteMessage()
    }

    // "Up to date" appears once after each successful scan.
    LaunchedEffect(state.showUpToDate) {
        if (!state.showUpToDate) return@LaunchedEffect
        viewModel.consumeUpToDate()
        // Do not replace a like / dislike message that is already showing.
        if (snackbarHost.currentSnackbarData == null) snackbarHost.showSnackbar("Up to date")
    }

    /** Every poster, hero, My List card and search result opens the same detail screen. */
    fun openDetail(title: Title) {
        show(stack.open(AppDestination.Detail(TitleRef(title.id, title.kind), nextOpenId++)))
    }

    val actions = HomeActions(
        onSelectKind = viewModel::selectKind,
        onSearchChange = searchViewModel::setQuery,
        onToggleFilterPanel = viewModel::toggleFiltersPanel,
        onToggleService = viewModel::toggleService,
        onToggleGenre = viewModel::toggleGenre,
        onClearFilters = viewModel::clearFilters,
        onToggleLike = viewModel::toggleLike,
        onToggleDislike = viewModel::toggleDislike,
        onToggleShowDisliked = viewModel::toggleShowDisliked,
        onTitleClick = ::openDetail,
        onSeeAll = { list ->
            when (list) {
                SeeAllList.LIKED -> show(stack.selectTopLevel(AppDestination.MyList)) // the Liked "See all" opens My List
                SeeAllList.SUGGESTED -> show(stack.open(AppDestination.SeeAllSuggested))
                SeeAllList.TOP -> show(stack.open(AppDestination.SeeAllTop))
            }
        },
    )
    val searchActions = SearchActions(
        onRetry = searchViewModel::retry,
        onSearchWithMobileData = searchViewModel::searchWithMobileData,
        onDeclineMobileData = searchViewModel::declineMobileData,
        onToggleLike = viewModel::toggleLike,
        onToggleDislike = viewModel::toggleDislike,
        onTitleClick = ::openDetail,
    )
    val goBack = { stack.back()?.let(::show); Unit }

    AppShell(
        stack = stack,
        onStackChange = ::show,
        snackbarHost = { SnackbarHost(snackbarHost) { data -> AppSnackbar(data) } },
    ) { destination ->
        when (destination) {
            AppDestination.Home -> HomeScreen(state, search, actions, searchActions, gridState, scrollDistance)
            AppDestination.MyList -> MyListScreen(onOpenTitle = ::openDetail, onBack = goBack)
            AppDestination.SeeAllTop -> SeeAllTopScreen(state, actions, onBack = goBack)
            AppDestination.SeeAllSuggested -> SeeAllScreen(state, actions, onBack = goBack)
            is AppDestination.Detail -> TitleDetailScreen(
                ref = destination.ref,
                openId = destination.openId,
                snackbarHost = snackbarHost,
                onBack = goBack,
                onOpenTitle = ::openDetail,
            )
        }
    }
}
