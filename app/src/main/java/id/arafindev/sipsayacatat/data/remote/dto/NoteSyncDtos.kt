package id.arafindev.sipsayacatat.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import id.arafindev.sipsayacatat.data.local.BlockJson

@JsonClass(generateAdapter = true)
data class NoteDto(
    @param:Json(name = "id")
    val id: String,
    @param:Json(name = "title")
    val title: String,
    @param:Json(name = "blocks")
    val blocks: List<BlockJson>,
    @param:Json(name = "createdAt")
    val createdAt: String,
    @param:Json(name = "updatedAt")
    val updatedAt: String,
    @param:Json(name = "deletedAt")
    val deletedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class SyncNoteItemDto(
    @param:Json(name = "id")
    val id: String,
    @param:Json(name = "title")
    val title: String,
    @param:Json(name = "blocks")
    val blocks: List<BlockJson>,
    @param:Json(name = "createdAt")
    val createdAt: String,
    @param:Json(name = "updatedAt")
    val updatedAt: String,
    @param:Json(name = "deletedAt")
    val deletedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class SyncRequestDto(
    @param:Json(name = "lastSyncedAt")
    val lastSyncedAt: String?,
    @param:Json(name = "changes")
    val changes: List<SyncNoteItemDto>
)

@JsonClass(generateAdapter = true)
data class SyncResponseDto(
    @param:Json(name = "serverTime")
    val serverTime: String,
    @param:Json(name = "appliedIds")
    val appliedIds: List<String>,
    @param:Json(name = "skippedIds")
    val skippedIds: List<String>,
    @param:Json(name = "notes")
    val notes: List<NoteDto>
)
