package com.tvguide.app.domain.episodes

import com.tvguide.app.domain.model.Episode
import com.tvguide.app.domain.model.EpisodeInfo
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.model.UpcomingEpisode
import com.tvguide.app.domain.scan.NetworkStatus
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The one place that works out new / recent / upcoming episodes of a show, shared by Home and the Liked and Watch later pages so a show
 * is requested at most once per day. Wi-Fi only: off Wi-Fi nothing is requested and only what was found earlier
 * today is used (otherwise [EpisodeInfo.NONE]). Safe to call from several coroutines at once.
 */
class EpisodeInfoProvider(
    private val episodes: EpisodeSource,
    private val network: NetworkStatus,
    private val clock: Clock,
) {
    private val found = ConcurrentHashMap<Pair<String, LocalDate>, EpisodeInfo>()

    /** Episode info of [title] as of today; movies and any problem give [EpisodeInfo.NONE]. */
    suspend fun infoFor(title: Title): EpisodeInfo {
        if (title.kind != TitleKind.TV) return EpisodeInfo.NONE
        val today = LocalDate.now(clock)
        val key = title.id to today
        found[key]?.let { return it }
        if (!network.isOnWifi()) return EpisodeInfo.NONE // not remembered, so Wi-Fi coming back fetches
        return try {
            EpisodeInfoResolver.resolve(episodes.episodes(title), today).also { found[key] = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            EpisodeInfo.NONE // not remembered, so the next ask tries again
        }
    }

    /** What was already found today for [title], or null. Never waits and never uses the network. */
    fun cachedInfoFor(title: Title): EpisodeInfo? =
        if (title.kind != TitleKind.TV) EpisodeInfo.NONE else found[title.id to LocalDate.now(clock)]

    /** Forgets everything (after a finished scan is a good moment to look at episodes again). */
    fun clear() {
        found.clear()
    }
}

/** Loads the episode list of a show (TVmaze). Movies return an empty list. */
interface EpisodeSource {
    suspend fun episodes(title: Title): List<Episode>
}

/** Works out "new", "recent" and "upcoming" from an episode list. */
object EpisodeInfoResolver {
    /** An episode counts as new if it aired within this many days before today (inclusive). */
    const val NEW_WINDOW_DAYS = 7L

    /** Aired after the new window but within this many days (inclusive) = recent. Older = nothing. */
    const val RECENT_WINDOW_DAYS = 30L

    private data class Dated(val season: Int, val number: Int, val date: LocalDate)

    private val OLDEST_FIRST = compareBy<Dated>({ it.date }, { it.season }, { it.number })

    /**
     * New = latest episode aired today or within the new window; Recent = the latest one when it is
     * older than that but within the recent window; Upcoming = earliest episode after today.
     */
    fun resolve(episodes: List<Episode>, today: LocalDate): EpisodeInfo {
        val dated = episodes.mapNotNull { e -> e.airdate?.let { Dated(e.season, e.number, it) } }
        val latestAired = dated.filter { !it.date.isAfter(today) }.maxWithOrNull(OLDEST_FIRST)
        val nextUp = dated.filter { it.date.isAfter(today) }.minWithOrNull(OLDEST_FIRST)

        val ageInDays = latestAired?.let { ChronoUnit.DAYS.between(it.date, today) }
        val newEpisode = latestAired?.takeIf { ageInDays!! <= NEW_WINDOW_DAYS }?.let { EpisodeRef(it.season, it.number) }
        val recent = latestAired
            ?.takeIf { newEpisode == null && ageInDays!! <= RECENT_WINDOW_DAYS }
            ?.let { EpisodeRef(it.season, it.number) }
        val upcoming = nextUp?.let { UpcomingEpisode(EpisodeRef(it.season, it.number), it.date) }
        return EpisodeInfo(newEpisode = newEpisode, upcoming = upcoming, recentEpisode = recent, latestAiredDate = latestAired?.date)
    }
}

/** Kind of an episode line, so the UI can colour it (amber, grey, blue, muted). */
enum class EpisodeLineKind { NEW, RECENT, UPCOMING, NONE }

/** One line of episode text. */
data class EpisodeLine(val kind: EpisodeLineKind, val text: String, val watched: Boolean = false)

/** Badge drawn on a poster card or hero: amber NEW or grey RECENT, with the short episode label. */
data class CardBadge(val kind: EpisodeLineKind, val label: String, val watched: Boolean = false)

/** Turns [EpisodeInfo] into the text shown on the Liked and Watch later pages and badges. */
object EpisodeInfoFormatter {
    private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    /** Short badge label, e.g. "S3 E4". */
    fun badge(ref: EpisodeRef): String = "S${ref.season} E${ref.number}"

    /**
     * Card badge: "NEW S3 E4" (amber, dimmer when [newEpisodeWatched]) or "RECENT S3 E12" (grey); null when neither
     * applies. The flag only matters for a NEW episode.
     */
    fun cardBadge(info: EpisodeInfo, newEpisodeWatched: Boolean = false): CardBadge? = when {
        info.newEpisode != null -> CardBadge(EpisodeLineKind.NEW, "NEW ${badge(info.newEpisode)}", newEpisodeWatched)
        info.recentEpisode != null -> CardBadge(EpisodeLineKind.RECENT, "RECENT ${badge(info.recentEpisode)}")
        else -> null
    }

    /** Lines for a Liked or Watch later card; the NEW line is marked watched when [newEpisodeWatched]. Never empty: falls back to a single NONE line. */
    fun lines(info: EpisodeInfo, newEpisodeWatched: Boolean = false): List<EpisodeLine> {
        val lines = buildList {
            info.newEpisode?.let {
                val watchedSuffix = if (newEpisodeWatched) " - watched" else ""
                add(EpisodeLine(EpisodeLineKind.NEW, "New episode: ${spelledOut(it)}$watchedSuffix", newEpisodeWatched))
            }
            info.recentEpisode?.let { add(EpisodeLine(EpisodeLineKind.RECENT, "Recent episode: ${spelledOut(it)}")) }
            info.upcoming?.let {
                val day = DAY_FORMAT.format(it.date)
                add(EpisodeLine(EpisodeLineKind.UPCOMING, "Coming soon: $day – ${spelledOut(it.ref)}"))
            }
        }
        return lines.ifEmpty { listOf(EpisodeLine(EpisodeLineKind.NONE, "No new or upcoming episodes known")) }
    }

    private fun spelledOut(ref: EpisodeRef) = "Season ${ref.season}, Episode ${ref.number}"
}
