package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind

/** Every place the user can be. [Detail] carries the title it shows. */
sealed interface AppDestination {
    data object Home : AppDestination
    data object MyList : AppDestination
    data object SeeAllTop : AppDestination
    data object SeeAllSuggested : AppDestination
    /**
     * [openId] tells two openings of the same title apart, so each opening gets its own fresh screen state
     * (the "load over mobile data" permission of one opening must not leak into the next). 0 = not set.
     */
    data class Detail(val ref: TitleRef, val openId: Int = 0) : AppDestination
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

    /** Bottom bar / rail tap: Home gives [Home]; My List gives [Home, MyList] so Back returns to Home. */
    fun selectTopLevel(destination: AppDestination): NavigationStack =
        if (destination == AppDestination.Home) NavigationStack() else NavigationStack(listOf(AppDestination.Home, destination))

    /** The stack after Back, or null when there is nowhere to go (Back leaves the app). */
    fun back(): NavigationStack? = if (entries.size <= 1) null else NavigationStack(entries.dropLast(1))

    /** Text form for rememberSaveable (survives rotation and process death). */
    fun toSaved(): List<String> = entries.map { it.toSavedText() }

    companion object {
        private const val DETAIL_PREFIX = "detail:"
        private const val OPEN_ID_SEPARATOR = "#"

        /** Reads [toSaved] output. Unreadable entries are dropped; if nothing is left the stack is just Home. */
        fun fromSaved(saved: List<String>): NavigationStack {
            val restored = saved.mapNotNull { it.toDestinationOrNull() }.filter { it != AppDestination.Home }
            return NavigationStack(listOf(AppDestination.Home) + restored)
        }

        private fun AppDestination.toSavedText(): String = when (this) {
            AppDestination.Home -> "home"
            AppDestination.MyList -> "my_list"
            AppDestination.SeeAllTop -> "see_all_top"
            AppDestination.SeeAllSuggested -> "see_all_suggested"
            is AppDestination.Detail -> "$DETAIL_PREFIX${ref.kind.name}:${ref.id}" + if (openId != 0) "$OPEN_ID_SEPARATOR$openId" else ""
        }

        private fun String.toDestinationOrNull(): AppDestination? = when {
            this == "home" -> AppDestination.Home
            this == "my_list" -> AppDestination.MyList
            this == "see_all_top" -> AppDestination.SeeAllTop
            this == "see_all_suggested" -> AppDestination.SeeAllSuggested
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
