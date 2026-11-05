package com.tvguide.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.tvguide.app.data.local.DataStoreNotifiedEpisodes
import com.tvguide.app.data.local.DataStoreUserPreferencesStore
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.data.local.db.AppDatabase
import com.tvguide.app.data.local.db.MIGRATION_1_2
import com.tvguide.app.data.local.db.RoomFavouritesStore
import com.tvguide.app.data.local.db.RoomScanLog
import com.tvguide.app.data.local.db.RoomTitleCache
import com.tvguide.app.data.remote.CinemetaService
import com.tvguide.app.data.remote.RetrofitCinemetaApi
import com.tvguide.app.data.remote.RetrofitTvMazeApi
import com.tvguide.app.data.remote.RetryOnRateLimitInterceptor
import com.tvguide.app.data.remote.RoutingCatalogSource
import com.tvguide.app.data.remote.TvMazeService
import com.tvguide.app.data.remote.cinemeta.CinemetaCatalogSource
import com.tvguide.app.data.remote.tvmaze.TvMazeCatalogSource
import com.tvguide.app.data.remote.tvmaze.TvMazeEpisodeSource
import com.tvguide.app.data.system.AndroidNetworkStatus
import com.tvguide.app.domain.episodes.EpisodeSource
import com.tvguide.app.domain.favourites.FavouritesRepository
import com.tvguide.app.domain.notify.NewEpisodeChecker
import com.tvguide.app.domain.notify.NewEpisodeJob
import com.tvguide.app.domain.notify.NotifiedEpisodes
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.NetworkStatus
import com.tvguide.app.domain.scan.ScanTitles
import com.tvguide.app.domain.scan.TitleScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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

    @Provides @Singleton fun clock(): Clock = Clock.systemDefaultZone()

    // ---- storage ----
    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.appDataStore

    @Provides @Singleton
    fun userPreferences(dataStore: DataStore<Preferences>): UserPreferencesStore = DataStoreUserPreferencesStore(dataStore)

    @Provides @Singleton
    fun notifiedEpisodes(dataStore: DataStore<Preferences>): NotifiedEpisodes = DataStoreNotifiedEpisodes(dataStore)

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "tv_guide.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides @Singleton
    fun favourites(db: AppDatabase, clock: Clock): FavouritesRepository =
        FavouritesRepository(RoomFavouritesStore(db.favouriteDao()), clock)

    // ---- network ----
    @Provides @Singleton
    fun httpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(RetryOnRateLimitInterceptor())
        .build()

    private fun retrofit(client: OkHttpClient, baseUrl: String): Retrofit =
        Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(ScalarsConverterFactory.create()).build()

    @Provides @Singleton
    fun tvMazeApi(client: OkHttpClient) = RetrofitTvMazeApi(retrofit(client, TVMAZE_URL).create(TvMazeService::class.java))

    @Provides @Singleton
    fun episodeSource(api: RetrofitTvMazeApi): EpisodeSource = TvMazeEpisodeSource(api)

    @Provides @Singleton
    fun catalogSource(client: OkHttpClient, tvMaze: RetrofitTvMazeApi): CatalogSource {
        val cinemeta = RetrofitCinemetaApi(retrofit(client, CINEMETA_URL).create(CinemetaService::class.java))
        return RoutingCatalogSource(TvMazeCatalogSource(tvMaze), CinemetaCatalogSource(cinemeta))
    }

    @Provides @Singleton
    fun networkStatus(@ApplicationContext context: Context): NetworkStatus = AndroidNetworkStatus(context)

    // ---- scanning and notifications ----
    @Provides @Singleton
    fun titleScanner(source: CatalogSource, db: AppDatabase, network: NetworkStatus, clock: Clock): TitleScanner =
        ScanTitles(source, RoomTitleCache(db.cachedTitleDao()), RoomScanLog(db.scanLogDao()), network, clock)

    @Provides
    fun newEpisodeJob(
        favourites: FavouritesRepository,
        episodes: EpisodeSource,
        notified: NotifiedEpisodes,
        network: NetworkStatus,
        clock: Clock,
    ) = NewEpisodeJob(NewEpisodeChecker(favourites, episodes, notified, clock), network)
}
