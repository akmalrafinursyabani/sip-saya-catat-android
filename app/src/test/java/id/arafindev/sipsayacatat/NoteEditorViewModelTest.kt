package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.ui.editor.EditorSaveStatus
import id.arafindev.sipsayacatat.ui.editor.NoteEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun missingNote_setsIsMissingOnDeviceTrue() = runTest(testDispatcher) {
        val repo = InMemoryNoteRepository()
        val viewModel = NoteEditorViewModel(noteId = "missing-id", noteRepository = repo)

        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isMissingOnDevice)
    }

    @Test
    fun editTitleBlockTypeAndInlineStyles_debouncesAndPersistsToRepository() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-1",
            title = "Draft",
            blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Hello world")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z",
            syncStatus = SyncStatus.LOCAL_ONLY
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(
            noteId = "note-1",
            noteRepository = repo,
            autoSaveDebounceMs = 600L
        )

        advanceUntilIdle()
        assertEquals("Draft", viewModel.uiState.value.title)

        // Update title & switch active block to H1
        viewModel.onTitleChange("Sprint 1 Review")
        viewModel.onChangeBlockType(BlockType.H1)
        assertEquals(EditorSaveStatus.SAVING, viewModel.uiState.value.saveStatus)
        assertEquals(0, repo.saveCount)

        // Select "world" (6..11) and toggle BOLD + UNDERLINE
        viewModel.onDocumentSelectionChange(6, 11)
        viewModel.onToggleInlineStyle(InlineStyle.BOLD)
        viewModel.onToggleInlineStyle(InlineStyle.UNDERLINE)

        // Advance past debounce -> persists once cleanly
        advanceTimeBy(650L)
        advanceUntilIdle()

        assertEquals(1, repo.saveCount)
        assertEquals(EditorSaveStatus.SAVED, viewModel.uiState.value.saveStatus)

        val saved = repo.getNoteById("note-1")!!
        assertEquals("Sprint 1 Review", saved.title)
        assertEquals(BlockType.H1, saved.blocks.first().type)
        assertEquals(
            listOf(
                TextSpan("Hello "),
                TextSpan("world", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE))
            ),
            saved.blocks.first().spans
        )
    }

    @Test
    fun typingWithCursorActiveStyleAndPressingEnter_createsNewBodyBlockInUnifiedField() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-2",
            title = "",
            blocks = listOf(Block(id = "blk_1", type = BlockType.H2, spans = listOf(TextSpan("Title")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z"
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(
            noteId = "note-2",
            noteRepository = repo,
            blockIdGenerator = { "blk_2" }
        )

        advanceUntilIdle()

        // Toggle italic at cursor and type "!"
        viewModel.onDocumentSelectionChange(5, 5)
        viewModel.onToggleInlineStyle(InlineStyle.ITALIC)
        viewModel.onDocumentTextChange("Title!", 6, 6)

        assertEquals(
            listOf(TextSpan("Title"), TextSpan("!", listOf(InlineStyle.ITALIC))),
            viewModel.uiState.value.blocks.first().spans
        )

        // Press Enter at end -> creates new BODY block blk_2 seamlessly inside single field
        viewModel.onDocumentTextChange("Title!\n", 7, 7)
        assertEquals(2, viewModel.uiState.value.blocks.size)
        assertEquals("blk_2", viewModel.uiState.value.blocks[1].id)
        assertEquals(BlockType.BODY, viewModel.uiState.value.blocks[1].type)
        assertEquals(BlockType.BODY, viewModel.uiState.value.activeBlockType)

        // Flush save immediately on Back navigation
        viewModel.flushSaveNow()
        advanceUntilIdle()
        assertEquals(1, repo.saveCount)
    }

    @Test
    fun requestDeleteNote_opensConfirmationWith2sCountdownWithoutDeletingImmediately() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-delete-1",
            title = "Important Meeting",
            blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Keep me safe")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z"
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(noteId = "note-delete-1", noteRepository = repo)
        advanceUntilIdle()

        viewModel.onRequestDeleteNote()

        val state = viewModel.uiState.value
        assertTrue(state.showDeleteConfirmation)
        assertEquals(2_000L, state.deleteCountdownRemainingMs)
        assertEquals(2, state.deleteCountdownSeconds)
        assertFalse(state.isDeleteConfirmEnabled)
        assertEquals(0, repo.deleteCount)
        assertTrue(repo.getNoteById("note-delete-1") != null)
    }

    @Test
    fun confirmDeleteBeforeCountdownCompletes_isIgnoredAndNoteRemainsSafe() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-delete-2",
            title = "Guard Against Accidental Tap",
            blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Body")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z"
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(noteId = "note-delete-2", noteRepository = repo)
        advanceUntilIdle()

        var deletedCallbackInvoked = false
        viewModel.onRequestDeleteNote()

        // Halfway through countdown (1.0s): confirm must still be locked
        advanceTimeBy(1_000L)
        runCurrent()
        assertFalse(viewModel.uiState.value.isDeleteConfirmEnabled)
        assertEquals(1, viewModel.uiState.value.deleteCountdownSeconds)

        viewModel.onConfirmDeleteNote { deletedCallbackInvoked = true }
        assertFalse(deletedCallbackInvoked)
        assertEquals(0, repo.deleteCount)
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        assertTrue(repo.getNoteById("note-delete-2") != null)

        // Clean up active countdown coroutine before test ends
        viewModel.onDismissDeleteConfirmation()
    }

    @Test
    fun dismissDeleteConfirmation_cancelsCountdownPreservesNoteAndRestartsOnReopen() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-delete-3",
            title = "Cancelled Delete",
            blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Still here")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z"
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(noteId = "note-delete-3", noteRepository = repo)
        advanceUntilIdle()

        viewModel.onRequestDeleteNote()
        advanceTimeBy(1_000L)
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)

        // Cancel or Back dismisses safely without deleting
        viewModel.onDismissDeleteConfirmation()
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertFalse(viewModel.uiState.value.isDeleteConfirmEnabled)
        assertEquals(0, repo.deleteCount)
        assertTrue(repo.getNoteById("note-delete-3") != null)

        // Reopening must restart the full 2-second countdown
        viewModel.onRequestDeleteNote()
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(2_000L, viewModel.uiState.value.deleteCountdownRemainingMs)
        assertFalse(viewModel.uiState.value.isDeleteConfirmEnabled)

        viewModel.onDismissDeleteConfirmation()
    }

    @Test
    fun confirmDeleteAfter2sCountdownCompletes_softDeletesNoteAndNavigatesBack() = runTest(testDispatcher) {
        val initial = Note(
            id = "note-delete-4",
            title = "Ready To Delete",
            blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Goodbye")))),
            createdAt = "2026-12-09T10:00:00Z",
            updatedAt = "2026-12-09T10:00:00Z"
        )
        val repo = InMemoryNoteRepository(initial)
        val viewModel = NoteEditorViewModel(noteId = "note-delete-4", noteRepository = repo)
        advanceUntilIdle()

        var deletedCallbackInvoked = false
        viewModel.onRequestDeleteNote()

        // Advance full 2 seconds -> button unlocks
        advanceTimeBy(2_000L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isDeleteConfirmEnabled)
        assertEquals(0L, viewModel.uiState.value.deleteCountdownRemainingMs)

        viewModel.onConfirmDeleteNote { deletedCallbackInvoked = true }
        advanceUntilIdle()

        assertTrue(deletedCallbackInvoked)
        assertEquals(1, repo.deleteCount)
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(null, repo.getNoteById("note-delete-4"))
    }

    private class InMemoryNoteRepository(vararg seed: Note) : NoteRepository {
        private val store = MutableStateFlow(seed.toList())
        var saveCount: Int = 0
            private set
        var deleteCount: Int = 0
            private set

        override fun observeActiveNotes(query: String): Flow<List<Note>> = store

        override suspend fun getNoteById(id: String): Note? =
            store.value.firstOrNull { it.id == id && it.deletedAt == null }

        override suspend fun createLocalNote(title: String, blocks: List<Block>): Note {
            val note = Note("created", title, blocks, "2026-12-09T10:00:00Z", "2026-12-09T10:00:00Z")
            store.value = store.value + note
            return note
        }

        override suspend fun saveNote(note: Note) {
            saveCount++
            store.value = store.value.map { if (it.id == note.id) note else it }
        }

        override suspend fun softDeleteNote(id: String) {
            deleteCount++
            store.value = store.value.map {
                if (it.id == id) it.copy(deletedAt = "2026-12-09T12:00:00Z") else it
            }
        }
    }
}
