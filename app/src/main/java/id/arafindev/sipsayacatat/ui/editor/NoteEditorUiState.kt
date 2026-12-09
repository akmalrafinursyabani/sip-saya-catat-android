package id.arafindev.sipsayacatat.ui.editor

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle

enum class EditorSaveStatus {
    IDLE,
    SAVING,
    SAVED
}

data class NoteEditorUiState(
    val isLoading: Boolean = true,
    val isMissingOnDevice: Boolean = false,
    val noteId: String = "",
    val title: String = "",
    val blocks: List<Block> = emptyList(),
    val activeBlockId: String = "",
    val activeSelectionStart: Int = 0,
    val activeSelectionEnd: Int = 0,
    val activeTypingStyles: Set<InlineStyle> = emptySet(),
    val saveStatus: EditorSaveStatus = EditorSaveStatus.IDLE,
    val isGuestMode: Boolean = true
) {
    val activeBlock: Block?
        get() = blocks.firstOrNull { it.id == activeBlockId } ?: blocks.firstOrNull()

    val activeBlockType: BlockType
        get() = activeBlock?.type ?: BlockType.BODY
}
