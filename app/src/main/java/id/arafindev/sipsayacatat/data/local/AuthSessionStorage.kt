package id.arafindev.sipsayacatat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.arafindev.sipsayacatat.data.remote.AppLogger
import id.arafindev.sipsayacatat.data.remote.LogTags
import id.arafindev.sipsayacatat.data.remote.LogcatAppLogger
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.AuthUser
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sip_saya_catat_auth_session"
)

/**
 * Abstraction over persisted JWT auth sessions for easy unit testing and future KMP support.
 */
interface AuthSessionStorage {
    val session: Flow<AuthSession?>
    fun currentTokenOrNull(): String?
    suspend fun getSession(): AuthSession?
    suspend fun saveSession(session: AuthSession)
    suspend fun updateLastSyncedAt(serverTime: String)
    suspend fun clearSession()
}

class DataStoreAuthSessionStorage(private val context: Context, private val logger: AppLogger = LogcatAppLogger) :
    AuthSessionStorage {

    private val cachedToken = AtomicReference<String?>(null)

    override val session: Flow<AuthSession?> = context.authSessionDataStore.data
        .map { prefs -> prefs.toAuthSession() }
        .onEach { loaded -> cachedToken.set(loaded?.token) }

    override fun currentTokenOrNull(): String? = cachedToken.get()

    override suspend fun getSession(): AuthSession? {
        val loaded = context.authSessionDataStore.data.first().toAuthSession()
        cachedToken.set(loaded?.token)
        return loaded
    }

    override suspend fun saveSession(session: AuthSession) {
        cachedToken.set(session.token)
        context.authSessionDataStore.edit { prefs ->
            prefs[KEY_TOKEN] = session.token
            prefs[KEY_USER_ID] = session.user.id
            prefs[KEY_USER_EMAIL] = session.user.email
            prefs[KEY_USER_CREATED_AT] = session.user.createdAt
            if (session.lastSyncedAt != null) {
                prefs[KEY_LAST_SYNCED_AT] = session.lastSyncedAt
            } else {
                prefs.remove(KEY_LAST_SYNCED_AT)
            }
        }
        logger.d(LogTags.AUTH, "Saved auth session for userId=${session.user.id}")
    }

    override suspend fun updateLastSyncedAt(serverTime: String) {
        context.authSessionDataStore.edit { prefs ->
            prefs[KEY_LAST_SYNCED_AT] = serverTime
        }
        logger.d(LogTags.SYNC, "Updated lastSyncedAt=$serverTime")
    }

    override suspend fun clearSession() {
        cachedToken.set(null)
        context.authSessionDataStore.edit { prefs ->
            prefs.remove(KEY_TOKEN)
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_EMAIL)
            prefs.remove(KEY_USER_CREATED_AT)
            prefs.remove(KEY_LAST_SYNCED_AT)
        }
        logger.d(LogTags.AUTH, "Cleared auth session; returned to local-first guest mode")
    }

    private fun Preferences.toAuthSession(): AuthSession? {
        val token = this[KEY_TOKEN]?.takeIf { it.isNotBlank() } ?: return null
        val userId = this[KEY_USER_ID]?.takeIf { it.isNotBlank() } ?: return null
        val email = this[KEY_USER_EMAIL]?.takeIf { it.isNotBlank() } ?: return null
        val createdAt = this[KEY_USER_CREATED_AT].orEmpty()
        return AuthSession(
            token = token,
            user = AuthUser(id = userId, email = email, createdAt = createdAt),
            lastSyncedAt = this[KEY_LAST_SYNCED_AT]
        )
    }

    companion object {
        private val KEY_TOKEN = stringPreferencesKey("auth_token")
        private val KEY_USER_ID = stringPreferencesKey("auth_user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("auth_user_email")
        private val KEY_USER_CREATED_AT = stringPreferencesKey("auth_user_created_at")
        private val KEY_LAST_SYNCED_AT = stringPreferencesKey("auth_last_synced_at")
    }
}
