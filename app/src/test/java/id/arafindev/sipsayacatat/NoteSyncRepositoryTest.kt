package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.local.AuthSessionStorage
import id.arafindev.sipsayacatat.data.local.BlockJson
import id.arafindev.sipsayacatat.data.local.NoteDao
import id.arafindev.sipsayacatat.data.local.NoteEntity
import id.arafindev.sipsayacatat.data.local.TextSpanJson
import id.arafindev.sipsayacatat.data.remote.ApiErrorMapper
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.data.remote.SipSayaCatatApi
import id.arafindev.sipsayacatat.data.remote.dto.AuthResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.HealthResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.LoginRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.MeResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.NoteDto
import id.arafindev.sipsayacatat.data.remote.dto.RegisterRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncResponseDto
import id.arafindev.sipsayacatat.data.repository.AuthRepositoryImpl
import id.arafindev.sipsayacatat.data.repository.NoteSyncRepositoryImpl
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.AuthUser
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import java.net.UnknownHostException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class NoteSyncRepositoryTest {

    @Test
    fun `first login auto-uploads guest notes, pulls cloud notes, and stores serverTime cursor`() = runTest {
        val dao = InMemoryNoteDao()
        val guestNote = sampleEntity(
            id = "guest-1",
            title = "Offline Guest Note",
            updatedAt = "2026-12-14T08:00:00.000Z",
            syncStatus = SyncStatus.LOCAL_ONLY
        )
        dao.upsertNote(guestNote)

        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "jwt-1",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = null
            )
        )

        var capturedRequest: SyncRequestDto? = null
        val api = FakeSyncApi { req ->
            capturedRequest = req
            SyncResponseDto(
                serverTime = "2026-12-14T09:00:00.000Z",
                appliedIds = listOf("guest-1"),
                skippedIds = emptyList(),
                notes = listOf(
                    sampleNoteDto("guest-1", "Offline Guest Note", "2026-12-14T08:00:00.000Z"),
                    sampleNoteDto("web-1", "Created on Web", "2026-12-14T08:30:00.000Z")
                )
            )
        }

        val repo = NoteSyncRepositoryImpl(
            noteDao = dao,
            api = api,
            sessionStorage = storage,
            errorMapper = ApiErrorMapper(logger = NoOpAppLogger),
            logger = NoOpAppLogger
        )

        val result = repo.syncNow()

        assertTrue(result is AppResult.Success)
        val summary = (result as AppResult.Success).data
        assertTrue(summary.wasInitialSync)
        assertEquals(1, summary.pushedCount)
        assertEquals(2, summary.pulledCount)
        assertNull(capturedRequest?.lastSyncedAt)
        assertEquals(listOf("guest-1"), capturedRequest?.changes?.map { it.id })
        assertEquals("2026-12-14T09:00:00.000Z", storage.getSession()?.lastSyncedAt)
        assertEquals(SyncStatus.SYNCED, dao.raw("guest-1")?.syncStatus)
        assertEquals("Created on Web", dao.raw("web-1")?.title)
        assertEquals(SyncStatus.SYNCED, dao.raw("web-1")?.syncStatus)
    }

    @Test
    fun `reconciles LWW conflict by applying winning server note and pulls soft-delete tombstone`() = runTest {
        val dao = InMemoryNoteDao()
        dao.upsertNote(
            sampleEntity(
                id = "note-conflict",
                title = "Stale Local Draft",
                updatedAt = "2026-12-14T08:00:00.000Z",
                syncStatus = SyncStatus.PENDING_SYNC
            )
        )
        dao.upsertNote(
            sampleEntity(
                id = "note-deleted-on-web",
                title = "Old Note",
                updatedAt = "2026-12-14T07:00:00.000Z",
                syncStatus = SyncStatus.SYNCED
            )
        )

        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "jwt-1",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = "2026-12-14T07:30:00.000Z"
            )
        )

        val api = FakeSyncApi {
            SyncResponseDto(
                serverTime = "2026-12-14T10:00:00.000Z",
                appliedIds = emptyList(),
                skippedIds = listOf("note-conflict"),
                notes = listOf(
                    sampleNoteDto("note-conflict", "Winning Server Version", "2026-12-14T09:00:00.000Z"),
                    sampleNoteDto(
                        id = "note-deleted-on-web",
                        title = "Old Note",
                        updatedAt = "2026-12-14T09:30:00.000Z",
                        deletedAt = "2026-12-14T09:30:00.000Z"
                    )
                )
            )
        }

        val repo = NoteSyncRepositoryImpl(dao, api, storage, ApiErrorMapper(logger = NoOpAppLogger), NoOpAppLogger)
        val result = repo.syncNow()

        assertTrue(result is AppResult.Success)
        assertEquals("Winning Server Version", dao.raw("note-conflict")?.title)
        assertEquals(SyncStatus.SYNCED, dao.raw("note-conflict")?.syncStatus)
        assertNotNull(dao.raw("note-deleted-on-web")?.deletedAt)
        assertNull(dao.getNoteById("note-deleted-on-web"))
    }

    @Test
    fun `offline error preserves pending local notes and keeps previous cursor intact`() = runTest {
        val dao = InMemoryNoteDao()
        dao.upsertNote(
            sampleEntity(
                id = "pending-1",
                title = "Draft Offline",
                updatedAt = "2026-12-14T08:00:00.000Z",
                syncStatus = SyncStatus.PENDING_SYNC
            )
        )
        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "jwt-1",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = "2026-12-14T07:00:00.000Z"
            )
        )
        val api = FakeSyncApi { throw UnknownHostException("offline") }

        val repo = NoteSyncRepositoryImpl(dao, api, storage, ApiErrorMapper(logger = NoOpAppLogger), NoOpAppLogger)
        val result = repo.syncNow()

        assertTrue(result is AppResult.Failure)
        assertEquals(ApiErrorKind.OFFLINE, (result as AppResult.Failure).error.kind)
        assertEquals(SyncStatus.PENDING_SYNC, dao.raw("pending-1")?.syncStatus)
        assertEquals("2026-12-14T07:00:00.000Z", storage.getSession()?.lastSyncedAt)
    }

    @Test
    fun `expired jwt 401 clears session while keeping local notes safe`() = runTest {
        val dao = InMemoryNoteDao()
        dao.upsertNote(sampleEntity("safe-note", "Keep Me Safe", "2026-12-14T08:00:00.000Z", SyncStatus.PENDING_SYNC))
        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "expired-jwt",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = null
            )
        )
        val api = FakeSyncApi {
            val body = """{"error":{"code":"UNAUTHORIZED","message":"Expired"}}"""
                .toResponseBody("application/json".toMediaType())
            throw HttpException(Response.error<Any>(401, body))
        }

        val repo = NoteSyncRepositoryImpl(dao, api, storage, ApiErrorMapper(logger = NoOpAppLogger), NoOpAppLogger)
        val result = repo.syncNow()

        assertTrue(result is AppResult.Failure)
        assertEquals(ApiErrorKind.SESSION_EXPIRED, (result as AppResult.Failure).error.kind)
        assertNull(storage.getSession())
        assertEquals("Keep Me Safe", dao.raw("safe-note")?.title)
    }

    @Test
    fun `signOut clears synced cloud notes to prevent cross-account leaks while keeping unsynced drafts`() = runTest {
        val dao = InMemoryNoteDao()
        dao.upsertNote(
            sampleEntity("email1-synced", "Email 1 Cloud Note", "2026-12-14T08:00:00.000Z", SyncStatus.SYNCED)
        )
        dao.upsertNote(
            sampleEntity("local-draft", "Unsynced Local Draft", "2026-12-14T08:05:00.000Z", SyncStatus.PENDING_SYNC)
        )
        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "jwt-email1",
                user = AuthUser("u1", "email1@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = "2026-12-14T08:00:00.000Z"
            )
        )
        val authRepo = AuthRepositoryImpl(
            api = FakeSyncApi { error("unused") },
            sessionStorage = storage,
            noteDao = dao,
            logger = NoOpAppLogger
        )

        assertEquals(1, authRepo.countUnsyncedNotes())
        authRepo.signOut()

        assertNull(storage.getSession())
        assertNull(dao.raw("email1-synced"))
        assertEquals("Unsynced Local Draft", dao.raw("local-draft")?.title)
    }

    @Test
    fun `reconciles microsecond local timestamp with millisecond server echo so sync and sign-out clears it`() =
        runTest {
            val dao = InMemoryNoteDao()
            dao.upsertNote(
                sampleEntity(
                    id = "yoru-note",
                    title = "for yoru",
                    updatedAt = "2026-12-14T10:43:06.972451Z",
                    syncStatus = SyncStatus.PENDING_SYNC
                )
            )
            val storage = InMemorySessionStorage(
                initialSession = AuthSession(
                    token = "jwt-yoru",
                    user = AuthUser("u-yoru", "yoru@yoru.com", "2026-12-14T00:00:00.000Z"),
                    lastSyncedAt = null
                )
            )
            // Node.js Date.toISOString() truncates microseconds (.972451Z -> .972Z)
            val api = FakeSyncApi {
                SyncResponseDto(
                    serverTime = "2026-12-14T10:43:07.000Z",
                    appliedIds = listOf("yoru-note"),
                    skippedIds = emptyList(),
                    notes = listOf(
                        sampleNoteDto(
                            id = "yoru-note",
                            title = "for yoru",
                            updatedAt = "2026-12-14T10:43:06.972Z"
                        )
                    )
                )
            }

            val syncRepo =
                NoteSyncRepositoryImpl(dao, api, storage, ApiErrorMapper(logger = NoOpAppLogger), NoOpAppLogger)
            val syncResult = syncRepo.syncNow()

            assertTrue(syncResult is AppResult.Success)
            assertEquals(SyncStatus.SYNCED, dao.raw("yoru-note")?.syncStatus)
            assertEquals(0, dao.countUnsyncedNotes())

            // Signing out after sync must completely remove yoru's note from the phone
            val authRepo =
                AuthRepositoryImpl(api = api, sessionStorage = storage, noteDao = dao, logger = NoOpAppLogger)
            authRepo.signOut()
            assertNull(dao.raw("yoru-note"))
        }

    @Test
    fun syncNow_whenDeltaPullsMixedNotes_returnsOnlyBrandNewActiveNoteIds() = runTest {
        // 1. ARRANGE — set up fake local DB, signed-in session, and fake server response
        val dao = InMemoryNoteDao()
        dao.upsertNote(
            sampleEntity(
                id = "existing-1",
                title = "Already on phone",
                updatedAt = "2026-12-14T08:00:00.000Z",
                syncStatus = SyncStatus.SYNCED
            )
        )
        val storage = InMemorySessionStorage(
            initialSession = AuthSession(
                token = "jwt-1",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = "2026-12-14T08:00:00.000Z" // non-null = delta sync!
            )
        )
        val api = FakeSyncApi {
            SyncResponseDto(
                serverTime = "2026-12-14T09:00:00.000Z",
                appliedIds = emptyList(),
                skippedIds = emptyList(),
                notes = listOf(
                    sampleNoteDto(
                        id = "mynote-1",
                        title = "Note 1",
                        updatedAt = "2026-12-13T08:00:00.000Z",
                        deletedAt = "2026-12-14T08:00:00.000Z"
                    ),
                    sampleNoteDto(
                        id = "existing-1",
                        title = "Note 1",
                        updatedAt = "2026-12-13T08:00:00.000Z",
                        deletedAt = null
                    ),
                    sampleNoteDto(
                        id = "web-new-1",
                        title = "Note 1",
                        updatedAt = "2026-12-13T08:00:00.000Z",
                        deletedAt = null
                    )
                )
            )
        }
        val repo = NoteSyncRepositoryImpl(
            dao,
            api,
            storage,
            ApiErrorMapper(logger = NoOpAppLogger),
            NoOpAppLogger
        )

        // 2. ACT — call the real method we are testing
        val result = repo.syncNow()

        // 3. ASSERT — unwrap Success and verify the exact result
        assertTrue(result is AppResult.Success)
        val summary = (result as AppResult.Success).data
        assertEquals(listOf("web-new-1"), summary.newlyPulledNoteIds)
    }

    private fun sampleEntity(id: String, title: String, updatedAt: String, syncStatus: SyncStatus) = NoteEntity(
        id = id,
        title = title,
        blocks = listOf(Block("blk_1", BlockType.BODY, listOf(TextSpan("Hello")))),
        createdAt = updatedAt,
        updatedAt = updatedAt,
        deletedAt = null,
        syncStatus = syncStatus
    )

    private fun sampleNoteDto(id: String, title: String, updatedAt: String, deletedAt: String? = null) = NoteDto(
        id = id,
        title = title,
        blocks = listOf(BlockJson("blk_1", "body", listOf(TextSpanJson("Hello", emptyList())))),
        createdAt = updatedAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )

    private class InMemoryNoteDao : NoteDao {
        private val store = MutableStateFlow<Map<String, NoteEntity>>(emptyMap())

        fun raw(id: String): NoteEntity? = store.value[id]

        override fun observeActiveNotes(): Flow<List<NoteEntity>> =
            store.map { it.values.filter { n -> n.deletedAt == null } }

        override fun searchActiveNotes(query: String): Flow<List<NoteEntity>> = observeActiveNotes()

        override suspend fun getNoteById(id: String): NoteEntity? = store.value[id]?.takeIf { it.deletedAt == null }

        override suspend fun upsertNote(note: NoteEntity) {
            store.value = store.value + (note.id to note)
        }

        override suspend fun upsertNotes(notes: List<NoteEntity>) {
            val next = store.value.toMutableMap()
            notes.forEach { next[it.id] = it }
            store.value = next
        }

        override suspend fun softDeleteNote(id: String, deletedAt: String, syncStatus: SyncStatus) {
            val existing = store.value[id] ?: return
            upsertNote(existing.copy(deletedAt = deletedAt, updatedAt = deletedAt, syncStatus = syncStatus))
        }

        override suspend fun getPendingSyncNotes(): List<NoteEntity> = store.value.values.filter {
            it.syncStatus == SyncStatus.LOCAL_ONLY || it.syncStatus == SyncStatus.PENDING_SYNC
        }

        override suspend fun getAllNotesIncludingDeleted(): List<NoteEntity> = store.value.values.toList()

        override suspend fun getNotesByIds(ids: List<String>): List<NoteEntity> = ids.mapNotNull { store.value[it] }

        override suspend fun countUnsyncedNotes(): Int = store.value.values.count {
            it.syncStatus == SyncStatus.LOCAL_ONLY || it.syncStatus == SyncStatus.PENDING_SYNC
        }

        override suspend fun deleteSyncedNotes() {
            store.value = store.value.filterValues { it.syncStatus != SyncStatus.SYNCED }
        }
    }

    private class InMemorySessionStorage(initialSession: AuthSession? = null) : AuthSessionStorage {
        private val state = MutableStateFlow(initialSession)
        override val session: Flow<AuthSession?> = state

        override fun currentTokenOrNull(): String? = state.value?.token
        override suspend fun getSession(): AuthSession? = state.value
        override suspend fun saveSession(session: AuthSession) {
            state.value = session
        }

        override suspend fun updateLastSyncedAt(serverTime: String) {
            state.value = state.value?.copy(lastSyncedAt = serverTime)
        }

        override suspend fun clearSession() {
            state.value = null
        }
    }

    private class FakeSyncApi(private val onSync: suspend (SyncRequestDto) -> SyncResponseDto) : SipSayaCatatApi {
        override suspend fun getHealth(): HealthResponseDto = error("unused")
        override suspend fun register(body: RegisterRequestDto): AuthResponseDto = error("unused")
        override suspend fun login(body: LoginRequestDto): AuthResponseDto = error("unused")
        override suspend fun getCurrentUser(): MeResponseDto = error("unused")
        override suspend fun syncNotes(body: SyncRequestDto): SyncResponseDto = onSync(body)
    }
}
