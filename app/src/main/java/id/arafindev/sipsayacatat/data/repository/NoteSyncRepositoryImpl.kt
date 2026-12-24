package id.arafindev.sipsayacatat.data.repository

import id.arafindev.sipsayacatat.data.local.AuthSessionStorage
import id.arafindev.sipsayacatat.data.local.NoteDao
import id.arafindev.sipsayacatat.data.local.NoteEntity
import id.arafindev.sipsayacatat.data.local.toDomain
import id.arafindev.sipsayacatat.data.local.toJsonModel
import id.arafindev.sipsayacatat.data.remote.ApiErrorMapper
import id.arafindev.sipsayacatat.data.remote.ApiRequestContext
import id.arafindev.sipsayacatat.data.remote.AppLogger
import id.arafindev.sipsayacatat.data.remote.LogTags
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.data.remote.SipSayaCatatApi
import id.arafindev.sipsayacatat.data.remote.dto.NoteDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncNoteItemDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncRequestDto
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.SyncSummary
import id.arafindev.sipsayacatat.domain.repository.NoteSyncRepository
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NoteSyncRepositoryImpl(
    private val noteDao: NoteDao,
    private val api: SipSayaCatatApi,
    private val sessionStorage: AuthSessionStorage,
    private val errorMapper: ApiErrorMapper = ApiErrorMapper(),
    private val logger: AppLogger = NoOpAppLogger
) : NoteSyncRepository {

    private val syncMutex = Mutex()

    override suspend fun syncNow(): AppResult<SyncSummary> = syncMutex.withLock {
        val session = sessionStorage.getSession()
        if (session == null) {
            logger.d(LogTags.SYNC, "Sync skipped: user is in local-first guest mode")
            return@withLock AppResult.Failure(
                ApiFailure(kind = ApiErrorKind.SESSION_EXPIRED, action = RecoveryActionType.SIGN_IN)
            )
        }

        val isInitialSync = session.lastSyncedAt == null
        val localChanges = if (isInitialSync) {
            noteDao.getAllNotesIncludingDeleted()
        } else {
            noteDao.getPendingSyncNotes()
        }

        val pushedChanges = localChanges.take(MAX_BATCH_SIZE)
        val pushedUpdatedAtById = pushedChanges.associate { it.id to it.updatedAt }
        val requestDto = SyncRequestDto(
            lastSyncedAt = session.lastSyncedAt,
            changes = pushedChanges.map { it.toSyncItemDto() }
        )

        logger.d(
            LogTags.SYNC,
            "Starting sync (initial=$isInitialSync, lastSyncedAt=${session.lastSyncedAt}, pushing=${pushedChanges.size})"
        )

        return@withLock try {
            val response = api.syncNotes(requestDto)

            val newlyPulledNoteIds = reconcileRoomWithResponse(
                pushedUpdatedAtById = pushedUpdatedAtById,
                appliedIds = response.appliedIds,
                serverNotes = response.notes
            )
            sessionStorage.updateLastSyncedAt(response.serverTime)

            val summary = SyncSummary(
                pushedCount = pushedChanges.size,
                appliedCount = response.appliedIds.size,
                skippedCount = response.skippedIds.size,
                pulledCount = response.notes.size,
                serverTime = response.serverTime,
                wasInitialSync = isInitialSync,
                newlyPulledNoteIds = newlyPulledNoteIds
            )
            logger.d(
                LogTags.SYNC,
                "Sync completed: pushed=${summary.pushedCount}, applied=${summary.appliedCount}, " +
                    "skipped=${summary.skippedCount}, pulled=${summary.pulledCount}, serverTime=${summary.serverTime}"
            )
            AppResult.Success(summary)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val mapped = errorMapper.map(t, ApiRequestContext.SYNC)
            if (mapped.kind == ApiErrorKind.SESSION_EXPIRED) {
                logger.w(LogTags.SYNC, "Sync received 401; clearing expired token while keeping local notes safe")
                sessionStorage.clearSession()
            } else {
                logger.w(LogTags.SYNC, "Sync failed with kind=${mapped.kind} (local notes remain untouched)")
            }
            AppResult.Failure(mapped)
        }
    }

    private suspend fun reconcileRoomWithResponse(
        pushedUpdatedAtById: Map<String, String>,
        appliedIds: List<String>,
        serverNotes: List<NoteDto>
    ): List<String> {
        val candidateIds = (serverNotes.map { it.id } + appliedIds).distinct()
        if (candidateIds.isEmpty()) return emptyList()

        val currentLocalById = noteDao.getNotesByIds(candidateIds).associateBy { it.id }
        val entitiesToUpsert = mutableListOf<NoteEntity>()
        val serverNoteIds = HashSet<String>(serverNotes.size)
        val newlyPulledNoteIds = mutableListOf<String>()

        for (serverNote in serverNotes) {
            serverNoteIds.add(serverNote.id)
            val local = currentLocalById[serverNote.id]
            val pushedTimestamp = pushedUpdatedAtById[serverNote.id]
            val editedDuringInFlightSync = local != null &&
                local.syncStatus != SyncStatus.SYNCED &&
                local.updatedAt != pushedTimestamp &&
                isStrictlyNewer(local.updatedAt, serverNote.updatedAt)

            if (local == null && serverNote.deletedAt == null) {
                newlyPulledNoteIds.add(serverNote.id)
            }

            if (editedDuringInFlightSync) {
                logger.d(
                    LogTags.SYNC,
                    "Preserving newer in-flight local edit for noteId=${serverNote.id}"
                )
            } else {
                entitiesToUpsert.add(serverNote.toSyncedEntity())
            }
        }

        // Mark any applied notes that were not echoed in `notes` as SYNCED, unless edited again mid-flight
        for (appliedId in appliedIds) {
            if (appliedId in serverNoteIds) continue
            val local = currentLocalById[appliedId] ?: continue
            val pushedTimestamp = pushedUpdatedAtById[appliedId]
            if (local.updatedAt == pushedTimestamp && local.syncStatus != SyncStatus.SYNCED) {
                entitiesToUpsert.add(local.copy(syncStatus = SyncStatus.SYNCED))
            }
        }

        if (entitiesToUpsert.isNotEmpty()) {
            noteDao.upsertNotes(entitiesToUpsert)
        }

        return newlyPulledNoteIds
    }

    private fun NoteEntity.toSyncItemDto(): SyncNoteItemDto = SyncNoteItemDto(
        id = id,
        title = title,
        blocks = blocks.ifEmpty { Note.defaultEmptyBlocks() }.map { it.toJsonModel() },
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )

    private fun NoteDto.toSyncedEntity(): NoteEntity = NoteEntity(
        id = id,
        title = title,
        blocks = blocks.map { it.toDomain() }.ifEmpty { Note.defaultEmptyBlocks() },
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        syncStatus = SyncStatus.SYNCED
    )

    private fun isStrictlyNewer(firstIso: String, secondIso: String): Boolean {
        val first = runCatching { Instant.parse(firstIso) }.getOrNull()
        val second = runCatching { Instant.parse(secondIso) }.getOrNull()
        return if (first != null && second != null) {
            first.isAfter(second)
        } else {
            firstIso > secondIso
        }
    }

    companion object {
        private const val MAX_BATCH_SIZE = 200
    }
}
