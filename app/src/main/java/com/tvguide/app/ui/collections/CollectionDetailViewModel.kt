package com.tvguide.app.ui.collections

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.collections.AddTitlesPicker
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.PickerFilter
import com.tvguide.app.domain.collections.PickerRow
import com.tvguide.app.domain.collections.RemovedEntry
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.exchange.ExportResult
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import com.tvguide.app.domain.watchlater.WatchLaterRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The open "Add titles" picker: the rows for the current search and filter, and the ticked titles. */
data class PickerUi(
    val rows: List<PickerRow>,
    val tickedIds: Set<String>,
    val filter: PickerFilter,
    val query: String,
) {
    /** Number of ticked titles. */
    val tickedCount: Int get() = tickedIds.size

    /** Text of the confirm button. */
    val confirmLabel: String get() = AddTitlesPicker.confirmLabel(tickedCount)
}

/** Everything one collection's page draws. [collection] is null (with [loaded] true) when the collection does not exist. */
data class CollectionDetailUiState(
    val loaded: Boolean = false,
    val collection: TitleCollection? = null,
    val kind: TitleKind = TitleKind.TV,
    /** Titles of the selected section, newest added first. */
    val titles: List<Title> = emptyList(),
    val tvCount: Int = 0,
    val movieCount: Int = 0,
    val message: UiMessage? = null,
    val picker: PickerUi? = null,
    val dialog: DialogUi? = null,
    val shareRequest: ExportedFile? = null,
    val isSharing: Boolean = false,
)

/**
 * State and actions of one collection's page: the titles of the selected section (the TV Shows | Movies choice is shared
 * with the other pages), remove with Undo, rename, delete, quick share and the Add titles picker. The picker (ticks,
 * search, filter) and the rename dialog live in the [SavedStateHandle] so they survive rotation.
 */
@HiltViewModel(assistedFactory = CollectionDetailViewModel.Factory::class)
class CollectionDetailViewModel @AssistedInject constructor(
    @Assisted private val collectionId: Long,
    private val preferences: UserPreferencesStore,
    private val collections: CollectionRepository,
    private val taste: TasteRepository,
    private val watchLater: WatchLaterRepository,
    private val exporter: ListsExporter,
    private val savedState: SavedStateHandle,
    private val handoff: CollectionDeletionHandoff = CollectionDeletionHandoff(),
) : ViewModel() {

    /** Creates the ViewModel of one collection. */
    @AssistedFactory
    interface Factory {
        /** Creates the ViewModel for the collection with [collectionId]. */
        fun create(collectionId: Long): CollectionDetailViewModel
    }

    private data class Local(
        val message: UiMessage? = null,
        val shareRequest: ExportedFile? = null,
        val isSharing: Boolean = false,
    )

    private val local = MutableStateFlow(Local())
    private val dialogState = DialogSavedState(savedState)
    private var pendingUndo: RemovedEntry? = null

    private val pickerOpen = savedState.getStateFlow(KEY_PICKER_OPEN, false)
    private val pickerTicked = savedState.getStateFlow<ArrayList<String>>(KEY_PICKER_TICKED, arrayListOf())
    private val pickerFilter = savedState.getStateFlow(KEY_PICKER_FILTER, PickerFilter.ALL_SAVED.name)
    private val pickerQuery = savedState.getStateFlow(KEY_PICKER_QUERY, "")

    /** Liked and Watch later titles (both sections), the source of the picker. */
    private val savedTitles: Flow<Pair<List<Title>, List<Title>>> = combine(
        taste.observe(TitleKind.TV, Taste.LIKED), taste.observe(TitleKind.MOVIE, Taste.LIKED),
        watchLater.observe(TitleKind.TV), watchLater.observe(TitleKind.MOVIE),
    ) { likedShows, likedMovies, laterShows, laterMovies -> (likedShows + likedMovies) to (laterShows + laterMovies) }

    private val collectionsState = collections.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val preferencesState = preferences.preferences.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val savedTitlesState = savedTitles.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val thisCollection: TitleCollection? get() = collectionsState.value?.firstOrNull { it.id == collectionId }

    /** The picker for the current input; null while closed. */
    private fun currentPicker(): PickerUi? {
        if (!pickerOpen.value) return null
        val saved = savedTitlesState.value ?: (emptyList<Title>() to emptyList())
        val filter = PickerFilter.entries.firstOrNull { it.name == pickerFilter.value } ?: PickerFilter.ALL_SAVED
        val inside = thisCollection?.entries?.map { it.title.id }?.toSet().orEmpty()
        return PickerUi(
            AddTitlesPicker.rows(saved.first, saved.second, inside, filter, pickerQuery.value),
            pickerTicked.value.toSet(), filter, pickerQuery.value,
        )
    }

    /** Everything the screen draws. Read from the current state of its sources, so it is never behind. */
    val uiState: StateFlow<CollectionDetailUiState> = DerivedStateFlow(
        merge(
            collectionsState.map { }, preferencesState.map { }, savedTitlesState.map { }, dialogState.changes, local.map { },
            pickerOpen.map { }, pickerTicked.map { }, pickerFilter.map { }, pickerQuery.map { },
        ),
    ) {
        val collection = thisCollection
        val kind = preferencesState.value?.kind ?: TitleKind.TV
        CollectionDetailUiState(
            loaded = collectionsState.value != null && preferencesState.value != null,
            collection = collection,
            kind = kind,
            titles = collection?.titlesOf(kind).orEmpty(),
            tvCount = collection?.titlesOf(TitleKind.TV)?.size ?: 0,
            movieCount = collection?.titlesOf(TitleKind.MOVIE)?.size ?: 0,
            message = local.value.message,
            picker = currentPicker(),
            dialog = dialogState.current(collectionsState.value.orEmpty()),
            shareRequest = local.value.shareRequest,
            isSharing = local.value.isSharing,
        )
    }

    /** Switches between TV shows and movies (the same choice as on the other pages). */
    fun onSelectKind(kind: TitleKind) {
        viewModelScope.launch { preferences.setKind(kind) }
    }

    // ---- remove with undo ----

    /** Takes a title out of this collection and offers Undo. */
    fun onRemove(titleId: String) {
        viewModelScope.launch {
            val removed = collections.removeTitle(collectionId, titleId) ?: return@launch
            pendingUndo = removed
            showMessage(UiMessage(CollectionText.titleRemoved(removed.entry.title.name, removed.collectionName), canUndo = true))
        }
    }

    /** Undo of the latest removal. Does nothing without one, and only works once. */
    fun onUndo() {
        val removed = pendingUndo ?: return
        pendingUndo = null
        viewModelScope.launch {
            collections.undoRemove(removed)
            showMessage(UiMessage(CollectionText.titleBack(removed.entry.title.name, removed.collectionName), canUndo = false))
        }
    }

    /** The message was shown (or dismissed). */
    fun onMessageShown() {
        local.update { it.copy(message = null) }
    }

    private fun showMessage(message: UiMessage) = local.update { it.copy(message = message) }

    // ---- rename and delete ----

    /** Renames this collection. */
    fun rename(name: String) {
        viewModelScope.launch {
            val result = collections.rename(collectionId, name)
            if (result is CollectionResult.Saved) {
                dialogState.close()
                showMessage(UiMessage(CollectionText.renamed(result.collection.name), canUndo = false))
            }
        }
    }

    /**
     * Deletes this collection. The Collections page shows "deleted" with Undo (through [CollectionDeletionHandoff]);
     * [onDone] is called once it is gone, so the screen can go back.
     */
    fun delete(onDone: () -> Unit) {
        dialogState.close()
        viewModelScope.launch {
            val deleted = collections.delete(collectionId) ?: return@launch // already gone: nothing to hand over
            handoff.deleted.value = deleted
            onDone()
        }
    }

    /** Opens the rename dialog with the current name. */
    fun onOpenRenameDialog() {
        val name = uiState.value.collection?.name ?: return
        dialogState.open(DialogMode.RENAME, collectionId, name)
    }

    /** Opens the delete question. */
    fun onOpenDeleteDialog() {
        val name = uiState.value.collection?.name ?: return
        dialogState.open(DialogMode.DELETE, collectionId, name)
    }

    /** The user typed in the name field. */
    fun onDialogNameChanged(text: String) = dialogState.setName(text)

    /** Closes the open dialog without changing anything. */
    fun onDismissDialog() = dialogState.close()

    // ---- quick share ----

    /** Shares this collection as a file. One at a time; a tap while sharing is ignored. */
    fun onShare() {
        if (local.value.isSharing) return
        local.update { it.copy(isSharing = true) }
        viewModelScope.launch {
            try {
                when (val result = exporter.exportCollection(collectionId)) {
                    is ExportResult.Success -> local.update { it.copy(shareRequest = result.file) }
                    ExportResult.Blocked -> showMessage(UiMessage(CollectionText.NOTHING_TO_SHARE_ONE, canUndo = false))
                    ExportResult.Failed -> showMessage(UiMessage(CollectionText.SHARE_FAILED, canUndo = false))
                }
            } finally {
                local.update { it.copy(isSharing = false) }
            }
        }
    }

    /** The share sheet was opened for the file. */
    fun onShareHandled() {
        local.update { it.copy(shareRequest = null) }
    }

    // ---- Add titles picker ----

    /** Opens the Add titles picker with nothing ticked. */
    fun onOpenPicker() {
        savedState[KEY_PICKER_OPEN] = true
        savedState[KEY_PICKER_TICKED] = arrayListOf<String>()
        savedState[KEY_PICKER_FILTER] = PickerFilter.ALL_SAVED.name
        savedState[KEY_PICKER_QUERY] = ""
    }

    /** Closes the Add titles picker and drops its ticks. */
    fun onClosePicker() {
        savedState[KEY_PICKER_OPEN] = false
    }

    /** Chooses All saved / Liked / Watch later in the picker. */
    fun onPickerFilter(filter: PickerFilter) {
        savedState[KEY_PICKER_FILTER] = filter.name
    }

    /** The user typed in the picker search field. */
    fun onPickerQuery(text: String) {
        savedState[KEY_PICKER_QUERY] = text
    }

    /** Ticks or unticks a row of the picker. Titles already inside, and titles that are not listed, are ignored. */
    fun onPickerToggle(titleId: String) {
        val picker = uiState.value.picker ?: return
        val row = picker.rows.firstOrNull { it.title.id == titleId } ?: return
        if (row.alreadyInside) return
        val now = pickerTicked.value
        savedState[KEY_PICKER_TICKED] = ArrayList(if (titleId in now) now - titleId else now + titleId)
    }

    /** Adds the ticked titles to the collection and closes the picker. Does nothing while nothing is ticked. */
    fun onPickerConfirm() {
        val ticked = pickerTicked.value.toSet()
        val name = uiState.value.collection?.name ?: return
        if (ticked.isEmpty()) return
        viewModelScope.launch {
            val saved = taste.observe(TitleKind.TV, Taste.LIKED).first() + taste.observe(TitleKind.MOVIE, Taste.LIKED).first() +
                watchLater.observe(TitleKind.TV).first() + watchLater.observe(TitleKind.MOVIE).first()
            val titles = saved.distinctBy { it.id }.filter { it.id in ticked }
            val added = collections.addTitles(collectionId, titles)
            savedState[KEY_PICKER_OPEN] = false
            if (added > 0) showMessage(UiMessage(CollectionText.titlesAdded(added, name), canUndo = false))
        }
    }

    private companion object {
        const val KEY_PICKER_OPEN = "picker_open"
        const val KEY_PICKER_TICKED = "picker_ticked"
        const val KEY_PICKER_FILTER = "picker_filter"
        const val KEY_PICKER_QUERY = "picker_query"
    }
}
