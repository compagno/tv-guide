package com.tvguide.app.ui.collections

import androidx.lifecycle.SavedStateHandle
import com.tvguide.app.domain.collections.CollectionNameRules
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.domain.collections.TitleCollection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** Which dialog is open. */
enum class DialogMode { CREATE, RENAME, DELETE }

/**
 * What the open dialog shows. For CREATE and RENAME [name] is the typed text and [problem] its live check
 * ([existingName] is the collection that causes a DUPLICATE, as it is saved). For DELETE [name] is the collection's name.
 * [originalName] is the current name while renaming: saving the same text again is not a change.
 */
data class DialogUi(
    val mode: DialogMode,
    val collectionId: Long?,
    val name: String,
    val problem: NameProblem? = null,
    val existingName: String? = null,
    val originalName: String? = null,
) {
    /** True when the Create / Save / Delete button may be pressed. */
    val canConfirm: Boolean
        get() = when (mode) {
            DialogMode.DELETE -> true
            DialogMode.CREATE -> problem == null && name.isNotBlank()
            DialogMode.RENAME -> problem == null && name.isNotBlank() && CollectionNameRules.clean(name) != originalName
        }
}

/**
 * Keeps the open dialog and its text in the [SavedStateHandle], so both survive rotation and process death.
 * Shared by the Collections page and the collection page.
 */
internal class DialogSavedState(private val handle: SavedStateHandle) {
    private val mode = handle.getStateFlow<String?>(KEY_MODE, null)
    private val id = handle.getStateFlow(KEY_ID, NO_ID)
    private val name = handle.getStateFlow(KEY_NAME, "")

    /** Opens a dialog. [collectionId] is null for CREATE. */
    fun open(newMode: DialogMode, collectionId: Long?, text: String) {
        handle[KEY_MODE] = newMode.name
        handle[KEY_ID] = collectionId ?: NO_ID
        handle[KEY_NAME] = text
    }

    /** The user typed. */
    fun setName(text: String) {
        handle[KEY_NAME] = text
    }

    /** Closes the dialog. */
    fun close() {
        handle[KEY_MODE] = null
    }

    /** Emits whenever the open dialog or its text changes. */
    val changes: Flow<Unit> = merge(mode.map { }, id.map { }, name.map { })

    /** The dialog as the screen draws it, checked against [all] collections; null when none is open. */
    fun current(all: List<TitleCollection>): DialogUi? = resolve(mode.value, id.value, name.value, all)

    private fun resolve(modeName: String?, collectionId: Long, text: String, all: List<TitleCollection>): DialogUi? {
        val dialogMode = DialogMode.entries.firstOrNull { it.name == modeName } ?: return null
        if (dialogMode == DialogMode.CREATE) return checked(DialogMode.CREATE, null, text, all, ignoringId = null, original = null)
        val collection = all.firstOrNull { it.id == collectionId } ?: return null // the collection vanished: no dialog
        return if (dialogMode == DialogMode.DELETE) {
            DialogUi(DialogMode.DELETE, collection.id, collection.name)
        } else {
            checked(DialogMode.RENAME, collection.id, text, all, ignoringId = collection.id, original = collection.name)
        }
    }

    private fun checked(
        dialogMode: DialogMode,
        collectionId: Long?,
        text: String,
        all: List<TitleCollection>,
        ignoringId: Long?,
        original: String?,
    ): DialogUi {
        val problem = CollectionNameRules.check(text, all, ignoringId)
        val existing = if (problem == NameProblem.DUPLICATE) {
            all.firstOrNull { it.id != ignoringId && it.name.equals(CollectionNameRules.clean(text), ignoreCase = true) }?.name
        } else {
            null
        }
        return DialogUi(dialogMode, collectionId, text, problem, existing, original)
    }

    private companion object {
        const val KEY_MODE = "dialog_mode"
        const val KEY_ID = "dialog_id"
        const val KEY_NAME = "dialog_name"
        const val NO_ID = -1L
    }
}
