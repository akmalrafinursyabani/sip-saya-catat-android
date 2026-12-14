package id.arafindev.sipsayacatat.data.repository

import id.arafindev.sipsayacatat.data.local.AuthSessionStorage
import id.arafindev.sipsayacatat.data.local.NoteDao
import id.arafindev.sipsayacatat.data.remote.ApiErrorMapper
import id.arafindev.sipsayacatat.data.remote.ApiRequestContext
import id.arafindev.sipsayacatat.data.remote.AppLogger
import id.arafindev.sipsayacatat.data.remote.LogTags
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.data.remote.SipSayaCatatApi
import id.arafindev.sipsayacatat.data.remote.dto.LoginRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.RegisterRequestDto
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class AuthRepositoryImpl(
    private val api: SipSayaCatatApi,
    private val sessionStorage: AuthSessionStorage,
    private val noteDao: NoteDao? = null,
    private val errorMapper: ApiErrorMapper = ApiErrorMapper(),
    private val logger: AppLogger = NoOpAppLogger
) : AuthRepository {

    override val session: Flow<AuthSession?> = sessionStorage.session

    override suspend fun register(email: String, password: String): AppResult<AuthSession> {
        val normalizedEmail = email.trim().lowercase()
        logger.d(
            LogTags.AUTH,
            "Attempting registration for emailDomain=${normalizedEmail.substringAfter('@', "unknown")}"
        )
        return try {
            val response = api.register(RegisterRequestDto(email = normalizedEmail, password = password))
            val newSession = AuthSession(
                token = response.token,
                user = response.user.toDomain(),
                lastSyncedAt = null
            )
            sessionStorage.saveSession(newSession)
            logger.d(LogTags.AUTH, "Registration succeeded for userId=${newSession.user.id}")
            AppResult.Success(newSession)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Failure(errorMapper.map(t, ApiRequestContext.REGISTER))
        }
    }

    override suspend fun login(email: String, password: String): AppResult<AuthSession> {
        val normalizedEmail = email.trim().lowercase()
        logger.d(LogTags.AUTH, "Attempting sign-in for emailDomain=${normalizedEmail.substringAfter('@', "unknown")}")
        return try {
            val response = api.login(LoginRequestDto(email = normalizedEmail, password = password))
            val existing = sessionStorage.getSession()
            val preservedCursor = if (existing?.user?.id == response.user.id) existing.lastSyncedAt else null
            val newSession = AuthSession(
                token = response.token,
                user = response.user.toDomain(),
                lastSyncedAt = preservedCursor
            )
            sessionStorage.saveSession(newSession)
            logger.d(LogTags.AUTH, "Sign-in succeeded for userId=${newSession.user.id}")
            AppResult.Success(newSession)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Failure(errorMapper.map(t, ApiRequestContext.LOGIN))
        }
    }

    override suspend fun refreshCurrentUser(): AppResult<AuthSession> {
        val current = sessionStorage.getSession()
        if (current == null) {
            logger.d(LogTags.AUTH, "Session refresh skipped: no stored session")
            return AppResult.Failure(
                ApiFailure(kind = ApiErrorKind.SESSION_EXPIRED, action = RecoveryActionType.SIGN_IN)
            )
        }
        logger.d(LogTags.AUTH, "Verifying stored session via /auth/me for userId=${current.user.id}")
        return try {
            val response = api.getCurrentUser()
            val refreshed = current.copy(user = response.user.toDomain())
            sessionStorage.saveSession(refreshed)
            logger.d(LogTags.AUTH, "Session verified cleanly for userId=${refreshed.user.id}")
            AppResult.Success(refreshed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val mapped = errorMapper.map(t, ApiRequestContext.SESSION_CHECK)
            if (mapped.kind == ApiErrorKind.SESSION_EXPIRED) {
                logger.w(LogTags.AUTH, "Stored session expired (HTTP 401); clearing token while keeping local notes")
                sessionStorage.clearSession()
            }
            AppResult.Failure(mapped)
        }
    }

    override suspend fun countUnsyncedNotes(): Int = noteDao?.countUnsyncedNotes() ?: 0

    override suspend fun signOut() {
        logger.d(LogTags.AUTH, "User signing out: clearing synced cloud cache from Room and JWT session")
        noteDao?.deleteSyncedNotes()
        sessionStorage.clearSession()
    }
}
