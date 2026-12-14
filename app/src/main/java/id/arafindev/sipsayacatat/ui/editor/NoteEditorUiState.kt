package id.arafindev.sipsayacatat.ui.editor

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.richtext.DocumentEditor

enum class EditorSaveStatus {
    IDLE,
    SAVING,
    SAVED
}

data class NoteEditorUiState(
    val isLoading: Boolean = true,
    val isMissingOnDevice: Boolean = false,
    val isSyncingMissingNote: Boolean = false,
    val hasAttemptedCloudSync: Boolean = false,
    val noteId: String = "",
    val title: String = "",
    val blocks: List<Block> = emptyList(),
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val selectionVersion: Int = 0,
    val activeTypingStyles: Set<InlineStyle> = emptySet(),
    val saveStatus: EditorSaveStatus = EditorSaveStatus.IDLE,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val isGuestMode: Boolean = true,
    val showDeleteConfirmation: Boolean = false,
    val deleteCountdownRemainingMs: Long = 0L,
    val deleteCountdownTotalMs: Long = DEFAULT_DELETE_COUNTDOWN_MS,
    val isDeleting: Boolean = false
) {
    val activeBlockType: BlockType
        get() = DocumentEditor.activeBlockTypeAt(blocks, selectionStart, selectionEnd)

    val isDeleteConfirmEnabled: Boolean
        get() = showDeleteConfirmation && deleteCountdownRemainingMs <= 0L && !isDeleting

    val deleteCountdownSeconds: Int
        get() = ((deleteCountdownRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)

    companion object {
        const val DEFAULT_DELETE_COUNTDOWN_MS = 3_000L
    }
}
