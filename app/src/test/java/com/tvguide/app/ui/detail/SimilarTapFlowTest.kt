package com.tvguide.app.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.testutil.InMemoryCollectionStore
import com.tvguide.app.ui.collections.AddToCollectionViewModel
import com.tvguide.app.testutil.FakeNetwork
import com.tvguide.app.testutil.FakeTitleDetailsRemote
import com.tvguide.app.testutil.InMemoryTasteStore
import com.tvguide.app.testutil.InMemoryTitleCache
import com.tvguide.app.testutil.InMemoryTitleDetailsStore
import com.tvguide.app.testutil.InMemoryWatchLaterStore
import com.tvguide.app.testutil.MutableClock
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.AppDestination
import com.tvguide.app.ui.AppShell
import com.tvguide.app.ui.NavigationStack
import com.tvguide.app.ui.theme.TvGuideTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/**
 * The owner-reported crash: open a detail, scroll down, tap a title in "Similar shows". Runs the real
 * AppShell + detail screen + detail ViewModel, created the way Hilt creates it (a factory that reads the
 * SavedStateHandle).
 */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class SimilarTapFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val clock = MutableClock(Instant.parse("2026-11-05T10:00:00Z"))
    private val network = FakeNetwork(onWifi = true)
    private val silo = title("tt1", "Silo", genres = listOf("Drama"))
    private val other = title("tt2", "Other Show", genres = listOf("Drama"))

    private fun details(t: Title) = TitleDetails(t, overview = "Overview of ${t.name}", runtimeMinutes = 50, episodes = emptyList(), trailerUrl = null)

    /** A ViewModelStoreOwner whose factory builds [TitleDetailViewModel] from the SavedStateHandle, like Hilt does. */
    private fun hiltLikeOwner(): ViewModelStoreOwner {
        val activity = compose.activity
        val cache = InMemoryTitleCache()
        runBlocking { cache.replaceAll(TitleKind.TV, listOf(silo, other)) }
        val remote = FakeTitleDetailsRemote().apply { answer("tt1", details(silo)); answer("tt2", details(other)) }
        val repository = TitleDetailsRepository(remote, InMemoryTitleDetailsStore(), network, clock)
        val taste = TasteRepository(InMemoryTasteStore(), clock)
        val watchLater = WatchLaterRepository(InMemoryWatchLaterStore(), clock)
        val factory = viewModelFactory {
            initializer { TitleDetailViewModel(createSavedStateHandle(), repository, taste, watchLater, cache, clock, network, com.tvguide.app.testutil.InMemoryWatchedEpisodes()) }
            initializer { AddToCollectionViewModel(CollectionRepository(InMemoryCollectionStore(), clock)) }
        }
        return object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
            override val viewModelStore: ViewModelStore = activity.viewModelStore
            override val defaultViewModelProviderFactory: ViewModelProvider.Factory = factory
            override val defaultViewModelCreationExtras: CreationExtras = activity.defaultViewModelCreationExtras
        }
    }

    @Test
    fun `tapping a similar title after scrolling to it opens that title without crashing`() {
        val owner = hiltLikeOwner()
        val snackbar = SnackbarHostState()
        compose.setContent {
            TvGuideTheme {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    var saved by rememberSaveable { mutableStateOf(NavigationStack().open(AppDestination.Detail(TitleRef("tt1", TitleKind.TV), 1)).toSaved()) }
                    var nextOpenId by rememberSaveable { mutableStateOf(2) }
                    val stack = NavigationStack.fromSaved(saved)
                    AppShell(stack, { saved = it.toSaved() }) { destination ->
                        if (destination !is AppDestination.Detail) androidx.compose.material3.Text("home screen")
                        else {
                            TitleDetailScreen(
                                ref = destination.ref, openId = destination.openId, snackbarHost = snackbar,
                                onBack = { stack.back()?.let { saved = it.toSaved() } },
                                onOpenTitle = { saved = stack.open(AppDestination.Detail(TitleRef(it.id, it.kind), nextOpenId++)).toSaved() },
                                onOpenCast = {},
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText("Other Show"))
        compose.onNodeWithText("Other Show").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Overview of Other Show").assertExists()
    }

    @Test
    fun `back after a similar tap goes straight to the screen that opened the first detail`() {
        val owner = hiltLikeOwner()
        val snackbar = SnackbarHostState()
        compose.setContent {
            TvGuideTheme {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    var saved by rememberSaveable { mutableStateOf(NavigationStack().open(AppDestination.Detail(TitleRef("tt1", TitleKind.TV), 1)).toSaved()) }
                    var nextOpenId by rememberSaveable { mutableStateOf(2) }
                    val stack = NavigationStack.fromSaved(saved)
                    AppShell(stack, { saved = it.toSaved() }) { destination ->
                        if (destination !is AppDestination.Detail) androidx.compose.material3.Text("home screen")
                        else TitleDetailScreen(
                            ref = destination.ref, openId = destination.openId, snackbarHost = snackbar,
                            onBack = { stack.back()?.let { saved = it.toSaved() } },
                            onOpenTitle = { saved = stack.open(AppDestination.Detail(TitleRef(it.id, it.kind), nextOpenId++)).toSaved() },
                                onOpenCast = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText("Other Show"))
        compose.onNodeWithText("Other Show").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("home screen").assertExists()
    }
}
