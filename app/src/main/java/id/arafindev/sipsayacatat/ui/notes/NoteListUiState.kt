package id.arafindev.sipsayacatat.ui.notes

import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder

data class NoteListUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val sortOrder: NoteSortOrder = NoteSortOrder.LATEST,
    val notes: List<Note> = emptyList(),
    val isGuestMode: Boolean = true
) {
    val isSearchActive: Boolean
        get() = searchQuery.isNotBlank()
}
