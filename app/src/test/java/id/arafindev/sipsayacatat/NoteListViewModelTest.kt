package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import id.arafindev.sipsayacatat.ui.notes.NoteListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteListViewModelTest {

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
    fun uiState_reactsToCreateSortBodySearchAndSoftDelete() = runTest(testDispatcher) {
        val fakeRepo = FakeNoteRepository()
        val viewModel = NoteListViewModel(noteRepository = fakeRepo)

        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, viewModel.uiState.value.notes.size)

        fakeRepo.createLocalNote(
            title = "Sprint 1 Kickoff",
            blocks = listOf(Block("b1", BlockType.BODY, listOf(TextSpan("Discuss API contract"))))
        )
        fakeRepo.createLocalNote(
            title = "Sunday Brunch",
            blocks = listOf(Block("b1", BlockType.BODY, listOf(TextSpan("Sides such as fried egg"))))
        )
        advanceUntilIdle()

        // Default LATEST puts newest note first ("Sunday Brunch" updated at 10:00:02Z)
        assertEquals(2, viewModel.uiState.value.notes.size)
        assertEquals("Sunday Brunch", viewModel.uiState.value.notes.first().title)

        // Switching to OLDEST reverses order reactively
        viewModel.onSortOrderChange(NoteSortOrder.OLDEST)
        advanceUntilIdle()
        assertEquals("Sprint 1 Kickoff", viewModel.uiState.value.notes.first().title)

        // Searching by a body-only keyword matches "Sunday Brunch"
        viewModel.onSearchQueryChange("fried")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.notes.size)
        assertEquals("Sunday Brunch", viewModel.uiState.value.notes.first().title)

        // Soft deleting removes it from active list
        val brunchId = viewModel.uiState.value.notes.first().id
        viewModel.onDeleteNote(brunchId)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.notes.size)

        viewModel.onSearchQueryChange("")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.notes.size)
        assertEquals("Sprint 1 Kickoff", viewModel.uiState.value.notes.first().title)

        collectorJob.cancel()
    }

    @Test
    fun requestDeleteFromNoteList_enforces2sCountdownAndSupportsCancelOrConfirm() = runTest(testDispatcher) {
        val fakeRepo = FakeNoteRepository()
        val viewModel = NoteListViewModel(noteRepository = fakeRepo)

        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        val created = fakeRepo.createLocalNote(
            title = "Home Delete Guard",
            blocks = listOf(Block("b1", BlockType.BODY, listOf(TextSpan("Safe text"))))
        )
        advanceUntilIdle()

        // Request delete -> opens confirmation locked for 2s without deleting immediately
        viewModel.onRequestDeleteNote(created.id)
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(created.id, viewModel.uiState.value.pendingDeleteNoteId)
        assertFalse(viewModel.uiState.value.isDeleteConfirmEnabled)

        // Premature confirm must be ignored
        viewModel.onConfirmDeleteNote()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.notes.size)

        // Dismiss via Back/Cancel preserves the note
        viewModel.onDismissDeleteConfirmation()
        runCurrent()
        assertNull(viewModel.uiState.value.pendingDeleteNoteId)
        assertEquals(1, viewModel.uiState.value.notes.size)

        // Reopen and wait full 2s -> confirm soft-deletes the note
        viewModel.onRequestDeleteNote(created.id)
        advanceTimeBy(2_000L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isDeleteConfirmEnabled)

        viewModel.onConfirmDeleteNote()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingDeleteNoteId)
        assertEquals(0, viewModel.uiState.value.notes.size)

        collectorJob.cancel()
    }

    private class FakeNoteRepository : NoteRepository {
        private val store = MutableStateFlow<List<Note>>(emptyList())
        private var counter = 0

        override fun observeActiveNotes(query: String): Flow<List<Note>> =
            store.map { list -> list.filter { it.deletedAt == null } }

        override suspend fun getNoteById(id: String): Note? =
            store.value.firstOrNull { it.id == id && it.deletedAt == null }

        override suspend fun createLocalNote(title: String, blocks: List<Block>): Note {
            counter++
            val note = Note(
                id = "note-$counter",
                title = title,
                blocks = blocks,
                createdAt = "2026-12-09T10:00:0${counter}Z",
                updatedAt = "2026-12-09T10:00:0${counter}Z",
                syncStatus = SyncStatus.LOCAL_ONLY
            )
            store.value = listOf(note) + store.value
            return note
        }

        override suspend fun saveNote(note: Note) {
            store.value = store.value.map { if (it.id == note.id) note else it }
        }

        override suspend fun softDeleteNote(id: String) {
            store.value = store.value.map {
                if (it.id == id) it.copy(deletedAt = "2026-12-09T11:00:00Z") else it
            }
        }
    }
}
