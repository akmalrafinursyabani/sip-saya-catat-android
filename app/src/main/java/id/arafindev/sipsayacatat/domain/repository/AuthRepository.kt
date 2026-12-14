package id.arafindev.sipsayacatat.domain.repository

import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

/**
 * Pure-Kotlin authentication repository contract (KMP-ready).
 */
interface AuthRepository {
    val session: Flow<AuthSession?>

    suspend fun register(email: String, password: String): AppResult<AuthSession>

    suspend fun login(email: String, password: String): AppResult<AuthSession>

    suspend fun refreshCurrentUser(): AppResult<AuthSession>

    suspend fun countUnsyncedNotes(): Int

    suspend fun signOut()
}
