package id.arafindev.sipsayacatat.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    @ColumnInfo(name = "blocksJson")
    val blocks: List<Block>,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    blocks = blocks,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = syncStatus
)

fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    blocks = blocks,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = syncStatus
)
