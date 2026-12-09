package id.arafindev.sipsayacatat.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.domain.search.SearchHighlighter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NoteListViewModel(private val noteRepository: NoteRepository, private val isGuestMode: Boolean = true) :
    ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(NoteSortOrder.LATEST)

    val uiState: StateFlow<NoteListUiState> = combine(
        noteRepository.observeActiveNotes(""),
        searchQuery,
        sortOrder
    ) { allNotes, query, order ->
        val filtered = allNotes.filter { note ->
            SearchHighlighter.matchesNote(
                title = note.title,
                fullBodyText = note.fullPlainText(),
                query = query
            )
        }
        val sorted = when (order) {
            NoteSortOrder.LATEST -> filtered.sortedByDescending { it.updatedAt }
            NoteSortOrder.OLDEST -> filtered.sortedBy { it.updatedAt }
        }
        NoteListUiState(
            isLoading = false,
            searchQuery = query,
            sortOrder = order,
            notes = sorted,
            isGuestMode = isGuestMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NoteListUiState(isLoading = true, isGuestMode = isGuestMode)
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSortOrderChange(order: NoteSortOrder) {
        sortOrder.value = order
    }

    fun onCreateNote(defaultTitle: String = "", onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val created = noteRepository.createLocalNote(title = defaultTitle)
            onCreated(created.id)
        }
    }

    fun onDeleteNote(noteId: String) {
        viewModelScope.launch {
            noteRepository.softDeleteNote(noteId)
        }
    }

    class Factory(private val noteRepository: NoteRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(NoteListViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return NoteListViewModel(noteRepository = noteRepository) as T
        }
    }
}
