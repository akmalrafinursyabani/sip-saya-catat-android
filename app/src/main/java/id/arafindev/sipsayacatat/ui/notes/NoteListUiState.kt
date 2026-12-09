package id.arafindev.sipsayacatat.ui.notes

import id.arafindev.sipsayacatat.domain.model.Note

data class NoteListUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val notes: List<Note> = emptyList(),
    val isGuestMode: Boolean = true
) {
    val isSearchActive: Boolean
        get() = searchQuery.isNotBlank()
}
