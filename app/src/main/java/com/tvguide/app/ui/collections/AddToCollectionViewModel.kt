package com.tvguide.app.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.domain.collections.AddToCollectionLabel
import com.tvguide.app.domain.collections.CollectionRepository
import com.tvguide.app.domain.collections.CollectionResult
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.model.Title
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One tick row of the Add to collection sheet. */
data class CollectionRowState(val collection: TitleCollection, val containsTitle: Boolean)

/** What the "Add to collection" button and sheet of the detail screen show for one title. */
data class AddToCollectionUiState(
    /** One row per collection, newest created first. */
    val rows: List<CollectionRowState>,
    /** "Add to collection", "In <name>" or "In N collections". */
    val buttonLabel: String,
    /** True when the title is in at least one collection (the button is highlighted). */
    val isInAny: Boolean,
)

/** The "Add to collection" button and sheet of the title detail screen. Every tap applies at once. */
@HiltViewModel
class AddToCollectionViewModel @Inject constructor(
    private val repository: CollectionRepository,
) : ViewModel() {
    /** The sheet state for [title]; follows every change while it is open. */
    fun stateFor(title: Title): Flow<AddToCollectionUiState> = repository.observeAll().map { all ->
        val holding = all.filter { it.contains(title.id) }
        AddToCollectionUiState(
            rows = all.map { CollectionRowState(it, it.contains(title.id)) },
            buttonLabel = AddToCollectionLabel.of(holding),
            isInAny = holding.isNotEmpty(),
        )
    }

    /** Adds the title to the collection, or removes it when it is inside. Returns the message, or null when the collection is gone. */
    suspend fun toggle(collectionId: Long, title: Title): String? {
        val collection = repository.snapshot().firstOrNull { it.id == collectionId } ?: return null
        return if (repository.toggleTitle(collectionId, title)) CollectionText.addedTo(collection.name) else CollectionText.removedFrom(collection.name)
    }

    /** Creates a collection with the title inside. */
    suspend fun createWithTitle(name: String, title: Title): CollectionResult = repository.create(name, listOf(title))

    /** The collection names as saved, to check the name dialog live. */
    suspend fun collections(): List<TitleCollection> = repository.snapshot()
}

/** App-wide view of the collections for the frame: the More menu count and which collection pages may stay open. */
@HiltViewModel
class CollectionsAppViewModel @Inject constructor(
    private val repository: CollectionRepository,
) : ViewModel() {
    /** All collections; null while loading. */
    val collections: StateFlow<List<TitleCollection>?> =
        repository.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
