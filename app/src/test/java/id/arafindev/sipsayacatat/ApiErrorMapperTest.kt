package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.remote.ApiErrorMapper
import id.arafindev.sipsayacatat.data.remote.ApiRequestContext
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiErrorMapperTest {

    private val mapper = ApiErrorMapper(logger = NoOpAppLogger)

    @Test
    fun `maps offline and timeout exceptions to retryable semantic errors`() {
        val offline = mapper.map(UnknownHostException("no dns"), ApiRequestContext.LOGIN)
        assertEquals(ApiErrorKind.OFFLINE, offline.kind)
        assertEquals(RecoveryActionType.RETRY, offline.action)

        val timeout = mapper.map(SocketTimeoutException("timeout"), ApiRequestContext.LOGIN)
        assertEquals(ApiErrorKind.TIMEOUT, timeout.kind)
        assertEquals(RecoveryActionType.RETRY, timeout.action)

        val refused = mapper.map(ConnectException("refused"), ApiRequestContext.SESSION_CHECK)
        assertEquals(ApiErrorKind.TIMEOUT, refused.kind)
        assertEquals(RecoveryActionType.RETRY, refused.action)
    }

    @Test
    fun `maps SDD http error envelopes accurately across auth and not-found contexts`() {
        val badLogin = httpException(
            code = 401,
            json = """
                {"error":{"code":"UNAUTHORIZED","message":"Wrong creds",
                "action":{"type":"RETRY","label":"Try again"}}}
            """.trimIndent()
        )
        val loginFailure = mapper.map(badLogin, ApiRequestContext.LOGIN)
        assertEquals(ApiErrorKind.INVALID_CREDENTIALS, loginFailure.kind)
        assertNull(loginFailure.action)

        val expired = httpException(
            code = 401,
            json = """
                {"error":{"code":"UNAUTHORIZED","message":"Expired",
                "action":{"type":"SIGN_IN","label":"Sign in"}}}
            """.trimIndent()
        )
        val sessionFailure = mapper.map(expired, ApiRequestContext.SESSION_CHECK)
        assertEquals(ApiErrorKind.SESSION_EXPIRED, sessionFailure.kind)
        assertEquals(RecoveryActionType.SIGN_IN, sessionFailure.action)

        val duplicateEmail = httpException(
            code = 409,
            json = """
                {"error":{"code":"CONFLICT","message":"Exists",
                "action":{"type":"SIGN_IN","label":"Sign in"}}}
            """.trimIndent()
        )
        val registerFailure = mapper.map(duplicateEmail, ApiRequestContext.REGISTER)
        assertEquals(ApiErrorKind.EMAIL_ALREADY_EXISTS, registerFailure.kind)
        assertEquals(RecoveryActionType.SIGN_IN, registerFailure.action)

        val notFound = httpException(
            code = 404,
            json = """
                {"error":{"code":"NOT_FOUND","message":"Missing",
                "action":{"type":"SYNC_ACCOUNT","label":"Sync"}}}
            """.trimIndent()
        )
        val notFoundFailure = mapper.map(notFound, ApiRequestContext.GENERAL)
        assertEquals(ApiErrorKind.NOT_FOUND, notFoundFailure.kind)
        assertEquals(RecoveryActionType.SYNC_ACCOUNT, notFoundFailure.action)

        val validation = httpException(
            code = 400,
            json = """
                {"error":{"code":"VALIDATION_ERROR","message":"Bad",
                "details":[{"path":"password","message":"Too short"}]}}
            """.trimIndent()
        )
        val validationFailure = mapper.map(validation, ApiRequestContext.REGISTER)
        assertEquals(ApiErrorKind.VALIDATION, validationFailure.kind)
        assertEquals("Too short", validationFailure.fieldErrors["password"])

        val syncValidationFailure = mapper.map(validation, ApiRequestContext.SYNC)
        assertEquals(ApiErrorKind.SYNC_VALIDATION, syncValidationFailure.kind)
        assertEquals(RecoveryActionType.RETRY, syncValidationFailure.action)

        val serverError = httpException(
            code = 500,
            json = """{"error":{"code":"INTERNAL_SERVER_ERROR","message":"Oops"}}"""
        )
        val serverFailure = mapper.map(serverError, ApiRequestContext.GENERAL)
        assertEquals(ApiErrorKind.SERVER_ERROR, serverFailure.kind)
        assertEquals(RecoveryActionType.RETRY, serverFailure.action)
    }

    private fun httpException(code: Int, json: String): HttpException {
        val body = json.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(code, body))
    }
}
