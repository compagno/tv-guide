package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind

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

    /** The Collections page, opened from the More item. */
    data object Collections : AppDestination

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
            AppDestination.ExportImport, AppDestination.Disliked, AppDestination.Collections, is AppDestination.CollectionDetail -> MORE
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

    /** False on the detail screen: bottom navigation / rail are hidden there. */
    val showsNavigation: Boolean get() = current !is AppDestination.Detail

    /**
     * Opens [destination] on top of the current screen. Opening what is already on top does nothing.
     * A title opened while a detail screen is showing (a tap in "Similar") REPLACES that detail instead of
     * stacking on it, so Back leaves the detail screens in one step and returns to where the first one was opened.
     * Tapping the title that is already open (or a double tap) is ignored; only the openId may differ.
     */
    fun open(destination: AppDestination): NavigationStack {
        val top = current
        if (destination is AppDestination.Detail && top is AppDestination.Detail) {
            return if (destination.ref == top.ref) this else NavigationStack(entries.dropLast(1) + destination)
        }
        return if (destination == top) this else NavigationStack(entries + destination)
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
        private const val DETAIL_PREFIX = "detail:"
        private const val BECAUSE_PREFIX = "see_all_because:"
        private const val COLLECTION_PREFIX = "collection:"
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
            is AppDestination.CollectionDetail -> "$COLLECTION_PREFIX$collectionId"
            AppDestination.SeeAllTop -> "see_all_top"
            AppDestination.SeeAllForYou -> "see_all_for_you"
            is AppDestination.SeeAllBecause -> "$BECAUSE_PREFIX$likedId"
            is AppDestination.Detail -> "$DETAIL_PREFIX${ref.kind.name}:${ref.id}" + if (openId != 0) "$OPEN_ID_SEPARATOR$openId" else ""
        }

        private fun String.toDestinationOrNull(): AppDestination? = when {
            this == "home" -> AppDestination.Home
            this == "liked" || this == "my_list" -> AppDestination.Liked // "my_list" was written by older versions
            this == "watch_later" -> AppDestination.WatchLater
            this == "disliked" -> AppDestination.Disliked
            this == "export_import" -> AppDestination.ExportImport
            this == "collections" -> AppDestination.Collections
            startsWith(COLLECTION_PREFIX) -> removePrefix(COLLECTION_PREFIX).toLongOrNull()?.let { AppDestination.CollectionDetail(it) }
            this == "see_all_top" -> AppDestination.SeeAllTop
            this == "see_all_for_you" -> AppDestination.SeeAllForYou
            startsWith(BECAUSE_PREFIX) -> removePrefix(BECAUSE_PREFIX).takeIf { it.isNotEmpty() }?.let { AppDestination.SeeAllBecause(it) }
            startsWith(DETAIL_PREFIX) -> detailOrNull(removePrefix(DETAIL_PREFIX))
            else -> null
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
