package id.arafindev.sipsayacatat.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes " +
            "WHERE deletedAt IS NULL AND title LIKE '%' || :query || '%' " +
            "ORDER BY updatedAt DESC"
    )
    fun searchActiveNotes(query: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Upsert
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query(
        "UPDATE notes " +
            "SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncStatus = :syncStatus " +
            "WHERE id = :id"
    )
    suspend fun softDeleteNote(id: String, deletedAt: String, syncStatus: SyncStatus)

    @Query("SELECT * FROM notes WHERE syncStatus IN ('LOCAL_ONLY', 'PENDING_SYNC')")
    suspend fun getPendingSyncNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesIncludingDeleted(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id IN (:ids)")
    suspend fun getNotesByIds(ids: List<String>): List<NoteEntity>

    @Query("SELECT COUNT(*) FROM notes WHERE syncStatus IN ('LOCAL_ONLY', 'PENDING_SYNC')")
    suspend fun countUnsyncedNotes(): Int

    @Query("DELETE FROM notes WHERE syncStatus = 'SYNCED'")
    suspend fun deleteSyncedNotes()
}
