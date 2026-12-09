package id.arafindev.sipsayacatat.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.data.repository.NoteRepositoryImpl
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.domain.richtext.SpanStyleEditor
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NoteEditorViewModel(
    private val noteId: String,
    private val noteRepository: NoteRepository,
    private val isGuestMode: Boolean = true,
    private val autoSaveDebounceMs: Long = DEFAULT_AUTOSAVE_DEBOUNCE_MS,
    private val blockIdGenerator: () -> String = { "blk_${UUID.randomUUID().toString().take(8)}" }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NoteEditorUiState(isLoading = true, noteId = noteId, isGuestMode = isGuestMode)
    )
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private var loadedNote: Note? = null
    private var autoSaveJob: Job? = null
    private var hasUnsavedChanges: Boolean = false

    init {
        loadNote()
    }

    private fun loadNote() {
        viewModelScope.launch {
            val note = noteRepository.getNoteById(noteId)
            if (note == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMissingOnDevice = true
                    )
                }
            } else {
                loadedNote = note
                val normalizedBlocks = note.blocks
                    .ifEmpty { Note.defaultEmptyBlocks() }
                    .map { it.copy(spans = SpanStyleEditor.normalize(it.spans)) }
                val firstBlock = normalizedBlocks.first()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMissingOnDevice = false,
                        noteId = note.id,
                        title = note.title,
                        blocks = normalizedBlocks,
                        activeBlockId = firstBlock.id,
                        activeSelectionStart = 0,
                        activeSelectionEnd = 0,
                        activeTypingStyles = SpanStyleEditor.activeStylesAt(firstBlock.spans, 0, 0),
                        saveStatus = EditorSaveStatus.SAVED
                    )
                }
            }
        }
    }

    fun onTitleChange(newTitle: String) {
        val clamped = newTitle.take(NoteRepositoryImpl.MAX_TITLE_LENGTH)
        _uiState.update { it.copy(title = clamped, saveStatus = EditorSaveStatus.SAVING) }
        scheduleAutoSave()
    }

    fun onBlockSelectionChange(blockId: String, start: Int, end: Int) {
        _uiState.update { state ->
            val block = state.blocks.firstOrNull { it.id == blockId } ?: return@update state
            val activeStyles = SpanStyleEditor.activeStylesAt(block.spans, start, end)
            state.copy(
                activeBlockId = blockId,
                activeSelectionStart = start,
                activeSelectionEnd = end,
                activeTypingStyles = activeStyles
            )
        }
    }

    fun onBlockTextChange(blockId: String, newText: String, selectionStart: Int, selectionEnd: Int) {
        val newlineIndex = newText.indexOf('\n')
        if (newlineIndex >= 0) {
            handleNewlineSplit(blockId = blockId, newText = newText, newlineIndex = newlineIndex)
            return
        }

        _uiState.update { state ->
            val typingStyles = if (state.activeBlockId == blockId) {
                state.activeTypingStyles
            } else {
                emptySet()
            }
            val updatedBlocks = state.blocks.map { block ->
                if (block.id == blockId) {
                    val newSpans = SpanStyleEditor.applyTextDiff(
                        spans = block.spans,
                        newText = newText,
                        activeTypingStyles = typingStyles
                    )
                    block.copy(spans = newSpans)
                } else {
                    block
                }
            }
            state.copy(
                blocks = updatedBlocks,
                activeBlockId = blockId,
                activeSelectionStart = selectionStart,
                activeSelectionEnd = selectionEnd,
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    private fun handleNewlineSplit(blockId: String, newText: String, newlineIndex: Int) {
        _uiState.update { state ->
            val index = state.blocks.indexOfFirst { it.id == blockId }
            if (index < 0) return@update state

            val original = state.blocks[index]
            val textWithoutNewline = newText.removeRange(newlineIndex, newlineIndex + 1)
            val diffedSpans = SpanStyleEditor.applyTextDiff(
                spans = original.spans,
                newText = textWithoutNewline,
                activeTypingStyles = state.activeTypingStyles
            )
            val updatedOriginal = original.copy(spans = diffedSpans)
            val newBlockId = blockIdGenerator()
            val (firstBlock, secondBlock) = SpanStyleEditor.splitBlockAt(
                block = updatedOriginal,
                cursorIndex = newlineIndex,
                newBlockId = newBlockId
            )

            val mutableBlocks = state.blocks.toMutableList()
            mutableBlocks[index] = firstBlock
            mutableBlocks.add(index + 1, secondBlock)

            state.copy(
                blocks = mutableBlocks,
                activeBlockId = secondBlock.id,
                activeSelectionStart = 0,
                activeSelectionEnd = 0,
                activeTypingStyles = SpanStyleEditor.activeStylesAt(secondBlock.spans, 0, 0),
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onChangeBlockType(newType: BlockType) {
        _uiState.update { state ->
            val targetId = state.activeBlock?.id ?: return@update state
            val updatedBlocks = state.blocks.map { block ->
                if (block.id == targetId) {
                    SpanStyleEditor.changeBlockType(block, newType)
                } else {
                    block
                }
            }
            state.copy(
                blocks = updatedBlocks,
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onToggleInlineStyle(style: InlineStyle) {
        var didMutateSpans = false
        _uiState.update { state ->
            val targetBlock = state.activeBlock ?: return@update state
            val hasSelection = state.activeSelectionStart != state.activeSelectionEnd
            if (hasSelection) {
                didMutateSpans = true
                val newSpans = SpanStyleEditor.toggleStyle(
                    spans = targetBlock.spans,
                    start = state.activeSelectionStart,
                    end = state.activeSelectionEnd,
                    style = style
                )
                val updatedBlocks = state.blocks.map { block ->
                    if (block.id == targetBlock.id) block.copy(spans = newSpans) else block
                }
                val refreshedStyles = SpanStyleEditor.activeStylesAt(
                    spans = newSpans,
                    start = state.activeSelectionStart,
                    end = state.activeSelectionEnd
                )
                state.copy(
                    blocks = updatedBlocks,
                    activeTypingStyles = refreshedStyles,
                    saveStatus = EditorSaveStatus.SAVING
                )
            } else {
                val toggledTyping = if (style in state.activeTypingStyles) {
                    state.activeTypingStyles - style
                } else {
                    state.activeTypingStyles + style
                }
                state.copy(activeTypingStyles = toggledTyping)
            }
        }
        if (didMutateSpans) {
            scheduleAutoSave()
        }
    }

    fun onAddBlock(type: BlockType = BlockType.BODY) {
        val newBlock = Block(
            id = blockIdGenerator(),
            type = type,
            spans = listOf(TextSpan(text = ""))
        )
        _uiState.update { state ->
            state.copy(
                blocks = state.blocks + newBlock,
                activeBlockId = newBlock.id,
                activeSelectionStart = 0,
                activeSelectionEnd = 0,
                activeTypingStyles = emptySet(),
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onRemoveOrMergeBlock(blockId: String) {
        _uiState.update { state ->
            if (state.blocks.size <= 1) return@update state
            val index = state.blocks.indexOfFirst { it.id == blockId }
            if (index < 0) return@update state

            val mutableBlocks = state.blocks.toMutableList()
            val removed = mutableBlocks.removeAt(index)
            val focusBlock = if (index > 0) {
                val previous = mutableBlocks[index - 1]
                val merged = SpanStyleEditor.mergeBlocks(previous, removed)
                mutableBlocks[index - 1] = merged
                merged
            } else {
                mutableBlocks.first()
            }
            val cursorEnd = SpanStyleEditor.plainText(focusBlock.spans).length

            state.copy(
                blocks = mutableBlocks,
                activeBlockId = focusBlock.id,
                activeSelectionStart = cursorEnd,
                activeSelectionEnd = cursorEnd,
                activeTypingStyles = SpanStyleEditor.activeStylesAt(focusBlock.spans, cursorEnd, cursorEnd),
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onDeleteCurrentNote(onDeleted: () -> Unit) {
        autoSaveJob?.cancel()
        hasUnsavedChanges = false
        viewModelScope.launch {
            noteRepository.softDeleteNote(noteId)
            onDeleted()
        }
    }

    fun flushSaveNow() {
        autoSaveJob?.cancel()
        if (!hasUnsavedChanges) return
        viewModelScope.launch {
            persistCurrentState()
        }
    }

    private fun scheduleAutoSave() {
        hasUnsavedChanges = true
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(autoSaveDebounceMs)
            persistCurrentState()
        }
    }

    private suspend fun persistCurrentState() {
        val base = loadedNote ?: return
        val state = _uiState.value
        val updated = base.copy(
            title = state.title,
            blocks = state.blocks
        )
        noteRepository.saveNote(updated)
        loadedNote = updated
        hasUnsavedChanges = false
        _uiState.update { it.copy(saveStatus = EditorSaveStatus.SAVED) }
    }

    override fun onCleared() {
        autoSaveJob?.cancel()
        super.onCleared()
    }

    class Factory(private val noteId: String, private val noteRepository: NoteRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(NoteEditorViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return NoteEditorViewModel(noteId = noteId, noteRepository = noteRepository) as T
        }
    }

    companion object {
        const val DEFAULT_AUTOSAVE_DEBOUNCE_MS = 600L
    }
}
