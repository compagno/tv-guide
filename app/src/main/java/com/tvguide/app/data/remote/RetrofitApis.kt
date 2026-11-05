package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.cinemeta.CinemetaApi
import com.tvguide.app.data.remote.tvmaze.TvMazeApi
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.scan.CatalogSource
import com.tvguide.app.domain.scan.ScanRequest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Retrofit description of the TVmaze calls we use. Answers are raw JSON text, parsed by [com.tvguide.app.data.remote.tvmaze.TvMazeParser]. */
interface TvMazeService {
    @GET("shows")
    suspend fun shows(@Query("page") page: Int): String

    @GET("shows/{id}/episodes")
    suspend fun episodes(@Path("id") showId: Long): String
}

/** Retrofit description of the Cinemeta calls we use. */
interface CinemetaService {
    @GET("catalog/movie/top.json")
    suspend fun top(): String

    @GET("catalog/movie/top/genre={genre}.json")
    suspend fun topByGenre(@Path("genre") genre: String): String
}

/**
 * TVmaze lists shows oldest first (page 0 = oldest). We want the newest shows, so logical page 0 is
 * the LAST TVmaze page, logical page 1 the one before it, and so on.
 */
class RetrofitTvMazeApi(private val service: TvMazeService) : TvMazeApi {
    private val lastPageLock = Mutex()
    private var lastPage: Int? = null

    override suspend fun showsPage(page: Int): String {
        val tvMazePage = findLastPage() - page
        if (tvMazePage < 0) return EMPTY_ARRAY
        return fetchPageOrNull(tvMazePage) ?: EMPTY_ARRAY
    }

    override suspend fun episodes(showId: Long): String = service.episodes(showId)

    /** TVmaze answers 404 for pages beyond the last one; find the last existing page by doubling, then bisecting. */
    private suspend fun findLastPage(): Int = lastPageLock.withLock {
        lastPage ?: searchLastPage().also { lastPage = it }
    }

    private suspend fun searchLastPage(): Int {
        var low = 0 // a page known to exist
        var high = 1
        while (fetchPageOrNull(high) != null) {
            low = high
            high *= 2
        }
        // low exists, high does not
        while (high - low > 1) {
            val middle = (low + high) / 2
            if (fetchPageOrNull(middle) != null) low = middle else high = middle
        }
        return low
    }

    private suspend fun fetchPageOrNull(page: Int): String? = try {
        service.shows(page)
    } catch (notFound: HttpException) {
        if (notFound.code() == 404) null else throw notFound
    }

    private companion object {
        const val EMPTY_ARRAY = "[]"
    }
}

/** Cinemeta calls: the general "top" list or one genre. */
class RetrofitCinemetaApi(private val service: CinemetaService) : CinemetaApi {
    override suspend fun topMovies(genre: String?): String =
        if (genre == null) service.top() else service.topByGenre(genre)
}

/** Sends TV requests to TVmaze and movie requests to Cinemeta. */
class RoutingCatalogSource(
    private val tvSource: CatalogSource,
    private val movieSource: CatalogSource,
) : CatalogSource {
    override suspend fun fetch(request: ScanRequest): List<Title> = when (request) {
        is ScanRequest.TvService -> tvSource.fetch(request)
        is ScanRequest.MovieGenre, ScanRequest.MovieTop -> movieSource.fetch(request)
    }
}

/**
 * TVmaze allows about 20 calls per 10 seconds and answers 429 when we are too fast.
 * On 429 we wait a moment and try once more.
 */
class RetryOnRateLimitInterceptor(private val waitMillis: Long = 1_500) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val first = chain.proceed(chain.request())
        if (first.code != 429) return first
        first.close()
        Thread.sleep(waitMillis)
        return chain.proceed(chain.request())
    }
}
