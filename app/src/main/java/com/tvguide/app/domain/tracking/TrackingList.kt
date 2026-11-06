package com.tvguide.app.domain.tracking

import com.tvguide.app.domain.model.Title

/**
 * The two lists a user can put a title on. They are independent of each other. FAVOURITES is the Liked list: the name
 * (and the stored `my_list_mode` value) is kept so saved settings keep working; only the label shown to the user changed.
 */
enum class TrackingList { FAVOURITES, WATCH_LATER }

/** What a toggle did on one list; shown in the snackbar ("Added X to Watch later") and undone with Undo. */
data class TrackingChange(
    val list: TrackingList,
    val title: Title,
    val added: Boolean,
    /** True when the change was a dislike (or removing one); [list] is then not meaningful. */
    val disliked: Boolean = false,
)
