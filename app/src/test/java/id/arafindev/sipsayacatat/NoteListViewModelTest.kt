package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun uiState_reactsToCreateSearchAndSoftDelete() = runTest(testDispatcher) {
        val fakeRepo = FakeNoteRepository()
        val viewModel = NoteListViewModel(noteRepository = fakeRepo)

        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, viewModel.uiState.value.notes.size)

        viewModel.onCreateNote(defaultTitle = "Sprint 1 Kickoff")
        viewModel.onCreateNote(defaultTitle = "Groceries")
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.notes.size)

        viewModel.onSearchQueryChange("Sprint")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.notes.size)
        assertEquals("Sprint 1 Kickoff", viewModel.uiState.value.notes.first().title)

        val sprintId = viewModel.uiState.value.notes.first().id
        viewModel.onDeleteNote(sprintId)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.notes.size)

        viewModel.onSearchQueryChange("")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.notes.size)
        assertEquals("Groceries", viewModel.uiState.value.notes.first().title)

        collectorJob.cancel()
    }

    private class FakeNoteRepository : NoteRepository {
        private val store = MutableStateFlow<List<Note>>(emptyList())
        private var counter = 0

        override fun observeActiveNotes(query: String): Flow<List<Note>> =
            store.map { list ->
                val active = list.filter { it.deletedAt == null }
                val trimmed = query.trim()
                if (trimmed.isEmpty()) {
                    active
                } else {
                    active.filter { it.title.contains(trimmed, ignoreCase = true) }
                }
            }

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
