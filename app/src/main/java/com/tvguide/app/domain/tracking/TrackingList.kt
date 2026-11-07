package com.tvguide.app.domain.tracking

import com.tvguide.app.domain.model.Title

/**
 * The lists a user can put a title on (DISLIKED is only used by the Disliked page, which shows disliked titles). Liked and Watch later are independent of each other. FAVOURITES is the Liked list: the name
 * is kept as an internal name (renamed from Favourites); only the label shown to the user changed.
 */
enum class TrackingList { FAVOURITES, WATCH_LATER, DISLIKED }

/** What a toggle did on one list; shown in the snackbar ("Added X to Watch later") and undone with Undo. */
data class TrackingChange(
    val list: TrackingList,
    val title: Title,
    val added: Boolean,
    /** True when the change was a dislike (or removing one); [list] is then not meaningful. */
    val disliked: Boolean = false,
)
