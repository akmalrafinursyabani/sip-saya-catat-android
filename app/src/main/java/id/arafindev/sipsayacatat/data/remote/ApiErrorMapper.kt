package id.arafindev.sipsayacatat.data.remote

import com.squareup.moshi.Moshi
import id.arafindev.sipsayacatat.data.local.MoshiProvider
import id.arafindev.sipsayacatat.data.remote.dto.ApiErrorEnvelopeDto
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException

enum class ApiRequestContext {
    LOGIN,
    REGISTER,
    SESSION_CHECK,
    SYNC,
    GENERAL
}

/**
 * Converts Retrofit / OkHttp exceptions and SDD `ErrorResponse` JSON envelopes
 * into semantic [ApiFailure] instances while logging full technical diagnostics to Logcat.
 */
class ApiErrorMapper(moshi: Moshi = MoshiProvider.moshi, private val logger: AppLogger = NoOpAppLogger) {
    private val envelopeAdapter = moshi.adapter(ApiErrorEnvelopeDto::class.java)

    fun map(throwable: Throwable, context: ApiRequestContext = ApiRequestContext.GENERAL): ApiFailure =
        when (throwable) {
            is HttpException -> mapHttpException(throwable, context)
            is UnknownHostException -> {
                logger.w(LogTags.NETWORK, "Offline / host unresolved in $context", throwable)
                ApiFailure(kind = ApiErrorKind.OFFLINE, action = RecoveryActionType.RETRY)
            }
            is SocketTimeoutException, is ConnectException -> {
                logger.w(LogTags.NETWORK, "Connection timeout/refused in $context", throwable)
                ApiFailure(kind = ApiErrorKind.TIMEOUT, action = RecoveryActionType.RETRY)
            }
            is IOException -> {
                logger.w(LogTags.NETWORK, "Network I/O error in $context: ${throwable.message}", throwable)
                ApiFailure(kind = ApiErrorKind.TIMEOUT, action = RecoveryActionType.RETRY)
            }
            else -> {
                logger.e(LogTags.NETWORK, "Unexpected error in $context", throwable)
                ApiFailure(kind = ApiErrorKind.UNKNOWN, action = RecoveryActionType.RETRY)
            }
        }

    private fun mapHttpException(exception: HttpException, context: ApiRequestContext): ApiFailure {
        val code = exception.code()
        val rawBody = runCatching { exception.response()?.errorBody()?.string() }.getOrNull()
        val parsed = rawBody?.takeIf { it.isNotBlank() }?.let { body ->
            runCatching { envelopeAdapter.fromJson(body) }.getOrNull()?.error
        }

        val serverCode = parsed?.code
        val action = RecoveryActionType.fromApiValueOrNull(parsed?.action?.type)
        val fieldErrors = parsed?.details
            .orEmpty()
            .mapNotNull { detail ->
                val path = detail.path?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val message = detail.message?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                path to message
            }
            .toMap()

        logger.w(
            LogTags.NETWORK,
            "HTTP $code in $context (serverCode=$serverCode, details=$fieldErrors, action=${action?.apiValue})"
        )

        val kind = when {
            (code == 400 || serverCode == "VALIDATION_ERROR") && context == ApiRequestContext.SYNC ->
                ApiErrorKind.SYNC_VALIDATION
            code == 400 || serverCode == "VALIDATION_ERROR" -> ApiErrorKind.VALIDATION
            code == 401 && context == ApiRequestContext.LOGIN -> ApiErrorKind.INVALID_CREDENTIALS
            code == 401 || serverCode == "UNAUTHORIZED" -> ApiErrorKind.SESSION_EXPIRED
            code == 404 || serverCode == "NOT_FOUND" -> ApiErrorKind.NOT_FOUND
            code == 409 && context == ApiRequestContext.REGISTER -> ApiErrorKind.EMAIL_ALREADY_EXISTS
            code == 409 || serverCode == "CONFLICT" -> ApiErrorKind.CONFLICT
            code in 500..599 -> ApiErrorKind.SERVER_ERROR
            else -> ApiErrorKind.UNKNOWN
        }

        val resolvedAction = when {
            kind == ApiErrorKind.INVALID_CREDENTIALS -> null
            action != null -> action
            kind == ApiErrorKind.SESSION_EXPIRED || kind == ApiErrorKind.EMAIL_ALREADY_EXISTS ->
                RecoveryActionType.SIGN_IN
            kind == ApiErrorKind.NOT_FOUND -> RecoveryActionType.SYNC_ACCOUNT
            kind == ApiErrorKind.SYNC_VALIDATION ||
                kind == ApiErrorKind.SERVER_ERROR ||
                kind == ApiErrorKind.UNKNOWN -> RecoveryActionType.RETRY
            else -> null
        }

        return ApiFailure(
            kind = kind,
            action = resolvedAction,
            fieldErrors = fieldErrors,
            serverMessage = parsed?.message,
            httpCode = code
        )
    }
}
