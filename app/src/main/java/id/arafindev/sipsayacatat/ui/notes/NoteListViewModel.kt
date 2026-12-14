package id.arafindev.sipsayacatat.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.domain.search.SearchHighlighter
import id.arafindev.sipsayacatat.ui.editor.NoteEditorUiState
import id.arafindev.sipsayacatat.ui.editor.NoteEditorViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class DeleteDialogState(
    val pendingNoteId: String? = null,
    val remainingMs: Long = 0L,
    val totalMs: Long = NoteEditorUiState.DEFAULT_DELETE_COUNTDOWN_MS,
    val isDeleting: Boolean = false
)

class NoteListViewModel(
    private val noteRepository: NoteRepository,
    private val isGuestMode: Boolean = true,
    private val deleteCountdownDurationMs: Long = NoteEditorUiState.DEFAULT_DELETE_COUNTDOWN_MS,
    private val deleteCountdownTickMs: Long = NoteEditorViewModel.DEFAULT_DELETE_COUNTDOWN_TICK_MS
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(NoteSortOrder.LATEST)
    private val deleteDialogState = MutableStateFlow(
        DeleteDialogState(totalMs = deleteCountdownDurationMs)
    )
    private var deleteCountdownJob: Job? = null

    val uiState: StateFlow<NoteListUiState> = combine(
        noteRepository.observeActiveNotes(""),
        searchQuery,
        sortOrder,
        deleteDialogState
    ) { allNotes, query, order, deleteState ->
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
            isGuestMode = isGuestMode,
            pendingDeleteNoteId = deleteState.pendingNoteId,
            deleteCountdownRemainingMs = deleteState.remainingMs,
            deleteCountdownTotalMs = deleteState.totalMs,
            isDeleting = deleteState.isDeleting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NoteListUiState(
            isLoading = true,
            isGuestMode = isGuestMode,
            deleteCountdownTotalMs = deleteCountdownDurationMs
        )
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

    fun onRequestDeleteNote(noteId: String) {
        if (deleteDialogState.value.isDeleting) return
        deleteCountdownJob?.cancel()
        val initialRemaining = deleteCountdownDurationMs.coerceAtLeast(0L)
        deleteDialogState.value = DeleteDialogState(
            pendingNoteId = noteId,
            remainingMs = initialRemaining,
            totalMs = initialRemaining,
            isDeleting = false
        )
        if (initialRemaining <= 0L) return

        deleteCountdownJob = viewModelScope.launch {
            var remaining = initialRemaining
            while (remaining > 0L) {
                val step = minOf(deleteCountdownTickMs, remaining)
                delay(step)
                remaining = (remaining - step).coerceAtLeast(0L)
                deleteDialogState.update { state ->
                    if (state.pendingNoteId != noteId) {
                        state
                    } else {
                        state.copy(remainingMs = remaining)
                    }
                }
            }
        }
    }

    fun onDismissDeleteConfirmation() {
        if (deleteDialogState.value.isDeleting) return
        deleteCountdownJob?.cancel()
        deleteCountdownJob = null
        deleteDialogState.value = DeleteDialogState(totalMs = deleteCountdownDurationMs)
    }

    fun onConfirmDeleteNote() {
        val current = deleteDialogState.value
        val targetId = current.pendingNoteId ?: return
        if (current.remainingMs > 0L || current.isDeleting) return

        deleteCountdownJob?.cancel()
        deleteCountdownJob = null
        deleteDialogState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            noteRepository.softDeleteNote(targetId)
            deleteDialogState.value = DeleteDialogState(totalMs = deleteCountdownDurationMs)
        }
    }

    fun onDeleteNote(noteId: String) {
        viewModelScope.launch {
            noteRepository.softDeleteNote(noteId)
        }
    }

    override fun onCleared() {
        deleteCountdownJob?.cancel()
        super.onCleared()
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
