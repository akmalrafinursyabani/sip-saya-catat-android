package id.arafindev.sipsayacatat.domain.model

/**
 * Pure-Kotlin authenticated user & JWT session snapshot (KMP-ready).
 */
data class AuthUser(val id: String, val email: String, val createdAt: String)

data class AuthSession(val token: String, val user: AuthUser, val lastSyncedAt: String? = null)
