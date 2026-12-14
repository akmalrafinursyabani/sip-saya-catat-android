package id.arafindev.sipsayacatat.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.data.repository.NoteRepositoryImpl
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.domain.richtext.DocumentEditor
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
    private val deleteCountdownDurationMs: Long = NoteEditorUiState.DEFAULT_DELETE_COUNTDOWN_MS,
    private val deleteCountdownTickMs: Long = DEFAULT_DELETE_COUNTDOWN_TICK_MS,
    private val blockIdGenerator: () -> String = { "blk_${UUID.randomUUID().toString().take(8)}" }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NoteEditorUiState(
            isLoading = true,
            noteId = noteId,
            isGuestMode = isGuestMode,
            deleteCountdownTotalMs = deleteCountdownDurationMs
        )
    )
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private var loadedNote: Note? = null
    private var autoSaveJob: Job? = null
    private var deleteCountdownJob: Job? = null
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
                val initialCursor = DocumentEditor.plainText(normalizedBlocks).length
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMissingOnDevice = false,
                        noteId = note.id,
                        title = note.title,
                        blocks = normalizedBlocks,
                        selectionStart = initialCursor,
                        selectionEnd = initialCursor,
                        selectionVersion = it.selectionVersion + 1,
                        activeTypingStyles = DocumentEditor.activeStylesAt(
                            normalizedBlocks,
                            initialCursor,
                            initialCursor
                        ),
                        saveStatus = EditorSaveStatus.SAVED,
                        syncStatus = note.syncStatus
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

    fun onDocumentSelectionChange(start: Int, end: Int) {
        _uiState.update { state ->
            if (state.selectionStart == start && state.selectionEnd == end) {
                return@update state
            }
            val activeStyles = DocumentEditor.activeStylesAt(state.blocks, start, end)
            state.copy(
                selectionStart = start,
                selectionEnd = end,
                activeTypingStyles = activeStyles
            )
        }
    }

    fun onDocumentTextChange(newText: String, selectionStart: Int, selectionEnd: Int) {
        _uiState.update { state ->
            val editResult = DocumentEditor.applyDocumentEdit(
                blocks = state.blocks,
                newText = newText,
                selectionStart = selectionStart,
                selectionEnd = selectionEnd,
                activeTypingStyles = state.activeTypingStyles,
                blockIdGenerator = blockIdGenerator
            )
            val enteredNewLine = newText.endsWith('\n') ||
                (
                    selectionStart > 0 &&
                        selectionStart <= newText.length &&
                        newText[selectionStart - 1] == '\n'
                    )
            val refreshedStyles = if (enteredNewLine || editResult.didAdjustSelection) {
                DocumentEditor.activeStylesAt(
                    editResult.blocks,
                    editResult.selectionStart,
                    editResult.selectionEnd
                )
            } else {
                state.activeTypingStyles
            }
            state.copy(
                blocks = editResult.blocks,
                selectionStart = editResult.selectionStart,
                selectionEnd = editResult.selectionEnd,
                selectionVersion = if (editResult.didAdjustSelection) {
                    state.selectionVersion + 1
                } else {
                    state.selectionVersion
                },
                activeTypingStyles = refreshedStyles,
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onChangeBlockType(newType: BlockType) {
        _uiState.update { state ->
            val result = DocumentEditor.toggleOrSetBlockTypeWithSelection(
                blocks = state.blocks,
                selectionStart = state.selectionStart,
                selectionEnd = state.selectionEnd,
                targetType = newType
            )
            state.copy(
                blocks = result.blocks,
                selectionStart = result.selectionStart,
                selectionEnd = result.selectionEnd,
                selectionVersion = if (result.didAdjustSelection) {
                    state.selectionVersion + 1
                } else {
                    state.selectionVersion
                },
                saveStatus = EditorSaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onToggleInlineStyle(style: InlineStyle) {
        var didMutateSpans = false
        _uiState.update { state ->
            val hasSelection = state.selectionStart != state.selectionEnd
            if (hasSelection) {
                didMutateSpans = true
                val updatedBlocks = DocumentEditor.toggleStyle(
                    blocks = state.blocks,
                    selectionStart = state.selectionStart,
                    selectionEnd = state.selectionEnd,
                    style = style
                )
                val refreshedStyles = DocumentEditor.activeStylesAt(
                    blocks = updatedBlocks,
                    selectionStart = state.selectionStart,
                    selectionEnd = state.selectionEnd
                )
                state.copy(
                    blocks = updatedBlocks,
                    selectionVersion = state.selectionVersion + 1,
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

    fun onRequestDeleteNote() {
        val current = _uiState.value
        if (current.isLoading || current.isMissingOnDevice || current.isDeleting) return
        deleteCountdownJob?.cancel()
        val initialRemaining = deleteCountdownDurationMs.coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                showDeleteConfirmation = true,
                deleteCountdownRemainingMs = initialRemaining,
                deleteCountdownTotalMs = initialRemaining
            )
        }
        if (initialRemaining <= 0L) return

        deleteCountdownJob = viewModelScope.launch {
            var remaining = initialRemaining
            while (remaining > 0L) {
                val step = minOf(deleteCountdownTickMs, remaining)
                delay(step)
                remaining = (remaining - step).coerceAtLeast(0L)
                _uiState.update { state ->
                    if (!state.showDeleteConfirmation) {
                        state
                    } else {
                        state.copy(deleteCountdownRemainingMs = remaining)
                    }
                }
            }
        }
    }

    fun onDismissDeleteConfirmation() {
        if (_uiState.value.isDeleting) return
        deleteCountdownJob?.cancel()
        deleteCountdownJob = null
        _uiState.update {
            it.copy(
                showDeleteConfirmation = false,
                deleteCountdownRemainingMs = 0L
            )
        }
    }

    fun onConfirmDeleteNote(onDeleted: () -> Unit) {
        if (!_uiState.value.isDeleteConfirmEnabled) return
        deleteCountdownJob?.cancel()
        deleteCountdownJob = null
        autoSaveJob?.cancel()
        hasUnsavedChanges = false
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            noteRepository.softDeleteNote(noteId)
            _uiState.update {
                it.copy(
                    showDeleteConfirmation = false,
                    deleteCountdownRemainingMs = 0L,
                    isDeleting = false
                )
            }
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

    fun flushAndSyncNow(syncAction: suspend () -> Unit) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            if (hasUnsavedChanges) {
                persistCurrentState()
            }
            syncAction()
            val refreshed = noteRepository.getNoteById(noteId)
            if (refreshed != null) {
                loadedNote = refreshed
                _uiState.update { it.copy(syncStatus = refreshed.syncStatus) }
            }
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
        val nextSyncStatus = if (isGuestMode) SyncStatus.LOCAL_ONLY else SyncStatus.PENDING_SYNC
        _uiState.update {
            it.copy(
                saveStatus = EditorSaveStatus.SAVED,
                syncStatus = nextSyncStatus
            )
        }
    }

    fun onSyncMissingNote(syncAction: suspend () -> Unit) {
        if (_uiState.value.isSyncingMissingNote) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingMissingNote = true) }
            syncAction()
            val note = noteRepository.getNoteById(noteId)
            if (note == null) {
                _uiState.update {
                    it.copy(
                        isSyncingMissingNote = false,
                        hasAttemptedCloudSync = true,
                        isMissingOnDevice = true
                    )
                }
            } else {
                loadedNote = note
                val normalizedBlocks = note.blocks
                    .ifEmpty { Note.defaultEmptyBlocks() }
                    .map { it.copy(spans = SpanStyleEditor.normalize(it.spans)) }
                val initialCursor = DocumentEditor.plainText(normalizedBlocks).length
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSyncingMissingNote = false,
                        hasAttemptedCloudSync = true,
                        isMissingOnDevice = false,
                        noteId = note.id,
                        title = note.title,
                        blocks = normalizedBlocks,
                        selectionStart = initialCursor,
                        selectionEnd = initialCursor,
                        selectionVersion = it.selectionVersion + 1,
                        activeTypingStyles = DocumentEditor.activeStylesAt(
                            normalizedBlocks,
                            initialCursor,
                            initialCursor
                        ),
                        saveStatus = EditorSaveStatus.SAVED,
                        syncStatus = note.syncStatus
                    )
                }
            }
        }
    }

    override fun onCleared() {
        autoSaveJob?.cancel()
        deleteCountdownJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val noteId: String,
        private val noteRepository: NoteRepository,
        private val isGuestMode: Boolean = true
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(NoteEditorViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return NoteEditorViewModel(
                noteId = noteId,
                noteRepository = noteRepository,
                isGuestMode = isGuestMode
            ) as T
        }
    }

    companion object {
        const val DEFAULT_AUTOSAVE_DEBOUNCE_MS = 600L
        const val DEFAULT_DELETE_COUNTDOWN_TICK_MS = 100L
    }
}
