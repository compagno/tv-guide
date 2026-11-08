package com.tvguide.app.ui.exchange

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.system.PickedFileReader
import com.tvguide.app.domain.exchange.DecodeResult
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.exchange.CollectionImportResult
import com.tvguide.app.domain.exchange.ExportResult
import com.tvguide.app.domain.exchange.ExportSelection
import com.tvguide.app.domain.exchange.ExportedFile
import com.tvguide.app.domain.exchange.ImportMode
import com.tvguide.app.domain.exchange.ImportPreview
import com.tvguide.app.domain.exchange.ImportSession
import com.tvguide.app.domain.exchange.ImportUndo
import com.tvguide.app.domain.exchange.LastExport
import com.tvguide.app.domain.exchange.LastExportStore
import com.tvguide.app.domain.exchange.ListsExporter
import com.tvguide.app.domain.exchange.ListsFile
import com.tvguide.app.domain.exchange.ListsFileCodec
import com.tvguide.app.domain.exchange.ListsTransfer
import com.tvguide.app.domain.exchange.TransferList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/** Where the Export card is: nothing running, creating the file, or the last try failed. */
enum class ExportPhase { IDLE, CREATING, FAILED }

/** Why a picked file cannot be imported. */
enum class ImportProblem { INVALID, NEWER_VERSION, EMPTY }

/** What one list did in a finished import, for the result sheet. */
data class ResultLine(val list: TransferList, val mode: ImportMode, val added: Int, val removed: Int)

/** The Import sheet. [None] means it is closed. */
sealed interface ImportUi {
    data object None : ImportUi

    /** The user is choosing. [expanded] are the lists whose new titles are unfolded. */
    data class Review(
        val fileName: String,
        val exportedAt: Instant?,
        val file: ListsFile,
        val session: ImportSession,
        val expanded: Set<TransferList>,
        /** The collections (by file name) whose new titles are unfolded. */
        val expandedCollections: Set<String> = emptySet(),
    ) : ImportUi

    /** The file cannot be imported. */
    data class Problem(val problem: ImportProblem) : ImportUi

    /** The import is done; the user may undo it. */
    data class Result(val lines: List<ResultLine>, val collections: List<CollectionImportResult> = emptyList()) : ImportUi
}

/** A short message shown in the snackbar, with Undo for an import. */
data class ExchangeMessage(val text: String, val canUndo: Boolean)

/** Everything the Export and import page shows. */
data class ExportImportUiState(
    val selection: ExportSelection = ExportSelection.initial(emptyMap()),
    /** The collections on this phone (newest created first), listed under "Collections" on the Export card. */
    val collections: List<TitleCollection> = emptyList(),
    val lastExport: LastExport? = null,
    val exportPhase: ExportPhase = ExportPhase.IDLE,
    /** A freshly made file waiting for the share sheet; cleared by [ExportImportViewModel.shareSheetOpened]. */
    val fileToShare: ExportedFile? = null,
    val import: ImportUi = ImportUi.None,
    val message: ExchangeMessage? = null,
)

/**
 * State and actions of the Export and import page. The rules live in `domain/exchange`; this class only connects
 * them to the screen and keeps the state across rotation (the ViewModel survives it, so ticks and an open Import
 * sheet stay as they were). After process death the Import sheet is NOT restored: the user picks the file again.
 */
@HiltViewModel
class ExportImportViewModel internal constructor(
    private val transfer: ListsTransfer,
    private val exporter: ListsExporter,
    private val lastExportStore: LastExportStore,
    private val fileReader: PickedFileReader,
    private val workDispatcher: CoroutineDispatcher,
) : ViewModel() {
    /** Used by Hilt. Reading and checking a file runs on [Dispatchers.Default], never on the main thread. */
    @Inject
    constructor(
        transfer: ListsTransfer,
        exporter: ListsExporter,
        lastExportStore: LastExportStore,
        fileReader: PickedFileReader,
    ) : this(transfer, exporter, lastExportStore, fileReader, Dispatchers.Default)

    private val _uiState = MutableStateFlow(ExportImportUiState())

    /** The page state. */
    val uiState: StateFlow<ExportImportUiState> = _uiState.asStateFlow()

    /** The undo of the import that was just done; kept until the next import or until it is used. */
    private var lastImportUndo: ImportUndo? = null

    /** True while an import or an undo is running, so a double tap cannot run it twice. */
    private var busy = false

    init {
        viewModelScope.launch {
            lastExportStore.lastExport.collect { last -> _uiState.update { it.copy(lastExport = last) } }
        }
    }

    /** Reloads the list sizes. Called when the page opens; ticks the user switched off stay off. */
    fun refresh() {
        viewModelScope.launch {
            val counts = transfer.counts()
            val collections = transfer.currentCollections()
            val collectionCounts = collections.associate { it.id to it.entries.size }
            _uiState.update { state ->
                state.copy(selection = state.selection.refreshedWith(counts, collectionCounts), collections = collections)
            }
        }
    }

    /** A list was ticked or unticked on the Export card. */
    fun toggleExportList(list: TransferList) {
        _uiState.update { it.copy(selection = it.selection.toggle(list)) }
    }

    /** One collection was ticked or unticked on the Export card. */
    fun toggleExportCollection(id: Long) {
        _uiState.update { it.copy(selection = it.selection.toggleCollection(id)) }
    }

    /** The "Collections" parent row was tapped: all collections are ticked or unticked. */
    fun toggleAllExportCollections() {
        _uiState.update { it.copy(selection = it.selection.toggleAllCollections()) }
    }

    /** The Export button was tapped. */
    fun export() {
        val selection = _uiState.value.selection
        if (!selection.canExport || _uiState.value.exportPhase == ExportPhase.CREATING) return
        _uiState.update { it.copy(exportPhase = ExportPhase.CREATING) }
        viewModelScope.launch {
            when (val result = exporter.export(selection)) {
                is ExportResult.Success -> _uiState.update { it.copy(exportPhase = ExportPhase.IDLE, fileToShare = result.file) }
                ExportResult.Blocked -> {
                    _uiState.update { it.copy(exportPhase = ExportPhase.IDLE) }
                    refresh()
                }
                ExportResult.Failed -> _uiState.update { it.copy(exportPhase = ExportPhase.FAILED) }
            }
        }
    }

    /** The share sheet was opened for the file. */
    fun shareSheetOpened() {
        _uiState.update { it.copy(fileToShare = null, message = ExchangeMessage(FILE_CREATED_MESSAGE, canUndo = false)) }
    }

    /** The share sheet could not be opened (no app can take the file). */
    fun shareSheetFailed() {
        _uiState.update { it.copy(fileToShare = null, exportPhase = ExportPhase.FAILED) }
    }

    /** The user picked a file in the system picker. Reading and checking it runs off the main thread. */
    fun onFilePicked(location: String) {
        viewModelScope.launch {
            val problemOrReview = try {
                withContext(workDispatcher) {
                    val picked = fileReader.read(location)
                    when (val decoded = ListsFileCodec.decode(picked.text)) {
                        DecodeResult.Invalid -> ImportUi.Problem(ImportProblem.INVALID)
                        is DecodeResult.NewerVersion -> ImportUi.Problem(ImportProblem.NEWER_VERSION)
                        is DecodeResult.Valid -> reviewOf(picked.name, decoded.file)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ImportUi.Problem(ImportProblem.INVALID)
            }
            _uiState.update { it.copy(import = problemOrReview) }
        }
    }

    private suspend fun reviewOf(name: String, file: ListsFile): ImportUi {
        val preview = ImportPreview.build(file, transfer.currentLists(), transfer.currentCollections())
        if (preview.isFileEmpty) return ImportUi.Problem(ImportProblem.EMPTY)
        return ImportUi.Review(name, file.exportedAt, file, ImportSession.start(preview), expanded = preview.lists.map { it.list }.toSet())
    }

    /** Changes the session of the open Import sheet. */
    fun updateSession(change: (ImportSession) -> ImportSession) {
        _uiState.update { state ->
            val review = state.import as? ImportUi.Review ?: return@update state
            state.copy(import = review.copy(session = change(review.session)))
        }
    }

    /** Unfolds or folds the list of new titles of [list]. */
    fun toggleExpanded(list: TransferList) {
        _uiState.update { state ->
            val review = state.import as? ImportUi.Review ?: return@update state
            val now = if (list in review.expanded) review.expanded - list else review.expanded + list
            state.copy(import = review.copy(expanded = now))
        }
    }

    /** Unfolds or folds the list of new titles of the collection called [name]. */
    fun toggleCollectionExpanded(name: String) {
        _uiState.update { state ->
            val review = state.import as? ImportUi.Review ?: return@update state
            val now = if (name in review.expandedCollections) review.expandedCollections - name else review.expandedCollections + name
            state.copy(import = review.copy(expandedCollections = now))
        }
    }

    /** The confirm button of the Import sheet. A second tap while the import runs is ignored. */
    fun confirmImport() {
        val review = _uiState.value.import as? ImportUi.Review ?: return
        if (!review.session.canConfirm || busy) return
        busy = true
        viewModelScope.launch {
            try {
                val session = review.session
                val outcome = transfer.import(review.file, session.toRequest())
                lastImportUndo = outcome.undo
                val lines = session.preview.lists.filter { session.isEnabled(it.list) }.map { preview ->
                    when (session.modeOf(preview.list)) {
                        ImportMode.MERGE -> ResultLine(preview.list, ImportMode.MERGE, session.tickedCount(preview.list), 0)
                        ImportMode.REPLACE -> ResultLine(preview.list, ImportMode.REPLACE, preview.newTitles.size, preview.removedTitles.size)
                    }
                }
                _uiState.update { it.copy(import = ImportUi.Result(lines, outcome.collections)) }
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(import = ImportUi.None, message = ExchangeMessage(IMPORT_FAILED_MESSAGE, canUndo = false)) }
            } finally {
                busy = false
            }
        }
    }

    /** Closes the Import sheet without changing anything (before the import) or keeps the result (after). */
    fun closeImport() {
        _uiState.update { state ->
            val wasResult = state.import is ImportUi.Result
            state.copy(import = ImportUi.None, message = if (wasResult) ExchangeMessage(IMPORTED_MESSAGE, canUndo = true) else state.message)
        }
    }

    /**
     * Undo import, from the result sheet or from the snackbar. It puts the whole lists back as they were before the
     * import, so likes and dislikes made after the import are undone too. The undo is kept until it succeeded.
     */
    fun undoImport() {
        val undo = lastImportUndo ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                transfer.undo(undo)
                lastImportUndo = null
                _uiState.update { it.copy(import = ImportUi.None, message = ExchangeMessage(UNDONE_MESSAGE, canUndo = false)) }
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(message = ExchangeMessage(UNDO_FAILED_MESSAGE, canUndo = false)) }
            } finally {
                busy = false
            }
        }
    }

    /** The snackbar was shown and finished. */
    fun messageShown() {
        _uiState.update { it.copy(message = null) }
    }

    companion object {
        const val FILE_CREATED_MESSAGE = "File created. Pick an app to send it."
        const val IMPORTED_MESSAGE = "Import finished"
        const val IMPORT_FAILED_MESSAGE = "Import failed. Please try again."
        const val UNDO_FAILED_MESSAGE = "Could not undo. Please try again."
        const val UNDONE_MESSAGE = "Import undone. Your lists and collections are as before."
    }
}
