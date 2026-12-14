package id.arafindev.sipsayacatat.ui.components

import androidx.annotation.StringRes
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType

data class LocalizedApiErrorCopy(
    @param:StringRes val titleRes: Int?,
    @param:StringRes val bodyRes: Int,
    @param:StringRes val actionLabelRes: Int? = null
)

/**
 * Maps every [ApiFailure] into warm, jargon-free EN / Bahasa Indonesia copy
 * explaining both what happened and what the user should do next.
 */
fun ApiFailure.toLocalizedCopy(): LocalizedApiErrorCopy {
    val (titleRes, bodyRes) = when (kind) {
        ApiErrorKind.OFFLINE -> R.string.api_error_offline_title to R.string.api_error_offline_body
        ApiErrorKind.TIMEOUT -> R.string.api_error_timeout_title to R.string.api_error_timeout_body
        ApiErrorKind.INVALID_CREDENTIALS -> null to R.string.api_error_invalid_credentials_body
        ApiErrorKind.EMAIL_ALREADY_EXISTS ->
            R.string.api_error_email_exists_title to R.string.api_error_email_exists_body
        ApiErrorKind.CONFLICT -> R.string.api_error_conflict_title to R.string.api_error_conflict_body
        ApiErrorKind.NOT_FOUND -> R.string.api_error_not_found_title to R.string.api_error_not_found_body
        ApiErrorKind.SESSION_EXPIRED ->
            R.string.api_error_session_expired_title to R.string.api_error_session_expired_body
        ApiErrorKind.VALIDATION -> R.string.api_error_validation_title to R.string.api_error_validation_body
        ApiErrorKind.SYNC_VALIDATION ->
            R.string.api_error_sync_validation_title to R.string.api_error_sync_validation_body
        ApiErrorKind.SERVER_ERROR, ApiErrorKind.UNKNOWN ->
            R.string.api_error_server_title to R.string.api_error_server_body
    }

    val actionLabelRes = when {
        kind == ApiErrorKind.INVALID_CREDENTIALS -> null
        kind == ApiErrorKind.EMAIL_ALREADY_EXISTS -> R.string.action_sign_in_instead
        action == RecoveryActionType.SIGN_IN -> R.string.action_sign_in
        action == RecoveryActionType.SYNC_ACCOUNT -> R.string.action_sync_account
        action == RecoveryActionType.RETRY -> R.string.action_retry
        action == RecoveryActionType.GO_HOME -> R.string.action_back_to_notes
        else -> null
    }

    return LocalizedApiErrorCopy(
        titleRes = titleRes,
        bodyRes = bodyRes,
        actionLabelRes = actionLabelRes
    )
}
