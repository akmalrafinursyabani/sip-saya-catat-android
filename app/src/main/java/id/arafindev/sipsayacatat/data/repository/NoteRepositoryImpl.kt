package id.arafindev.sipsayacatat.data.repository

import id.arafindev.sipsayacatat.data.local.NoteDao
import id.arafindev.sipsayacatat.data.local.toDomain
import id.arafindev.sipsayacatat.data.local.toEntity
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.repository.NoteRepository
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NoteRepositoryImpl(
    private val noteDao: NoteDao,
    private val isSignedIn: () -> Boolean = { false },
    private val onLocalChange: () -> Unit = {},
    private val nowProvider: () -> String = { Instant.now().truncatedTo(ChronoUnit.MILLIS).toString() },
    private val idProvider: () -> String = { UUID.randomUUID().toString() }
) : NoteRepository {

    override fun observeActiveNotes(query: String): Flow<List<Note>> {
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) {
            noteDao.observeActiveNotes()
        } else {
            noteDao.searchActiveNotes(trimmed)
        }
        return source.map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun getNoteById(id: String): Note? = noteDao.getNoteById(id)?.toDomain()

    override suspend fun createLocalNote(title: String, blocks: List<Block>): Note {
        val now = nowProvider()
        val note = Note(
            id = idProvider(),
            title = title.take(MAX_TITLE_LENGTH),
            blocks = blocks.ifEmpty { Note.defaultEmptyBlocks() },
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            syncStatus = nextDirtySyncStatus()
        )
        noteDao.upsertNote(note.toEntity())
        onLocalChange()
        return note
    }

    override suspend fun saveNote(note: Note) {
        val updated = note.copy(
            title = note.title.take(MAX_TITLE_LENGTH),
            updatedAt = nowProvider(),
            syncStatus = nextDirtySyncStatus()
        )
        noteDao.upsertNote(updated.toEntity())
        onLocalChange()
    }

    override suspend fun softDeleteNote(id: String) {
        noteDao.softDeleteNote(
            id = id,
            deletedAt = nowProvider(),
            syncStatus = nextDirtySyncStatus()
        )
        onLocalChange()
    }

    private fun nextDirtySyncStatus(): SyncStatus = if (isSignedIn()) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
