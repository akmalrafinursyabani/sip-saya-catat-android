package id.arafindev.sipsayacatat.domain.repository

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.Note
import kotlinx.coroutines.flow.Flow

/**
 * Pure Kotlin (KMP-ready) repository contract for Local-First note operations.
 */
interface NoteRepository {
    fun observeActiveNotes(query: String = ""): Flow<List<Note>>
    suspend fun getNoteById(id: String): Note?
    suspend fun createLocalNote(
        title: String = "",
        blocks: List<Block> = Note.defaultEmptyBlocks()
    ): Note
    suspend fun saveNote(note: Note)
    suspend fun softDeleteNote(id: String)
}
