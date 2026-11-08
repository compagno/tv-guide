package com.tvguide.app.ui.collections

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.collections.CollectionNameRules
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.CollectionSort
import com.tvguide.app.domain.collections.CollectionSorter
import com.tvguide.app.domain.collections.CollectionSummary
import com.tvguide.app.domain.collections.DeletedCollection
import com.tvguide.app.domain.collections.NameProblem
import com.tvguide.app.domain.exchange.ExportResult
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.ListsExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands a deleted collection from the collection page to the Collections page, which shows "deleted" with Undo after
 * the page was closed. Null when nothing waits.
 */
@Singleton
class CollectionDeletionHandoff @Inject constructor() {
    val deleted = MutableStateFlow<DeletedCollection?>(null)
}

/** Everything the Collections page draws. */
data class CollectionsUiState(
    val loaded: Boolean = false,
    val sort: CollectionSort = CollectionSort.LAST_ADDED,
    val rows: List<CollectionSummary> = emptyList(),
    val message: UiMessage? = null,
    val dialog: DialogUi? = null,
    /** A freshly made quick-share file waiting for the share sheet; cleared by [CollectionsViewModel.onShareHandled]. */
    val shareRequest: ExportedFile? = null,
    /** True while a quick-share file is being made; further taps are ignored. */
    val isSharing: Boolean = false,
)

/**
 * State and actions of the Collections page: rows in the chosen sort, create / rename / delete with Undo, and quick
 * share. The open dialog and its text live in the [SavedStateHandle] (rotation, process death).
 */
@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val repository: CollectionRepository,
    private val preferences: UserPreferencesStore,
    private val exporter: ListsExporter,
    savedState: SavedStateHandle,
    private val handoff: CollectionDeletionHandoff = CollectionDeletionHandoff(),
) : ViewModel() {
    /** What changes while the page is open and does not come from storage. */
    private data class Local(
        val message: UiMessage? = null,
        val shareRequest: ExportedFile? = null,
        val isSharing: Boolean = false,
    )

    private val local = MutableStateFlow(Local())
    private val dialogState = DialogSavedState(savedState)

    /** The delete that Undo would reverse; only the latest delete can be undone. */
    private var pendingUndo: DeletedCollection? = null

    private val collectionsState = repository.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val preferencesState = preferences.preferences.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Everything the screen draws. Read from the current state of its sources, so it is never behind. */
    val uiState: StateFlow<CollectionsUiState> = DerivedStateFlow(
        merge(collectionsState.map { }, preferencesState.map { }, dialogState.changes, local.map { }),
    ) {
        val all = collectionsState.value
        val prefs = preferencesState.value
        val sort = prefs?.collectionSort ?: CollectionSort.LAST_ADDED
        CollectionsUiState(
            loaded = all != null && prefs != null,
            sort = sort,
            rows = CollectionSorter.sort(all.orEmpty(), sort).map { CollectionSummary.of(it) },
            message = local.value.message,
            dialog = dialogState.current(all.orEmpty()),
            shareRequest = local.value.shareRequest,
            isSharing = local.value.isSharing,
        )
    }

    init {
        // A collection deleted on its own page: show "deleted" with Undo here.
        viewModelScope.launch {
            handoff.deleted.collect { deleted ->
                if (deleted == null) return@collect
                handoff.deleted.value = null
                pendingUndo = deleted
                showMessage(UiMessage(CollectionText.deleted(deleted.collection.name), canUndo = true))
            }
        }
    }

    // ---- list ----

    /** Chooses and remembers the sort. */
    fun onSortSelected(sort: CollectionSort) {
        viewModelScope.launch { preferences.setCollectionSort(sort) }
    }

    // ---- create, rename, delete ----

    /** The problem with a name, or null. Used live by the name dialog. */
    fun nameProblem(name: String, ignoringId: Long?): NameProblem? =
        CollectionNameRules.check(name, currentCollections(), ignoringId)

    /** The saved name of the collection that [name] repeats (ignoring letter case), or null. */
    fun existingNameLike(name: String): String? =
        currentCollections().firstOrNull { it.name.equals(CollectionNameRules.clean(name), ignoreCase = true) }?.name

    private fun currentCollections() = uiState.value.rows.map { it.collection }

    /** Creates a collection. On success the dialog closes and a message is shown; the caller may open the new collection. */
    suspend fun create(name: String): CollectionResult {
        // Close first: once the collection is saved, the live name check would find it and flash a "name already used" error.
        dialogState.close()
        val result = repository.create(name)
        if (result is CollectionResult.Saved) {
            showMessage(UiMessage(CollectionText.created(result.collection.name), canUndo = false))
        } else {
            dialogState.open(DialogMode.CREATE, null, name) // not saved: bring the dialog back with the typed text
        }
        return result
    }

    /** Renames a collection. On success the dialog closes and a message is shown. */
    suspend fun rename(id: Long, name: String): CollectionResult {
        val result = repository.rename(id, name)
        if (result is CollectionResult.Saved) {
            dialogState.close()
            showMessage(UiMessage(CollectionText.renamed(result.collection.name), canUndo = false))
        }
        return result
    }

    /** Deletes a collection and offers Undo. */
    fun onDelete(id: Long) {
        dialogState.close()
        viewModelScope.launch {
            val deleted = repository.delete(id) ?: return@launch
            pendingUndo = deleted
            showMessage(UiMessage(CollectionText.deleted(deleted.collection.name), canUndo = true))
        }
    }

    /** Undo of the latest delete. Does nothing without one, and only works once. */
    fun onUndo() {
        val deleted = pendingUndo ?: return
        pendingUndo = null
        viewModelScope.launch {
            repository.undoDelete(deleted)
            showMessage(UiMessage(CollectionText.restored(deleted.collection.name), canUndo = false))
        }
    }

    /** The message was shown (or dismissed). */
    fun onMessageShown() {
        local.update { it.copy(message = null) }
    }

    private fun showMessage(message: UiMessage) = local.update { it.copy(message = message) }

    // ---- dialogs ----

    /** Opens the New collection dialog. */
    fun onOpenCreateDialog() = dialogState.open(DialogMode.CREATE, null, "")

    /** Opens the rename dialog of collection [id] with its current name. */
    fun onOpenRenameDialog(id: Long) {
        val collection = currentCollections().firstOrNull { it.id == id } ?: return
        dialogState.open(DialogMode.RENAME, id, collection.name)
    }

    /** Opens the delete question of collection [id]. */
    fun onOpenDeleteDialog(id: Long) {
        val collection = currentCollections().firstOrNull { it.id == id } ?: return
        dialogState.open(DialogMode.DELETE, id, collection.name)
    }

    /** The user typed in the name field. */
    fun onDialogNameChanged(text: String) = dialogState.setName(text)

    /** Closes the open dialog without changing anything. */
    fun onDismissDialog() = dialogState.close()

    // ---- quick share ----

    /** Shares one collection as a file. */
    fun onShareCollection(id: Long) = share { exporter.exportCollection(id) to CollectionText.NOTHING_TO_SHARE_ONE }

    /** Shares all collections that have titles as one file. */
    fun onShareAll() = share { exporter.exportAllCollections() to CollectionText.NOTHING_TO_SHARE_ALL }

    /** The share sheet was opened. */
    fun onShareHandled() {
        local.update { it.copy(shareRequest = null) }
    }

    /** Runs one share at a time; a tap while one is running is ignored. [block] gives the result and the "nothing to share" text. */
    private fun share(block: suspend () -> Pair<ExportResult, String>) {
        if (local.value.isSharing) return
        local.update { it.copy(isSharing = true) }
        viewModelScope.launch {
            try {
                val (result, emptyText) = block()
                when (result) {
                    is ExportResult.Success -> local.update { it.copy(shareRequest = result.file) }
                    ExportResult.Blocked -> showMessage(UiMessage(emptyText, canUndo = false))
                    ExportResult.Failed -> showMessage(UiMessage(CollectionText.SHARE_FAILED, canUndo = false))
                }
            } finally {
                local.update { it.copy(isSharing = false) }
            }
        }
    }
}
