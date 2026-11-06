package com.tvguide.app.ui

import com.tvguide.app.domain.detail.TitleRef

/** Every place the user can be. [Detail] carries the title it shows. */
sealed interface AppDestination {
    data object Home : AppDestination
    data object MyList : AppDestination
    data object SeeAllTop : AppDestination
    data object SeeAllSuggested : AppDestination
    data class Detail(val ref: TitleRef) : AppDestination
}

/**
 * The back stack as plain data (no Android classes), so it is unit-testable and can be saved as text.
 * The first entry is always [AppDestination.Home]. STUB: written test-first.
 */
data class NavigationStack(val entries: List<AppDestination> = listOf(AppDestination.Home)) {
    /** The screen being shown. */
    val current: AppDestination get() = TODO("Title detail feature")

    /** False on the detail screen: bottom navigation / rail are hidden there. */
    val showsNavigation: Boolean get() = TODO("Title detail feature")

    /** Opens [destination] on top of the current screen. Opening what is already on top does nothing. */
    fun open(destination: AppDestination): NavigationStack = TODO("Title detail feature")

    /** Bottom bar / rail tap: Home gives [Home]; My List gives [Home, MyList] so Back returns to Home. */
    fun selectTopLevel(destination: AppDestination): NavigationStack = TODO("Title detail feature")

    /** The stack after Back, or null when there is nowhere to go (Back leaves the app). */
    fun back(): NavigationStack? = TODO("Title detail feature")

    /** Text form for rememberSaveable (survives rotation and process death). */
    fun toSaved(): List<String> = TODO("Title detail feature")

    companion object {
        /** Reads [toSaved] output. Unreadable entries are dropped; if nothing is left the stack is just Home. */
        fun fromSaved(saved: List<String>): NavigationStack = TODO("Title detail feature")
    }
}
