package com.tvguide.app.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.TitleCache
import com.tvguide.app.domain.search.SearchRequest
import com.tvguide.app.domain.search.SearchState
import com.tvguide.app.domain.search.TitleSearcher
import com.tvguide.app.domain.taste.Taste
import com.tvguide.app.domain.taste.TasteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the search part of the Home screen draws. */
data class SearchUiState(
    val query: String = "",
    val kind: TitleKind = TitleKind.TV,
    val filters: Filters = Filters.NONE,
    val state: SearchState = SearchState.Idle,
    /** True after the user answered "Cancel" to the mobile-data question (design state "skipped"). */
    val mobileDeclined: Boolean = false,
    /** Ids of liked and disliked titles, so result cards can be marked. Search never hides disliked titles. */
    val likedIds: Set<String> = emptySet(),
    val dislikedIds: Set<String> = emptySet(),
)

/**
 * Owns the search text (SavedStateHandle, so it survives rotation) and the one-search mobile data consent
 * (memory only, so it is never remembered). Section and filters come from [preferences]; saved titles of the
 * section from [cache]. Whenever the text, the section or the filters change, a new search replaces the old one
 * and the consent is forgotten. A typed text only starts a search after the user paused for [QUERY_DEBOUNCE_MILLIS]
 * (clearing the field and section/filter changes act at once); the timeout lives in `TitleSearch`.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val preferences: UserPreferencesStore,
    private val cache: TitleCache,
    taste: TasteRepository,
    private val searcher: TitleSearcher,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private enum class Command { RETRY, SEARCH_WITH_MOBILE_DATA, DECLINE_MOBILE_DATA }

    private data class Input(val query: String, val kind: TitleKind, val filters: Filters)

    private val queryFlow = savedState.getStateFlow(KEY_QUERY, "")

    /**
     * The text the search runs for: [queryFlow] after a typing pause. An empty text passes at once (so clearing the
     * field never waits and cancels a pending search), and the same text twice in a row is dropped.
     */
    private val settledQuery = queryFlow
        .debounce { text -> if (text.isBlank()) 0L else QUERY_DEBOUNCE_MILLIS }
        .distinctUntilChanged()
    private val commands = MutableSharedFlow<Command>(extraBufferCapacity = COMMAND_BUFFER)
    private val _uiState = MutableStateFlow(SearchUiState(query = queryFlow.value))

    /** Everything the search UI draws: the search state plus the like / dislike marks (which can change at any time). */
    val uiState: StateFlow<SearchUiState> = combine(
        _uiState, queryFlow, taste.observeIds(Taste.LIKED), taste.observeIds(Taste.DISLIKED),
    ) { state, typed, liked, disliked -> state.copy(query = typed, likedIds = liked, dislikedIds = disliked) } // the field shows every keystroke at once
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchUiState(query = queryFlow.value))

    init {
        val inputs = combine(
            settledQuery,
            // "Show disliked" is dropped (forScan): searching ignores dislikes, so toggling it must not restart the search.
            preferences.preferences.map { it.kind to it.filters.forScan(it.kind) }.distinctUntilChanged(),
        ) { query, (kind, filters) -> Input(query, kind, filters) }
        viewModelScope.launch { inputs.collectLatest { handle(it) } }
    }

    /** Called on every keystroke. */
    fun setQuery(text: String) {
        savedState[KEY_QUERY] = text
    }

    /** Runs the same search again (after an error). */
    fun retry() {
        commands.tryEmit(Command.RETRY)
    }

    /** "Search online with mobile data": allowed for this one search only. */
    fun searchWithMobileData() {
        commands.tryEmit(Command.SEARCH_WITH_MOBILE_DATA)
    }

    /** "Cancel" on the mobile-data question. */
    fun declineMobileData() {
        commands.tryEmit(Command.DECLINE_MOBILE_DATA)
    }

    /** Lives as long as the current text + section + filters stay the same; collectLatest cancels it on any change. */
    private suspend fun handle(input: Input) = coroutineScope {
        // The previous state stays visible until the new search says something, so the screen does not flicker.
        _uiState.update {
            SearchUiState(input.query, input.kind, input.filters, if (input.query.isBlank()) SearchState.Idle else it.state)
        }
        if (input.query.isBlank()) return@coroutineScope

        var searchJob: Job? = null
        fun startSearch(allowMobileData: Boolean) {
            searchJob?.cancel()
            searchJob = launch {
                val request = SearchRequest(input.query, input.kind, input.filters, cache.load(input.kind), allowMobileData)
                searcher.search(request).collect { state -> _uiState.update { it.copy(state = state) } }
            }
        }

        var allowMobileData = false
        startSearch(allowMobileData)
        commands.collect { command ->
            when (command) {
                Command.RETRY -> startSearch(allowMobileData)
                Command.SEARCH_WITH_MOBILE_DATA -> {
                    allowMobileData = true
                    _uiState.update { it.copy(mobileDeclined = false) }
                    startSearch(allowMobileData)
                }
                Command.DECLINE_MOBILE_DATA -> _uiState.update { it.copy(mobileDeclined = true) }
            }
        }
    }

    companion object {
        /** How long the user must stop typing before a search starts. */
        const val QUERY_DEBOUNCE_MILLIS = 400L

        private const val KEY_QUERY = "search_query"
        private const val COMMAND_BUFFER = 8
    }
}
