package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.notify.AlertSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import com.tvguide.app.domain.tracking.TrackingList
import com.tvguide.app.domain.watchlist.WatchlistSort
import java.time.LocalTime

/**
 * What is remembered between app launches: the current section and the filter selection. An older app version also
 * stored "my_list_mode"; that value is simply ignored.
 */
data class UserPreferences(
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
    /** True once the one-time "Like a title" hint on the hero was dismissed or the user liked something. */
    val likeHintDone: Boolean = false,
    /** How the Collections page is sorted. */
    val collectionSort: CollectionSort = CollectionSort.LAST_ADDED,
    /** Settings page: load and scan over mobile data when there is no Wi-Fi. Off by default. */
    val useMobileData: Boolean = false,
    /** Settings page: the bottom bar is only on Home; elsewhere it is revealed on demand. Off by default. */
    val autoHideBottomBar: Boolean = false,
    /** The owner tapped the X on the "Using mobile data" notice; it stays hidden until Wi-Fi availability changes. */
    val mobileDataNoticeDismissed: Boolean = false,
    /** Settings > Alerts: the phone-local time of day when the held new-episode notification is posted. */
    val notificationTime: LocalTime = AlertSchedule.DEFAULT_TIME,
    /** Settings > Appearance: accent colour and background. */
    val appearance: Appearance = Appearance.DEFAULT,
    /** Sort of each list page; a page that is missing here uses smart order. */
    val watchlistSorts: Map<TrackingList, WatchlistSort> = emptyMap(),
    /** Genre selection per list page and section; a missing entry means no genre is selected. */
    val watchlistGenreSelections: Map<Pair<TrackingList, TitleKind>, Set<String>> = emptyMap(),
) {
    /** The sort of a list page (shared by TV and Movies). */
    fun watchlistSort(page: TrackingList): WatchlistSort = watchlistSorts[page] ?: WatchlistSort.SMART

    /** The selected genres of a list page in one section. */
    fun watchlistGenres(page: TrackingList, kind: TitleKind): Set<String> = watchlistGenreSelections[page to kind].orEmpty()
}

/** Persistence of [UserPreferences]. */
interface UserPreferencesStore {
    val preferences: Flow<UserPreferences>

    /**
     * The section known right now, available without waiting for [preferences]. Screens use it as their first
     * value so the TV Shows | Movies toggle does not start on TV and then slide to Movies.
     */
    val lastKnownKind: TitleKind
    suspend fun setKind(kind: TitleKind)
    suspend fun setFilters(filters: Filters)

    /** Remembers for good that the first-like hint is finished. */
    suspend fun markLikeHintDone()

    /** Remembers how the Collections page is sorted. */
    suspend fun setCollectionSort(sort: CollectionSort)

    /**
     * True when the owner allows mobile data. Available without waiting for [preferences] (read once when the store is
     * created), because background work asks for it right after the process starts.
     */
    val mobileDataAllowed: Boolean

    /** Settings page: "Always use mobile data when Wi-Fi is unavailable". */
    suspend fun setUseMobileData(enabled: Boolean)

    /** Settings page: "Auto-hide bottom bar when not on Home". */
    suspend fun setAutoHideBottomBar(enabled: Boolean)

    /** The X on the mobile-data notice was tapped. */
    suspend fun dismissMobileDataNotice()

    /**
     * Tells the store the current Wi-Fi availability. When it differs from the last one seen (even from before a
     * restart) the notice dismissal is cleared. The very first sighting changes nothing.
     */
    suspend fun noteWifiState(onWifi: Boolean)

    /** The saved appearance, available without waiting for [preferences], so the first frame already has the right colours. */
    val lastKnownAppearance: Appearance

    /** Saves the time of day when the new-episode notification is posted. */
    suspend fun setNotificationTime(time: LocalTime)

    /** Saves the accent colour and background. */
    suspend fun setAppearance(appearance: Appearance)

    /** Saves the sort of a list page (Watch later or Liked); TV and Movies share it. */
    suspend fun setWatchlistSort(page: TrackingList, sort: WatchlistSort)

    /** Saves the genre selection of a list page in one section; an empty set clears it. */
    suspend fun setWatchlistGenres(page: TrackingList, kind: TitleKind, genres: Set<String>)
}

/** DataStore-backed implementation. Unknown stored values are ignored instead of crashing. */
class DataStoreUserPreferencesStore(private val dataStore: DataStore<Preferences>) : UserPreferencesStore {
    private val kindKey = stringPreferencesKey("section_kind")
    private val servicesKey = stringSetPreferencesKey("filter_services")
    private val genresKey = stringSetPreferencesKey("filter_genres")
    private val showDislikedKey = booleanPreferencesKey("filter_show_disliked")
    private val likeHintDoneKey = booleanPreferencesKey("like_hint_done")
    private val collectionSortKey = stringPreferencesKey("collections_sort")
    private val useMobileDataKey = booleanPreferencesKey("use_mobile_data")
    private val autoHideBottomBarKey = booleanPreferencesKey("auto_hide_bottom_bar")
    private val noticeDismissedKey = booleanPreferencesKey("mobile_data_notice_dismissed")
    private val lastSeenWifiKey = booleanPreferencesKey("last_seen_wifi")
    private val notificationMinutesKey = intPreferencesKey("notification_minutes")
    private val accentKey = stringPreferencesKey("appearance_accent")
    private val backgroundKey = stringPreferencesKey("appearance_background")
    private val customColorKey = stringPreferencesKey("appearance_custom_hex")
    private val newLabelKey = stringPreferencesKey("colour_new_label")

    /** Only Watch later and Liked have the tools; the other pages get no key. */
    private fun pageKeyName(page: TrackingList): String = if (page == TrackingList.WATCH_LATER) "watch_later" else "liked"

    private fun watchlistSortKey(page: TrackingList) = stringPreferencesKey("watchlist_sort_" + pageKeyName(page))

    private fun watchlistGenresKey(page: TrackingList, kind: TitleKind) =
        stringSetPreferencesKey("watchlist_genres_" + pageKeyName(page) + "_" + kind.name.lowercase())

    private val watchlistPages = listOf(TrackingList.WATCH_LATER, TrackingList.FAVOURITES)

    /** Storage key of each configurable colour, e.g. `colour_like`. */
    private fun colourKey(kind: ColourKind) = stringPreferencesKey("colour_" + kind.name.lowercase())

    /**
     * Read once when the store is created (a tiny file, so the wait is short) and then kept up to date, so every
     * screen can show the saved section in its first frame. The read runs once, on the thread that first injects
     * the store. If the file cannot be read, it falls back to TV (the same default as an empty store).
     */
    private val savedAtStart: Preferences = readSavedOnce(dataStore)

    @Volatile
    override var lastKnownKind: TitleKind = readKind(savedAtStart)
        private set

    @Volatile
    override var mobileDataAllowed: Boolean = savedAtStart[useMobileDataKey] ?: false
        private set

    @Volatile
    override var lastKnownAppearance: Appearance = readAppearance(savedAtStart)
        private set

    override val preferences: Flow<UserPreferences> = dataStore.data.map { stored ->
        UserPreferences(
            kind = readKind(stored).also { lastKnownKind = it },
            filters = Filters(
                services = stored[servicesKey].orEmpty().mapNotNull { name -> Service.entries.firstOrNull { it.name == name } }.toSet(),
                genres = stored[genresKey].orEmpty(),
                showDisliked = stored[showDislikedKey] ?: false,
            ),
            likeHintDone = stored[likeHintDoneKey] ?: false,
            collectionSort = CollectionSort.entries.firstOrNull { it.name == stored[collectionSortKey] } ?: CollectionSort.LAST_ADDED,
            // Side effect on purpose: keeps the cold-readable [mobileDataAllowed] in step with the saved value.
            useMobileData = (stored[useMobileDataKey] ?: false).also { mobileDataAllowed = it },
            autoHideBottomBar = stored[autoHideBottomBarKey] ?: false,
            mobileDataNoticeDismissed = stored[noticeDismissedKey] ?: false,
            notificationTime = readTime(stored),
            appearance = readAppearance(stored).also { lastKnownAppearance = it },
            // Only values that are really stored (and readable) are listed; everything else uses the defaults.
            // An unknown stored sort text therefore falls back to smart order.
            watchlistSorts = watchlistPages.mapNotNull { page ->
                WatchlistSort.entries.firstOrNull { it.name == stored[watchlistSortKey(page)] }?.let { page to it }
            }.toMap(),
            watchlistGenreSelections = watchlistPages.flatMap { page -> TitleKind.entries.map { page to it } }
                .mapNotNull { (page, kind) -> stored[watchlistGenresKey(page, kind)]?.takeIf { it.isNotEmpty() }?.let { (page to kind) to it } }
                .toMap(),
        )
    }

    private fun readSavedOnce(dataStore: DataStore<Preferences>): Preferences = try {
        runBlocking { dataStore.data.first() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (unreadable: Exception) {
        emptyPreferences()
    }

    private fun readKind(stored: Preferences): TitleKind =
        TitleKind.entries.firstOrNull { it.name == stored[kindKey] } ?: TitleKind.TV

    override suspend fun setKind(kind: TitleKind) {
        lastKnownKind = kind
        dataStore.edit { it[kindKey] = kind.name }
    }

    override suspend fun setFilters(filters: Filters) {
        dataStore.edit {
            it[servicesKey] = filters.services.map { service -> service.name }.toSet()
            it[genresKey] = filters.genres
            it[showDislikedKey] = filters.showDisliked
        }
    }

    override suspend fun setWatchlistSort(page: TrackingList, sort: WatchlistSort) {
        dataStore.edit { it[watchlistSortKey(page)] = sort.name }
    }

    override suspend fun setWatchlistGenres(page: TrackingList, kind: TitleKind, genres: Set<String>) {
        dataStore.edit { it[watchlistGenresKey(page, kind)] = genres }
    }

    override suspend fun markLikeHintDone() {
        dataStore.edit { it[likeHintDoneKey] = true }
    }

    override suspend fun setCollectionSort(sort: CollectionSort) {
        dataStore.edit { it[collectionSortKey] = sort.name }
    }

    override suspend fun setUseMobileData(enabled: Boolean) {
        mobileDataAllowed = enabled
        dataStore.edit { it[useMobileDataKey] = enabled }
    }

    override suspend fun setAutoHideBottomBar(enabled: Boolean) {
        dataStore.edit { it[autoHideBottomBarKey] = enabled }
    }

    override suspend fun dismissMobileDataNotice() {
        dataStore.edit { it[noticeDismissedKey] = true }
    }

    /** The time is stored as minutes since midnight; a value outside one day falls back to the default. */
    private fun readTime(stored: Preferences): LocalTime {
        val minutes = stored[notificationMinutesKey] ?: return AlertSchedule.DEFAULT_TIME
        return if (minutes in 0 until MINUTES_PER_DAY) LocalTime.of(minutes / 60, minutes % 60) else AlertSchedule.DEFAULT_TIME
    }

    private fun readAppearance(stored: Preferences) = Appearance(
        accent = AccentChoice.entries.firstOrNull { it.name == stored[accentKey] } ?: AccentChoice.VIOLET,
        background = BackgroundChoice.entries.firstOrNull { it.name == stored[backgroundKey] } ?: BackgroundChoice.DARK,
        // Values saved by the first themes version have no custom colour (and only the old names): unknown or missing
        // values simply fall back to the defaults.
        customColor = stored[customColorKey]?.let { HexColor.parse(it) } ?: Appearance.DEFAULT_CUSTOM_COLOR,
        colours = readColours(stored),
    )

    /** Absent, unreadable or unknown values mean "original"; stored colours are always opaque. */
    private fun readColours(stored: Preferences): ColourChoices {
        var choices = ColourChoices()
        ColourKind.entries.forEach { kind ->
            stored[colourKey(kind)]?.let { HexColor.parse(it) }?.let { choices = choices.with(kind, it) }
        }
        val label = NewLabelMode.entries.firstOrNull { it.name == stored[newLabelKey] } ?: NewLabelMode.AUTO
        return choices.withNewLabel(label)
    }

    override suspend fun setNotificationTime(time: LocalTime) {
        dataStore.edit { it[notificationMinutesKey] = time.hour * 60 + time.minute }
    }

    override suspend fun setAppearance(appearance: Appearance) {
        lastKnownAppearance = appearance
        dataStore.edit {
            it[accentKey] = appearance.accent.name
            it[backgroundKey] = appearance.background.name
            it[customColorKey] = HexColor.format(appearance.customColor)
            ColourKind.entries.forEach { kind ->
                // An original colour is not stored, so "absent" keeps meaning "original".
                if (appearance.colours.colour(kind) != kind.original) it[colourKey(kind)] = HexColor.format(appearance.colours.colour(kind)) else it.remove(colourKey(kind))
            }
            if (appearance.colours.newLabel == NewLabelMode.AUTO) it.remove(newLabelKey) else it[newLabelKey] = appearance.colours.newLabel.name
        }
    }

    override suspend fun noteWifiState(onWifi: Boolean) {
        dataStore.edit {
            val lastSeen = it[lastSeenWifiKey]
            if (lastSeen != null && lastSeen != onWifi) it[noticeDismissedKey] = false
            it[lastSeenWifiKey] = onWifi
        }
    }
}

private const val MINUTES_PER_DAY = 24 * 60
