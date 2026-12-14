package id.arafindev.sipsayacatat.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp interceptor attaching the persisted JWT Bearer token to outbound API calls.
 * Never logs raw token values — only logs whether an auth header was attached.
 */
class AuthInterceptor(private val tokenProvider: () -> String?, private val logger: AppLogger = NoOpAppLogger) :
    Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val hasExistingAuth = !original.header(HEADER_AUTHORIZATION).isNullOrBlank()
        val token = if (hasExistingAuth) null else tokenProvider()?.takeIf { it.isNotBlank() }

        val request = if (token != null) {
            original.newBuilder()
                .header(HEADER_AUTHORIZATION, "Bearer $token")
                .build()
        } else {
            original
        }

        logger.d(
            LogTags.NETWORK,
            "-> ${request.method} ${request.url.encodedPath} (authAttached=${token != null || hasExistingAuth})"
        )

        val response = chain.proceed(request)
        logger.d(
            LogTags.NETWORK,
            "<- ${response.code} ${request.method} ${request.url.encodedPath}"
        )
        return response
    }

    companion object {
        const val HEADER_AUTHORIZATION = "Authorization"
    }
}
