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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.ui.cast.CastScreen
import com.tvguide.app.ui.collections.CollectionDetailScreen
import com.tvguide.app.ui.collections.CollectionsAppViewModel
import com.tvguide.app.ui.calendar.ReleaseCalendarScreen
import com.tvguide.app.ui.collections.CollectionsScreen
import com.tvguide.app.ui.components.AppSnackbar
import com.tvguide.app.ui.components.showBrief
import com.tvguide.app.ui.components.tasteMessage
import com.tvguide.app.ui.detail.TitleDetailScreen
import com.tvguide.app.ui.exchange.ExportImportScreen
import com.tvguide.app.ui.home.HomeActions
import com.tvguide.app.ui.home.HomeScreen
import com.tvguide.app.ui.home.HomeViewModel
import com.tvguide.app.ui.home.SeeAllForYouScreen
import com.tvguide.app.ui.home.SeeAllList
import com.tvguide.app.ui.home.SeeAllScreen
import com.tvguide.app.ui.home.SeeAllTopScreen
import com.tvguide.app.ui.mylist.MyListScreen
import com.tvguide.app.ui.notice.MobileDataNoticeViewModel
import com.tvguide.app.ui.search.SearchActions
import com.tvguide.app.ui.search.SearchViewModel
import com.tvguide.app.ui.settings.AppearanceScreen
import com.tvguide.app.ui.settings.ColoursScreen
import com.tvguide.app.ui.settings.SettingsScreen
import com.tvguide.app.ui.settings.SettingsViewModel
import com.tvguide.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root composable: the navigation stack, the shared snackbar (Undo) and the current screen.
 * [openTitleRequest] opens one title from outside the app (the home widget). The stack is saved as text so rotation and process death return to the same screen (including the detail title).
 */
@Composable
fun TvGuideApp(
    openTitleRequest: TitleRef? = null,
    onOpenTitleRequestHandled: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dislikedCount by viewModel.dislikedCount.collectAsStateWithLifecycle()
    val collectionsApp: CollectionsAppViewModel = hiltViewModel()
    val noticeViewModel: MobileDataNoticeViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val noticeVisible by noticeViewModel.visible.collectAsStateWithLifecycle()
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val collections by collectionsApp.collections.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollDistance = com.tvguide.app.ui.home.rememberScrollDistanceState() // survives rotation and other screens
    val gridState = rememberLazyGridState() // kept here so Home keeps its scroll position after other screens
    var savedStack by rememberSaveable { mutableStateOf(NavigationStack().toSaved()) }
    var nextOpenId by rememberSaveable { mutableIntStateOf(1) }
    val stack = NavigationStack.fromSaved(savedStack)
    fun show(newStack: NavigationStack) { savedStack = newStack.toSaved() }

    // A tap on a home widget row: same stack as a fresh start, so Back from the detail goes Home.
    LaunchedEffect(openTitleRequest) {
        val ref = openTitleRequest ?: return@LaunchedEffect
        show(NavigationStack.openedFromOutside(ref, nextOpenId++))
        onOpenTitleRequestHandled()
    }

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

    /** Every poster, hero, list-page card and search result opens the same detail screen. */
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
        onDismissLikeHint = viewModel::dismissLikeHint,
        onTitleClick = ::openDetail,
        onRefreshTop = viewModel::refreshTop,
        onRefreshForYou = viewModel::refreshForYou,
        onRefreshBecause = { liked -> viewModel.refreshBecause(liked.id) },
        onSeeAllBecause = { liked -> show(stack.open(AppDestination.SeeAllBecause(liked.id))) },
        onSeeAll = { list ->
            when (list) {
                SeeAllList.LIKED -> show(stack.selectTopLevel(AppDestination.Liked)) // the Liked "See all" opens the Liked page
                SeeAllList.TOP -> show(stack.open(AppDestination.SeeAllTop))
                SeeAllList.FOR_YOU -> show(stack.open(AppDestination.SeeAllForYou))
            }
        },
    )
    val searchActions = SearchActions(
        onRetry = searchViewModel::retry,
        onSearchWithMobileData = searchViewModel::searchWithMobileData,
        onDeclineMobileData = searchViewModel::declineMobileData,
        onToggleLike = viewModel::toggleLike,
        onTitleClick = ::openDetail,
    )
    /** "Turn off" on the notice: switch the setting off and offer Undo for 3 seconds. */
    fun turnOffMobileData() {
        noticeViewModel.turnOff()
        scope.launch {
            val autoDismiss = launch {
                delay(Motion.SNACKBAR_MS)
                snackbarHost.currentSnackbarData?.dismiss()
            }
            val result = snackbarHost.showSnackbar("Mobile data turned off. Scans wait for Wi-Fi.", actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
            autoDismiss.cancel()
            if (result == SnackbarResult.ActionPerformed) noticeViewModel.undoTurnOff()
        }
    }

    /** The X on the notice: hide it until Wi-Fi availability changes, and say so. */
    fun dismissMobileDataNotice() {
        noticeViewModel.dismiss()
        scope.launch { snackbarHost.showBrief("Notice hidden until Wi-Fi changes.") }
    }

    val goBack = { stack.back()?.let(::show); Unit }
    val goHome = { show(stack.selectTopLevel(AppDestination.Home)) }

    AppShell(
        stack = stack,
        onStackChange = ::show,
        dislikedCount = dislikedCount,
        collectionCount = collections?.size ?: 0,
        existingCollectionIds = collections?.map { it.id }?.toSet(),
        autoHideBottomBar = settings.autoHideBottomBar,
        mobileDataNoticeVisible = noticeVisible,
        onTurnOffMobileData = ::turnOffMobileData,
        onDismissMobileDataNotice = ::dismissMobileDataNotice,
        snackbarHost = { SnackbarHost(snackbarHost) { data -> AppSnackbar(data) } },
    ) { destination ->
        when (destination) {
            AppDestination.Home -> HomeScreen(
                state, search, actions, searchActions, gridState, scrollDistance,
                onShowMessage = { message -> scope.launch { snackbarHost.showBrief(message) } },
            )
            AppDestination.Liked -> MyListScreen(TrackingList.FAVOURITES, onOpenTitle = ::openDetail, onBrowse = goHome)
            AppDestination.WatchLater -> MyListScreen(TrackingList.WATCH_LATER, onOpenTitle = ::openDetail, onBrowse = goHome)
            AppDestination.Disliked -> MyListScreen(TrackingList.DISLIKED, onOpenTitle = ::openDetail, onBrowse = goHome, onBack = goBack)
            AppDestination.ExportImport -> ExportImportScreen(snackbarHost)
            AppDestination.Settings -> SettingsScreen(
                onBack = goBack,
                onOpenAppearance = { show(stack.open(AppDestination.Appearance)) },
                snackbarHost = snackbarHost,
            )
            AppDestination.Appearance -> AppearanceScreen(onBack = goBack, onOpenColours = { show(stack.open(AppDestination.Colours)) })
            AppDestination.Colours -> ColoursScreen(onBack = goBack)
            AppDestination.ReleaseCalendar -> ReleaseCalendarScreen(snackbarHost, onBack = goBack, onOpenTitle = ::openDetail)
            AppDestination.Collections -> CollectionsScreen(onOpenCollection = { id -> show(stack.open(AppDestination.CollectionDetail(id))) })
            is AppDestination.CollectionDetail -> CollectionDetailScreen(
                collectionId = destination.collectionId,
                onBack = goBack,
                onOpenTitle = ::openDetail,
            )
            AppDestination.SeeAllTop -> SeeAllTopScreen(state, actions, onBack = goBack)
            AppDestination.SeeAllForYou -> SeeAllForYouScreen(state, actions, onBack = goBack)
            is AppDestination.SeeAllBecause -> SeeAllScreen(state, destination.likedId, actions, onBack = goBack)
            is AppDestination.Cast -> CastScreen(
                destination = destination,
                onBack = goBack,
                onOpenTitle = ::openDetail,
            )
            is AppDestination.Detail -> TitleDetailScreen(
                ref = destination.ref,
                openId = destination.openId,
                snackbarHost = snackbarHost,
                onBack = goBack,
                onOpenTitle = ::openDetail,
                onOpenCast = { person -> show(stack.open(AppDestination.Cast(person, destination.ref, nextOpenId++))) },
            )
        }
    }
}
