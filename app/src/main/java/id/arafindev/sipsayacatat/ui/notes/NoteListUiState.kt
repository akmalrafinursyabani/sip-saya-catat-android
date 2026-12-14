package id.arafindev.sipsayacatat.ui.notes

import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder
import id.arafindev.sipsayacatat.ui.editor.NoteEditorUiState

data class NoteListUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val sortOrder: NoteSortOrder = NoteSortOrder.LATEST,
    val notes: List<Note> = emptyList(),
    val isGuestMode: Boolean = true,
    val pendingDeleteNoteId: String? = null,
    val deleteCountdownRemainingMs: Long = 0L,
    val deleteCountdownTotalMs: Long = NoteEditorUiState.DEFAULT_DELETE_COUNTDOWN_MS,
    val isDeleting: Boolean = false
) {
    val isSearchActive: Boolean
        get() = searchQuery.isNotBlank()

    val isDeleteConfirmEnabled: Boolean
        get() = pendingDeleteNoteId != null && deleteCountdownRemainingMs <= 0L && !isDeleting
}
