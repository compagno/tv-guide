package com.tvguide.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.tvguide.app.data.local.DataStoreLastExportStore
import com.tvguide.app.data.local.DataStoreNotifiedEpisodes
import com.tvguide.app.data.local.DataStorePendingAlerts
import com.tvguide.app.data.local.DataStoreUserPreferencesStore
import com.tvguide.app.data.local.DataStoreWatchedEpisodes
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.data.local.db.AppDatabase
import com.tvguide.app.data.local.db.MIGRATION_1_2
import com.tvguide.app.data.local.db.MIGRATION_2_3
import com.tvguide.app.data.local.db.MIGRATION_3_4
import com.tvguide.app.data.local.db.MIGRATION_4_5
import com.tvguide.app.data.local.db.MIGRATION_5_6
import com.tvguide.app.data.local.db.MIGRATION_6_7
import com.tvguide.app.data.local.db.MIGRATION_7_8
import com.tvguide.app.data.local.db.RoomRuntimeSink
import com.tvguide.app.data.local.DataStoreRuntimeTopUpState
import com.tvguide.app.domain.watchlist.RuntimeBackfill
import com.tvguide.app.domain.watchlist.RuntimeTopUpRunner
import com.tvguide.app.data.local.db.RoomCollectionStore
import com.tvguide.app.data.local.db.RoomCreditsStore
import com.tvguide.app.data.local.db.RoomScanLog
import com.tvguide.app.data.local.db.RoomServiceCache
import com.tvguide.app.data.local.db.RoomTasteStore
import com.tvguide.app.data.local.db.RoomTitleCache
import com.tvguide.app.data.local.db.RoomTitleDetailsStore
import com.tvguide.app.data.local.db.RoomWatchLaterStore
import com.tvguide.app.data.remote.CinemetaDetailsSource
import com.tvguide.app.data.remote.CinemetaRemote
import com.tvguide.app.data.remote.CinemetaSearchSource
import com.tvguide.app.data.remote.CinemetaService
import com.tvguide.app.data.remote.RemoteTitleDetails
import com.tvguide.app.data.remote.RetryOnRateLimitInterceptor
import com.tvguide.app.data.remote.TvMazeRemote
import com.tvguide.app.data.remote.TvMazeSearchSource
import com.tvguide.app.data.remote.TvMazeService
import com.tvguide.app.data.remote.UserAgentInterceptor
import com.tvguide.app.data.remote.cinemeta.CinemetaTopSource
import com.tvguide.app.data.remote.tvmaze.TvMazeCastSource
import com.tvguide.app.data.remote.tvmaze.TvMazeCreditsSource
import com.tvguide.app.data.remote.tvmaze.TvMazeEpisodeSource
import com.tvguide.app.data.remote.wikidata.RetrofitWikidataApi
import com.tvguide.app.data.remote.wikidata.RetrofitWikidataSearchApi
import com.tvguide.app.data.remote.wikidata.WikidataLanguageSource
import com.tvguide.app.data.remote.wikidata.WikidataMovieCreditsSource
import com.tvguide.app.data.remote.wikidata.WikidataSearchService
import com.tvguide.app.data.remote.wikidata.WikidataService
import com.tvguide.app.data.system.AndroidNetworkStatus
import com.tvguide.app.data.system.CacheExportFileWriter
import com.tvguide.app.data.system.ContentResolverFileReader
import com.tvguide.app.data.system.PickedFileReader
import com.tvguide.app.domain.cast.CastCreditsRepository
import com.tvguide.app.domain.cast.FilmographySource
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.detail.TitleDetailsRepository
import com.tvguide.app.domain.episodes.EpisodeInfoProvider
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.exchange.ExportFileWriter
import com.tvguide.app.domain.exchange.LastExportStore
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.exchange.ListsTransfer
import com.tvguide.app.domain.network.MobileDataAwareNetwork
import com.tvguide.app.domain.network.MobileDataNotice
import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.domain.notify.PendingAlerts
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.EnglishOnlyCatalogSource
import com.tvguide.app.domain.scan.EnglishOnlyPageSource
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.scan.ResolverServiceEnricher
import com.tvguide.app.domain.scan.ScanTitles
import com.tvguide.app.domain.scan.ServiceEnricher
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.scan.TitleScanner
import com.tvguide.app.domain.scan.TopPager
import com.tvguide.app.domain.scan.WifiMonitor
import com.tvguide.app.domain.search.MovieLanguageSource
import com.tvguide.app.domain.search.OnlineSearch
import com.tvguide.app.domain.search.TitleSearch
import com.tvguide.app.domain.search.TitleSearcher
import com.tvguide.app.domain.service.ServiceResolver
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import com.tvguide.app.domain.widget.LikedEpisodesSaver
import com.tvguide.app.domain.widget.LiveWidgetContent
import com.tvguide.app.domain.widget.WidgetItemsProvider
import com.tvguide.app.domain.widget.WidgetRefreshSignal
import com.tvguide.app.domain.widget.WidgetRefreshWatcher
import com.tvguide.app.domain.widget.WidgetRefreshingScanner
import com.tvguide.app.domain.widget.WidgetUpdater
import com.tvguide.app.util.RandomSource
import com.tvguide.app.widget.GlanceWidgetUpdater
import com.tvguide.app.work.WorkManagerAlertRescheduler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "tv_guide_preferences")

/** Tells Hilt how to build every long-lived object of the app (one place to read the wiring). */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    private const val TVMAZE_URL = "https://api.tvmaze.com/"
    private const val CINEMETA_URL = "https://v3-cinemeta.strem.io/"
    private const val WIKIDATA_URL = "https://query.wikidata.org/"
    private const val WIKIDATA_SEARCH_URL = "https://www.wikidata.org/"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) TVGuide"

    /** Hosts that get their own User-Agent: Wikidata wants a descriptive one with contact-like information. */
    internal val userAgentsByHost = mapOf(
        "query.wikidata.org" to "TVGuide/1.0 (personal app)",
        "www.wikidata.org" to "TVGuide/1.0 (personal app)",
    )
    private const val RATE_LIMIT_WAIT_MILLIS = 1_000L

    @Provides @Singleton fun clock(): Clock = Clock.systemDefaultZone()

    @Provides @Singleton fun randomSource(): RandomSource = RandomSource.Default

    // ---- storage ----
    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.appDataStore

    @Provides @Singleton
    fun userPreferences(dataStore: DataStore<Preferences>): UserPreferencesStore = DataStoreUserPreferencesStore(dataStore)

    @Provides @Singleton
    fun notifiedEpisodes(dataStore: DataStore<Preferences>): NotifiedEpisodes = DataStoreNotifiedEpisodes(dataStore)

    @Provides @Singleton
    fun alertRescheduler(@ApplicationContext context: Context, clock: Clock): AlertRescheduler =
        WorkManagerAlertRescheduler(context, clock)

    @Provides @Singleton
    fun pendingAlerts(dataStore: DataStore<Preferences>): PendingAlerts = DataStorePendingAlerts(dataStore)

    @Provides
    @Singleton
    fun watchedEpisodes(dataStore: DataStore<Preferences>): WatchedEpisodes = DataStoreWatchedEpisodes(dataStore)

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "tv_guide.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()

    @Provides @Singleton
    fun taste(db: AppDatabase, clock: Clock): TasteRepository =
        TasteRepository(RoomTasteStore(db.tasteDao()), clock)

    @Provides @Singleton
    fun watchLater(db: AppDatabase, clock: Clock): WatchLaterRepository =
        WatchLaterRepository(RoomWatchLaterStore(db.watchLaterDao()), clock)

    @Provides @Singleton
    fun collections(db: AppDatabase, clock: Clock): CollectionRepository =
        CollectionRepository(RoomCollectionStore(db.collectionDao()), clock)

    @Provides @Singleton
    fun listsTransfer(
        taste: TasteRepository,
        watchLater: WatchLaterRepository,
        collections: CollectionRepository,
        clock: Clock,
    ): ListsTransfer = ListsTransfer(taste, watchLater, collections, clock)

    @Provides @Singleton
    fun lastExportStore(dataStore: DataStore<Preferences>): LastExportStore = DataStoreLastExportStore(dataStore)

    @Provides @Singleton
    fun exportFileWriter(@ApplicationContext context: Context): ExportFileWriter = CacheExportFileWriter(context)

    @Provides @Singleton
    fun pickedFileReader(@ApplicationContext context: Context): PickedFileReader = ContentResolverFileReader(context)

    @Provides @Singleton
    fun listsExporter(transfer: ListsTransfer, writer: ExportFileWriter, lastExport: LastExportStore, clock: Clock): ListsExporter =
        ListsExporter(transfer, writer, lastExport, clock)

    @Provides @Singleton
    fun titleCache(db: AppDatabase): TitleCache = RoomTitleCache(db.cachedTitleDao())

    // ---- network ----
    /**
     * The one HTTP client for all services: normal User-Agent, and one retry after a 429 (rate limit).
     * A plain function on purpose, so a unit test can check the real wiring without Hilt.
     */
    @Provides @Singleton
    fun httpClient(): OkHttpClient = buildHttpClient(RATE_LIMIT_WAIT_MILLIS)

    /** Same client with a chosen wait after a 429; tests can pass a tiny value. */
    fun buildHttpClient(rateLimitWaitMillis: Long): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(UserAgentInterceptor(USER_AGENT, userAgentsByHost))
        .addInterceptor(RetryOnRateLimitInterceptor(rateLimitWaitMillis))
        .build()

    private fun retrofit(client: OkHttpClient, baseUrl: String): Retrofit =
        Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(ScalarsConverterFactory.create()).build()

    @Provides @Singleton
    fun tvMaze(client: OkHttpClient) = TvMazeRemote(retrofit(client, TVMAZE_URL).create(TvMazeService::class.java))

    @Provides @Singleton
    fun cinemeta(client: OkHttpClient) = CinemetaRemote(retrofit(client, CINEMETA_URL).create(CinemetaService::class.java))

    @Provides @Singleton
    fun movieLanguages(client: OkHttpClient): MovieLanguageSource =
        WikidataLanguageSource(RetrofitWikidataApi(retrofit(client, WIKIDATA_URL).create(WikidataService::class.java)))

    @Provides @Singleton
    fun episodeSource(tvMaze: TvMazeRemote): EpisodeSource = TvMazeEpisodeSource(tvMaze, tvMaze)

    /** One shared "what is new / upcoming" worker for Home and the Liked and Watch later pages: one request per show and day, Wi-Fi only. */
    @Provides @Singleton
    fun episodeInfoProvider(episodes: EpisodeSource, network: NetworkStatus, clock: Clock) =
        EpisodeInfoProvider(episodes, network, clock)

    /** Browse rows: Cinemeta "top" lists, English titles only. */
    @Provides @Singleton
    fun catalogSource(cinemeta: CinemetaRemote, movieLanguages: MovieLanguageSource): CatalogSource =
        EnglishOnlyCatalogSource(CinemetaTopSource(cinemeta), movieLanguages)

    /** Lazy loading of See all (Top): the same Cinemeta lists page by page, English titles only. */
    @Provides @Singleton
    fun topPager(
        cinemeta: CinemetaRemote,
        movieLanguages: MovieLanguageSource,
        serviceEnricher: ServiceEnricher,
        cache: TitleCache,
        network: NetworkStatus,
        clock: Clock,
    ) = TopPager(EnglishOnlyPageSource(CinemetaTopSource(cinemeta), movieLanguages), serviceEnricher, cache, network, clock)

    @Provides @Singleton
    fun titleSearcher(
        cinemeta: CinemetaRemote,
        tvMaze: TvMazeRemote,
        movieLanguages: MovieLanguageSource,
        network: NetworkStatus,
    ): TitleSearcher = TitleSearch(
        OnlineSearch(CinemetaSearchSource(cinemeta), TvMazeSearchSource(tvMaze), CinemetaDetailsSource(cinemeta), movieLanguages),
        network,
    )

    @Provides @Singleton
    fun serviceEnricher(tvMaze: TvMazeRemote, db: AppDatabase): ServiceEnricher =
        ResolverServiceEnricher(ServiceResolver(tvMaze, RoomServiceCache(db.serviceLookupDao())))

    @Provides @Singleton
    fun androidNetworkStatus(@ApplicationContext context: Context) = AndroidNetworkStatus(context)

    /** What loading and scanning code sees: Wi-Fi, or anywhere when "Always use mobile data" is on. */
    @Provides @Singleton
    fun mobileDataAwareNetwork(network: AndroidNetworkStatus, preferences: UserPreferencesStore) =
        MobileDataAwareNetwork(network, network, preferences)

    @Provides @Singleton
    fun networkStatus(network: MobileDataAwareNetwork): NetworkStatus = network

    /** The live "may I load?" state (detail screen trailer button, See all lists). */
    @Provides @Singleton
    fun wifiMonitor(network: MobileDataAwareNetwork): WifiMonitor = network

    /** The "Using mobile data" notice needs the REAL Wi-Fi state, so it does not use the two above. */
    @Provides @Singleton
    fun mobileDataNotice(network: AndroidNetworkStatus, preferences: UserPreferencesStore) = MobileDataNotice(preferences, network)

    /** Detail screen data: Cinemeta + TVmaze online, a saved copy in Room, Wi-Fi only. */
    @Provides @Singleton
    fun titleDetails(
        cinemeta: CinemetaRemote,
        tvMaze: TvMazeRemote,
        episodes: EpisodeSource,
        db: AppDatabase,
        network: NetworkStatus,
        clock: Clock,
    ) = TitleDetailsRepository(
        RemoteTitleDetails(cinemeta, tvMaze, episodes, TvMazeCastSource(tvMaze, tvMaze)),
        RoomTitleDetailsStore(db.titleDetailsDao()),
        network,
        clock,
        RoomRuntimeSink(db),
    )

    /** The one-off runtime top-up that list pages start (Wi-Fi only, once). */
    @Provides @Singleton
    fun runtimeBackfill(
        cinemeta: CinemetaRemote,
        tvMaze: TvMazeRemote,
        episodes: EpisodeSource,
        db: AppDatabase,
        dataStore: DataStore<Preferences>,
        network: NetworkStatus,
        taste: TasteRepository,
        watchLater: WatchLaterRepository,
        cache: TitleCache,
    ): RuntimeBackfill = RuntimeTopUpRunner(
        tracked = {
            (taste.snapshot().map { it.title } + watchLater.snapshot().map { it.title }).distinctBy { it.id }
        },
        cached = { TitleKind.entries.flatMap { cache.load(it) } },
        remote = RemoteTitleDetails(cinemeta, tvMaze, episodes, TvMazeCastSource(tvMaze, tvMaze)),
        sink = RoomRuntimeSink(db),
        state = DataStoreRuntimeTopUpState(dataStore),
        network = network,
    )

    /** Cast page: TV credits from TVmaze, movie credits from Wikidata, saved per person in Room, Wi-Fi only. */
    @Provides @Singleton
    fun castCredits(
        tvMaze: TvMazeRemote,
        client: OkHttpClient,
        db: AppDatabase,
        network: NetworkStatus,
        clock: Clock,
    ) = CastCreditsRepository(
        FilmographySource(
            TvMazeCreditsSource(tvMaze),
            WikidataMovieCreditsSource(
                RetrofitWikidataSearchApi(retrofit(client, WIKIDATA_SEARCH_URL).create(WikidataSearchService::class.java)),
                RetrofitWikidataApi(retrofit(client, WIKIDATA_URL).create(WikidataService::class.java)),
            ),
        ),
        RoomCreditsStore(db.personCreditsDao()),
        network,
        clock,
    )

    // ---- scanning and notifications ----
    @Provides @Singleton
    fun titleScanner(
        source: CatalogSource,
        cache: TitleCache,
        db: AppDatabase,
        network: NetworkStatus,
        clock: Clock,
        serviceEnricher: ServiceEnricher,
        likedEpisodesSaver: LikedEpisodesSaver,
        widgetUpdater: WidgetUpdater,
        appScope: AppScope,
    ): TitleScanner = WidgetRefreshingScanner(
        ScanTitles(source, cache, RoomScanLog(db.scanLogDao()), network, clock, serviceEnricher),
        likedEpisodesSaver,
        widgetUpdater,
        appScope.scope,
    )

    // ---- home screen widget ----
    /** Work that must outlive any screen (widget refresh after a scan, the like and watched watcher). */
    @Provides @Singleton
    fun appScope(): AppScope {
        // An uncaught error in background widget work must never crash the app; the widget just keeps its old content.
        val ignoreErrors = CoroutineExceptionHandler { _, _ -> }
        return AppScope(CoroutineScope(SupervisorJob() + Dispatchers.Default + ignoreErrors))
    }

    @Provides @Singleton
    fun widgetUpdater(@ApplicationContext context: Context, signal: WidgetRefreshSignal): WidgetUpdater =
        GlanceWidgetUpdater(context, signal)

    @Provides @Singleton
    fun widgetRefreshSignal() = WidgetRefreshSignal()

    @Provides @Singleton
    fun liveWidgetContent(provider: WidgetItemsProvider, signal: WidgetRefreshSignal) = LiveWidgetContent(provider, signal)

    /** Saves the episodes of Liked shows (the widget reads Room only); used by the scan and the new-episode check. */
    @Provides @Singleton
    fun likedEpisodesSaver(taste: TasteRepository, episodes: EpisodeSource, db: AppDatabase, network: NetworkStatus) =
        LikedEpisodesSaver(taste, episodes, RoomTitleDetailsStore(db.titleDetailsDao()), network)

    @Provides @Singleton
    fun widgetItemsProvider(taste: TasteRepository, db: AppDatabase, watched: WatchedEpisodes, clock: Clock) =
        WidgetItemsProvider(taste, RoomTitleDetailsStore(db.titleDetailsDao()), watched, clock)

    @Provides @Singleton
    fun widgetRefreshWatcher(taste: TasteRepository, watched: WatchedEpisodes, updater: WidgetUpdater, saver: LikedEpisodesSaver) =
        WidgetRefreshWatcher(taste, watched, updater, saver)

    @Provides
    fun newEpisodeJob(
        taste: TasteRepository,
        episodes: EpisodeSource,
        notified: NotifiedEpisodes,
        pending: PendingAlerts,
        network: NetworkStatus,
        clock: Clock,
    ) = NewEpisodeJob(NewEpisodeChecker(taste, episodes, notified, clock), network, pending, taste)
}
