package com.tvguide.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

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
)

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

    override suspend fun noteWifiState(onWifi: Boolean) {
        dataStore.edit {
            val lastSeen = it[lastSeenWifiKey]
            if (lastSeen != null && lastSeen != onWifi) it[noticeDismissedKey] = false
            it[lastSeenWifiKey] = onWifi
        }
    }
}
