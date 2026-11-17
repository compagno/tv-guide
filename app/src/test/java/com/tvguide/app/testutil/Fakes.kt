package com.tvguide.app.testutil

import com.tvguide.app.data.local.UserPreferences
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.data.remote.tvmaze.TvMazeApi
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleDetailsRemote
import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.watchlater.WatchLaterEntry
import com.tvguide.app.domain.watchlater.WatchLaterStore
import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.TasteEntry
import com.tvguide.app.domain.taste.TasteStore
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.scan.WifiMonitor
import com.tvguide.app.domain.scan.ScanLog
import com.tvguide.app.domain.scan.ScanOutcome
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.scan.TitleScanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Builds a [Title] with sensible defaults so tests only mention what matters. */
fun title(
    id: String,
    name: String = id,
    kind: TitleKind = TitleKind.TV,
    service: Service? = null,
    genres: List<String> = emptyList(),
    rating: Double? = null,
    year: Int? = null,
    imageUrl: String? = null,
    popularity: Int? = null,
    premiered: String? = DEFAULT_PREMIERE,
    isEnded: Boolean = false,
    runtimeMinutes: Int? = null,
) = Title(
    id, kind, name, service, genres, imageUrl, year, rating, popularity,
    // Shows count as aired by default; pass null explicitly to test "no premiere date". Movies have none.
    if (premiered == DEFAULT_PREMIERE) (if (kind == TitleKind.TV) "2020-01-01" else null) else premiered,
    isEnded,
    runtimeMinutes = runtimeMinutes,
)

private const val DEFAULT_PREMIERE = "default"

/** A clock tests can move forward. */
class MutableClock(private var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = now
    fun advance(by: Duration) {
        now = now.plus(by)
    }
}

/** Replaces Dispatchers.Main so ViewModels can run in unit tests. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** Source that answers from a map and remembers every request. A value can also be an exception. */
class FakeCatalogSource(
    private val answers: MutableMap<ScanRequest, Result<List<Title>>> = mutableMapOf(),
) : CatalogSource {
    val requests = mutableListOf<ScanRequest>()

    fun answer(request: ScanRequest, titles: List<Title>) {
        answers[request] = Result.success(titles)
    }

    fun fail(request: ScanRequest, error: Throwable) {
        answers[request] = Result.failure(error)
    }

    override suspend fun fetch(request: ScanRequest): List<Title> {
        requests += request
        return (answers[request] ?: Result.success(emptyList())).getOrThrow()
    }
}

class InMemoryTitleCache : TitleCache {
    private val saved = mutableMapOf<TitleKind, List<Title>>()
    override suspend fun load(kind: TitleKind): List<Title> = saved[kind].orEmpty()
    override suspend fun replaceAll(kind: TitleKind, titles: List<Title>) {
        saved[kind] = titles
    }
}

class InMemoryScanLog : ScanLog {
    private val scans = mutableMapOf<TitleKind, Map<ScanRequest, Instant>>()
    override suspend fun lastScans(kind: TitleKind): Map<ScanRequest, Instant> = scans[kind].orEmpty()
    override suspend fun record(kind: TitleKind, requests: Set<ScanRequest>, at: Instant) {
        scans[kind] = scans[kind].orEmpty() + requests.associateWith { at }
    }
}

/** Network double that can also be watched live: setting [onWifi] notifies [wifiChanges] collectors. */
class FakeNetwork(onWifi: Boolean = true) : NetworkStatus, WifiMonitor {
    private val state = MutableStateFlow(onWifi)
    var onWifi: Boolean
        get() = state.value
        set(value) {
            state.value = value
        }

    override fun isOnWifi(): Boolean = state.value
    override val wifiChanges: Flow<Boolean> = state
}

/**
 * One shared list for Liked and Disliked. An upsert REPLACES any entry with the same id; that is what makes the two
 * lists exclusive. The real Room DAO must behave the same (see RoomTasteStoreTest).
 */
class InMemoryTasteStore : TasteStore {
    private val entries = MutableStateFlow<List<TasteEntry>>(emptyList())
    override fun observeAll(): Flow<List<TasteEntry>> = entries
    override suspend fun upsert(entry: TasteEntry) {
        entries.value = entries.value.filterNot { it.title.id == entry.title.id } + entry
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.filterNot { it.title.id == id }
    }
}

class FakeUserPreferencesStore(initial: UserPreferences = UserPreferences()) : UserPreferencesStore {
    private val state = MutableStateFlow(initial)
    override val preferences: Flow<UserPreferences> = state
    val current: UserPreferences get() = state.value
    override val lastKnownKind: TitleKind get() = state.value.kind
    override suspend fun setKind(kind: TitleKind) {
        state.value = state.value.copy(kind = kind)
    }

    override suspend fun setFilters(filters: Filters) {
        state.value = state.value.copy(filters = filters)
    }

    override suspend fun setCollectionSort(sort: com.tvguide.app.domain.collections.CollectionSort) {
        state.value = state.value.copy(collectionSort = sort)
    }

    override suspend fun markLikeHintDone() {
        state.value = state.value.copy(likeHintDone = true)
    }

    override val mobileDataAllowed: Boolean get() = state.value.useMobileData

    override suspend fun setUseMobileData(enabled: Boolean) {
        state.value = state.value.copy(useMobileData = enabled)
    }

    override suspend fun setAutoHideBottomBar(enabled: Boolean) {
        state.value = state.value.copy(autoHideBottomBar = enabled)
    }

    override suspend fun dismissMobileDataNotice() {
        state.value = state.value.copy(mobileDataNoticeDismissed = true)
    }

    override val lastKnownAppearance: com.tvguide.app.domain.appearance.Appearance get() = state.value.appearance

    override suspend fun setNotificationTime(time: java.time.LocalTime) {
        state.value = state.value.copy(notificationTime = time)
    }

    override suspend fun setAppearance(appearance: com.tvguide.app.domain.appearance.Appearance) {
        state.value = state.value.copy(appearance = appearance)
    }

    override suspend fun setWatchlistSort(page: com.tvguide.app.domain.tracking.TrackingList, sort: com.tvguide.app.domain.watchlist.WatchlistSort) {
        state.value = state.value.copy(watchlistSorts = state.value.watchlistSorts + (page to sort))
    }

    override suspend fun setWatchlistGenres(page: com.tvguide.app.domain.tracking.TrackingList, kind: TitleKind, genres: Set<String>) {
        state.value = state.value.copy(watchlistGenreSelections = state.value.watchlistGenreSelections + ((page to kind) to genres))
    }

    private var lastSeenWifi: Boolean? = null

    /** Mirrors the real store: a change of Wi-Fi availability (not the first sighting) clears the dismissal. Real behaviour across restarts is covered in SettingsPreferencesTest. */
    override suspend fun noteWifiState(onWifi: Boolean) {
        if (lastSeenWifi != null && lastSeenWifi != onWifi) state.value = state.value.copy(mobileDataNoticeDismissed = false)
        lastSeenWifi = onWifi
    }
}

/** Scanner whose answer is scripted by the test; records every call. */
class FakeTitleScanner(
    private val saved: suspend (TitleKind) -> List<Title> = { emptyList() },
    private val onScan: suspend (TitleKind, Filters) -> ScanOutcome,
) : TitleScanner {
    val calls = mutableListOf<Pair<TitleKind, Filters>>()
    override suspend fun savedTitles(kind: TitleKind): List<Title> = saved(kind)
    override suspend fun scan(kind: TitleKind, filters: Filters): ScanOutcome {
        calls += kind to filters
        return onScan(kind, filters)
    }
}

class FakeEpisodeSource(
    private val episodesById: Map<String, List<Episode>> = emptyMap(),
    private val failingIds: Set<String> = emptySet(),
) : EpisodeSource {
    val asked = mutableListOf<String>()
    override suspend fun episodes(title: Title): List<Episode> {
        asked += title.id
        if (title.id in failingIds) throw java.io.IOException("episodes unavailable for ${title.id}")
        return episodesById[title.id].orEmpty()
    }
}

/** TVmaze episode API double: episodes by show id. */
class FakeTvMazeApi(
    private val episodesByShow: Map<Long, String> = emptyMap(),
    private val error: Throwable? = null,
) : TvMazeApi {
    val requestedEpisodeShows = mutableListOf<Long>()

    override suspend fun episodes(showId: Long): String {
        requestedEpisodeShows += showId
        error?.let { throw it }
        return episodesByShow[showId] ?: "[]"
    }
}

class InMemoryWatchLaterStore : WatchLaterStore {
    private val entries = MutableStateFlow<List<WatchLaterEntry>>(emptyList())
    override fun observeAll(): Flow<List<WatchLaterEntry>> = entries
    override suspend fun upsert(entry: WatchLaterEntry) {
        entries.value = entries.value.filterNot { it.title.id == entry.title.id } + entry
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.filterNot { it.title.id == id }
    }
}

class InMemoryTitleDetailsStore : TitleDetailsStore {
    val saved = mutableMapOf<String, SavedTitleDetails>()
    override suspend fun load(id: String): SavedTitleDetails? = saved[id]
    override suspend fun save(saved: SavedTitleDetails) {
        this.saved[saved.details.title.id] = saved
    }
}

/**
 * Remote double: answers per title id. A value of null means "unknown title". [failWith] makes every call throw.
 * [gate], when set, holds every answer back until the test completes it (to look at the loading state).
 */
class FakeTitleDetailsRemote(
    private val answers: MutableMap<String, TitleDetails?> = mutableMapOf(),
    var failWith: Throwable? = null,
    var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null,
) : TitleDetailsRemote {
    val requested = mutableListOf<TitleRef>()

    fun answer(id: String, details: TitleDetails?) {
        answers[id] = details
    }

    override suspend fun fetch(ref: TitleRef): TitleDetails? {
        requested += ref
        gate?.await()
        failWith?.let { throw it }
        return answers[ref.id]
    }
}
