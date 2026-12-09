package id.arafindev.sipsayacatat.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NoteListViewModel(private val noteRepository: NoteRepository, private val isGuestMode: Boolean = true) :
    ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<NoteListUiState> = searchQuery
        .flatMapLatest { query ->
            noteRepository.observeActiveNotes(query)
        }
        .combine(searchQuery) { notes, query ->
            NoteListUiState(
                isLoading = false,
                searchQuery = query,
                notes = notes,
                isGuestMode = isGuestMode
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NoteListUiState(isLoading = true, isGuestMode = isGuestMode)
        )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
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
