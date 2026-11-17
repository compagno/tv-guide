package com.tvguide.app.ui

import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import java.net.URLDecoder
import java.net.URLEncoder

/** Every place the user can be. [Detail] carries the title it shows. */
sealed interface AppDestination {
    data object Home : AppDestination
    /** The Liked page. */
    data object Liked : AppDestination

    /** The Watch later page. */
    data object WatchLater : AppDestination

    /** The Disliked page, opened from the More item (only offered while something is disliked). */
    data object Disliked : AppDestination

    /** The Export and import page, opened from the More item. */
    data object ExportImport : AppDestination

    /** The Settings page, opened from the More item. */
    data object Settings : AppDestination

    /** The Appearance page (theme and accent colour), opened from Settings. */
    data object Appearance : AppDestination

    /** The Colours page (Like, NEW, star and alert colours), opened from the Appearance page. */
    data object Colours : AppDestination

    /** The Collections page, opened from the More item. */
    data object Collections : AppDestination

    /** The Release calendar page, opened from the More item. */
    data object ReleaseCalendar : AppDestination

    /** One collection's page; [collectionId] is the id of the collection. */
    data class CollectionDetail(val collectionId: Long) : AppDestination
    data object SeeAllTop : AppDestination

    /** "See all" of the For you row. */
    data object SeeAllForYou : AppDestination

    /** "See all" of one "Because you liked" row; [likedId] is the id of the liked title the row belongs to. */
    data class SeeAllBecause(val likedId: String) : AppDestination
    /**
     * [openId] tells two openings of the same title apart, so each opening gets its own fresh screen state
     * (the "load over mobile data" permission of one opening must not leak into the next). 0 = not set.
     */
    data class Detail(val ref: TitleRef, val openId: Int = 0) : AppDestination

    /**
     * A cast member's filmography. [origin] is the title the owner was on: it decides the default section and helps
     * to confirm that a name belongs to the same person. Two entries with the same [PersonRef.key] are the same page.
     * [openId] tells two openings of the same person apart (see [Detail]); it is not part of "the same page".
     */
    data class Cast(val person: PersonRef, val origin: TitleRef, val openId: Int = 0) : AppDestination {
        /** Key of this opening's ViewModel: every opening gets its own, so permission and toggle never leak into the next one. */
        val viewModelKey: String get() = "cast:$openId:${person.key}"
    }
}

/** The items of the bottom bar / rail. The Export and import page belongs to More. */
enum class TopLevelItem {
    HOME, LIKED, WATCH_LATER, MORE;

    companion object {
        /** The item to highlight for [destination], or null for screens that have no item of their own (detail, See all). */
        fun of(destination: AppDestination): TopLevelItem? = when (destination) {
            AppDestination.Home -> HOME
            AppDestination.Liked -> LIKED
            AppDestination.WatchLater -> WATCH_LATER
            AppDestination.ExportImport, AppDestination.Disliked, AppDestination.Collections, is AppDestination.CollectionDetail, AppDestination.ReleaseCalendar,
            AppDestination.Settings, AppDestination.Appearance, AppDestination.Colours -> MORE
            else -> null
        }
    }
}

/**
 * The back stack as plain data (no Android classes), so it is unit-testable and can be saved as text.
 * The first entry is always [AppDestination.Home].
 */
data class NavigationStack(val entries: List<AppDestination> = listOf(AppDestination.Home)) {
    /** The screen being shown. */
    val current: AppDestination get() = entries.last()

    /**
     * Opens [destination] on top of the current screen. Opening what is already on top does nothing.
     * A title opened while a detail screen is showing (a tap in "Similar") REPLACES that detail instead of
     * stacking on it, so Back leaves the detail screens in one step and returns to where the first one was opened.
     * Tapping the title that is already open (or a double tap) is ignored; only the openId may differ.
     */
    fun open(destination: AppDestination): NavigationStack {
        val top = current
        if (destination is AppDestination.Cast) return openCast(destination)
        if (destination is AppDestination.Detail && top is AppDestination.Detail) {
            return if (destination.ref == top.ref) this else NavigationStack(entries.dropLast(1) + destination)
        }
        return if (destination == top) this else NavigationStack(entries + destination)
    }

    /**
     * A cast member already in the stack (same person key) is not stacked again: Back-stack loops are avoided by popping
     * back to that existing page. Otherwise the page is pushed (unless it is already on top).
     */
    private fun openCast(destination: AppDestination.Cast): NavigationStack {
        val existing = entries.indexOfLast { it is AppDestination.Cast && it.person.key == destination.person.key }
        return when {
            existing == entries.lastIndex -> this
            existing >= 0 -> NavigationStack(entries.take(existing + 1))
            else -> NavigationStack(entries + destination)
        }
    }

    /** Bottom bar / rail tap: Home gives [Home]; Liked gives [Home, Liked] (likewise Watch later) so Back returns to Home. */
    fun selectTopLevel(destination: AppDestination): NavigationStack =
        if (destination == AppDestination.Home) NavigationStack() else NavigationStack(listOf(AppDestination.Home, destination))

    /**
     * The Disliked page only makes sense while something is disliked. When [dislikedCount] is 0 every Disliked entry is
     * removed and the rest stays (a detail opened on the page stays open; Back then goes to where the page was opened
     * from). Null means "not loaded yet": nothing changes. The same stack object is returned when nothing is removed.
     */
    fun leaveDislikedPageIfNoneLeft(dislikedCount: Int?): NavigationStack {
        if (dislikedCount != 0 || AppDestination.Disliked !in entries) return this
        return NavigationStack(entries.filter { it != AppDestination.Disliked })
    }

    /**
     * A collection page only makes sense while the collection exists. Every [AppDestination.CollectionDetail] whose id
     * is not in [existingIds] is removed and the rest stays (a title opened on it stays open). Null means "not loaded
     * yet": nothing changes. The same stack object is returned when nothing is removed.
     */
    fun dropMissingCollections(existingIds: Set<Long>?): NavigationStack {
        if (existingIds == null) return this
        val kept = entries.filter { it !is AppDestination.CollectionDetail || it.collectionId in existingIds }
        return if (kept.size == entries.size) this else NavigationStack(kept)
    }

    /** The stack after Back, or null when there is nowhere to go (Back leaves the app). */
    fun back(): NavigationStack? = if (entries.size <= 1) null else NavigationStack(entries.dropLast(1))

    /** Text form for rememberSaveable (survives rotation and process death). */
    fun toSaved(): List<String> = entries.map { it.toSavedText() }

    companion object {
        /** The stack when something outside the app (the home widget) opens one title: Home with that detail on top, so Back goes Home. */
        fun openedFromOutside(ref: TitleRef, openId: Int): NavigationStack = NavigationStack().open(AppDestination.Detail(ref, openId))

        private const val DETAIL_PREFIX = "detail:"
        private const val BECAUSE_PREFIX = "see_all_because:"
        private const val COLLECTION_PREFIX = "collection:"
        private const val CAST_PREFIX = "cast:"
        private const val CAST_SEPARATOR = "|"
        private const val OPEN_ID_SEPARATOR = "#"

        /** Reads [toSaved] output. Unreadable entries are dropped; if nothing is left the stack is just Home. */
        fun fromSaved(saved: List<String>): NavigationStack {
            val restored = saved.mapNotNull { it.toDestinationOrNull() }.filter { it != AppDestination.Home }
            return NavigationStack(listOf(AppDestination.Home) + restored)
        }

        private fun AppDestination.toSavedText(): String = when (this) {
            AppDestination.Home -> "home"
            AppDestination.Liked -> "liked"
            AppDestination.WatchLater -> "watch_later"
            AppDestination.Disliked -> "disliked"
            AppDestination.ExportImport -> "export_import"
            AppDestination.Collections -> "collections"
            AppDestination.ReleaseCalendar -> "release_calendar"
            AppDestination.Settings -> "settings"
            AppDestination.Appearance -> "appearance"
            AppDestination.Colours -> "colours"
            is AppDestination.CollectionDetail -> "$COLLECTION_PREFIX$collectionId"
            AppDestination.SeeAllTop -> "see_all_top"
            AppDestination.SeeAllForYou -> "see_all_for_you"
            is AppDestination.SeeAllBecause -> "$BECAUSE_PREFIX$likedId"
            is AppDestination.Cast -> castToSavedText(this)
            is AppDestination.Detail -> "$DETAIL_PREFIX${ref.kind.name}:${ref.id}" + if (openId != 0) "$OPEN_ID_SEPARATOR$openId" else ""
        }

        private fun String.toDestinationOrNull(): AppDestination? = when {
            this == "home" -> AppDestination.Home
            this == "liked" || this == "my_list" -> AppDestination.Liked // "my_list" was written by older versions
            this == "watch_later" -> AppDestination.WatchLater
            this == "disliked" -> AppDestination.Disliked
            this == "export_import" -> AppDestination.ExportImport
            this == "collections" -> AppDestination.Collections
            this == "release_calendar" -> AppDestination.ReleaseCalendar
            this == "settings" -> AppDestination.Settings
            this == "appearance" -> AppDestination.Appearance
            this == "colours" -> AppDestination.Colours
            startsWith(COLLECTION_PREFIX) -> removePrefix(COLLECTION_PREFIX).toLongOrNull()?.let { AppDestination.CollectionDetail(it) }
            this == "see_all_top" -> AppDestination.SeeAllTop
            this == "see_all_for_you" -> AppDestination.SeeAllForYou
            startsWith(BECAUSE_PREFIX) -> removePrefix(BECAUSE_PREFIX).takeIf { it.isNotEmpty() }?.let { AppDestination.SeeAllBecause(it) }
            startsWith(DETAIL_PREFIX) -> detailOrNull(removePrefix(DETAIL_PREFIX))
            startsWith(CAST_PREFIX) -> castOrNull(removePrefix(CAST_PREFIX))
            else -> null
        }

        /** "cast:TV|tt1|14079|Emilia+Clarke|photo|2" (origin kind, origin id, TVmaze id or empty, name and photo URL-encoded, open id). */
        private fun castToSavedText(cast: AppDestination.Cast): String = CAST_PREFIX + listOf(
            cast.origin.kind.name,
            cast.origin.id,
            cast.person.tvMazeId?.toString().orEmpty(),
            URLEncoder.encode(cast.person.name, "UTF-8"),
            cast.person.photoUrl?.let { URLEncoder.encode(it, "UTF-8") }.orEmpty(),
            cast.openId.toString(),
        ).joinToString(CAST_SEPARATOR)

        private fun castOrNull(text: String): AppDestination? {
            val parts = text.split(CAST_SEPARATOR)
            if (parts.size != 6) return null
            val kind = TitleKind.entries.firstOrNull { it.name == parts[0] } ?: return null
            val name = URLDecoder.decode(parts[3], "UTF-8")
            if (parts[1].isEmpty() || name.isBlank()) return null
            val photo = parts[4].takeIf { it.isNotEmpty() }?.let { URLDecoder.decode(it, "UTF-8") }
            return AppDestination.Cast(PersonRef(name, parts[2].toLongOrNull(), photo), TitleRef(parts[1], kind), openId = parts[5].toIntOrNull() ?: 0)
        }

        /** "TV:tt123" or "TV:tt123#4" -> Detail; an unknown kind or an empty id gives null. */
        private fun detailOrNull(text: String): AppDestination? {
            val kind = TitleKind.entries.firstOrNull { it.name == text.substringBefore(":") } ?: return null
            val rest = text.substringAfter(":", missingDelimiterValue = "")
            val id = rest.substringBefore(OPEN_ID_SEPARATOR)
            val openId = rest.substringAfter(OPEN_ID_SEPARATOR, missingDelimiterValue = "").toIntOrNull() ?: 0
            return if (id.isEmpty()) null else AppDestination.Detail(TitleRef(id, kind), openId)
        }
    }
}
