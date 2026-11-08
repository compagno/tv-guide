package com.tvguide.app.ui.collections

import androidx.compose.ui.graphics.vector.ImageVector
import com.tvguide.app.domain.collections.CollectionNameRules
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.ui.exchange.vectorIcon

/** A short message of a collections screen; [canUndo] adds an Undo button. */
data class UiMessage(val text: String, val canUndo: Boolean)

/** The wording of the collection messages and the name error, copied from the approved mockup. */
object CollectionText {
    /** After a collection was created. */
    fun created(name: String) = "Collection \"$name\" created"
    /** After a rename. */
    fun renamed(name: String) = "Renamed to \"$name\""
    /** After a delete (with Undo). */
    fun deleted(name: String) = "\"$name\" deleted"
    /** After Undo of a delete. */
    fun restored(name: String) = "\"$name\" restored"
    /** After a title was removed from a collection (with Undo). */
    fun titleRemoved(title: String, collection: String) = "$title removed from $collection"
    /** After Undo of a removal. */
    fun titleBack(title: String, collection: String) = "\"$title\" is back in $collection"
    /** After the picker added titles. */
    fun titlesAdded(count: Int, collection: String) = "$count ${if (count == 1) "title" else "titles"} added to $collection"
    /** After a tap in the Add to collection sheet added the title. */
    fun addedTo(collection: String) = "Added to \"$collection\""
    /** After a tap in the Add to collection sheet removed the title. */
    fun removedFrom(collection: String) = "Removed from \"$collection\""

    /** Quick share of an empty (or just deleted) collection. */
    const val NOTHING_TO_SHARE_ONE = "Nothing to share: this collection is empty"

    /** Quick share of all collections when none has a title. */
    const val NOTHING_TO_SHARE_ALL = "Nothing to share: no collection has titles yet"

    /** The share file could not be written. */
    const val SHARE_FAILED = "The file could not be created. Try again."

    /**
     * The error line under the name field. Only a duplicate has a text (it names the collection as it is saved); an empty
     * or too long name is shown by the disabled button and the counter.
     */
    fun nameError(problem: NameProblem?, existingName: String?): String? =
        if (problem == NameProblem.DUPLICATE && existingName != null) "You already have a collection called \"$existingName\"." else null

    /** "10 / 40". */
    fun nameCounter(text: String) = "${text.length} / ${CollectionNameRules.MAX_LENGTH}"
}

/** Stacked pages with a folder-like corner: the Collections icon (path copied from the approved mockup). */
val CollectionsIcon: ImageVector = vectorIcon(
    "Collections",
    "M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z",
)

/** Three lines of different length: the sort chip. */
val SortIcon: ImageVector = vectorIcon("Sort", "M3 18h6v-2H3v2zM3 6v2h18V6H3zm0 7h12v-2H3v2z")
