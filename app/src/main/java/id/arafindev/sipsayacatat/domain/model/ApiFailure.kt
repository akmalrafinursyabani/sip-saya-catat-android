package id.arafindev.sipsayacatat.domain.model

/**
 * Clickable recovery actions mirrored from docs/api-contract.yaml (`ErrorResponse.error.action.type`).
 */
enum class RecoveryActionType(val apiValue: String) {
    SIGN_IN("SIGN_IN"),
    SYNC_ACCOUNT("SYNC_ACCOUNT"),
    RETRY("RETRY"),
    GO_HOME("GO_HOME");

    companion object {
        fun fromApiValueOrNull(value: String?): RecoveryActionType? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}

/**
 * Semantic failure buckets that UI layers map to localized, jargon-free EN / Bahasa Indonesia copy.
 */
enum class ApiErrorKind {
    OFFLINE,
    TIMEOUT,
    INVALID_CREDENTIALS,
    SESSION_EXPIRED,
    EMAIL_ALREADY_EXISTS,
    CONFLICT,
    NOT_FOUND,
    VALIDATION,
    SYNC_VALIDATION,
    SERVER_ERROR,
    UNKNOWN
}

data class ApiFailure(
    val kind: ApiErrorKind,
    val action: RecoveryActionType? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val serverMessage: String? = null,
    val httpCode: Int? = null
)

sealed class AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>()
    data class Failure(val error: ApiFailure) : AppResult<Nothing>()
}
