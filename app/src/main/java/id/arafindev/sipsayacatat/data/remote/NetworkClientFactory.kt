package id.arafindev.sipsayacatat.data.remote

import com.squareup.moshi.Moshi
import id.arafindev.sipsayacatat.BuildConfig
import id.arafindev.sipsayacatat.data.local.MoshiProvider
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object NetworkClientFactory {

    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val IO_TIMEOUT_SECONDS = 20L

    fun createApi(
        baseUrl: String = BuildConfig.API_BASE_URL,
        tokenProvider: () -> String?,
        moshi: Moshi = MoshiProvider.moshi,
        logger: AppLogger = LogcatAppLogger,
        enableHttpLogging: Boolean = BuildConfig.DEBUG
    ): SipSayaCatatApi {
        val okHttpBuilder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenProvider = tokenProvider, logger = logger))

        if (enableHttpLogging) {
            val loggingInterceptor = HttpLoggingInterceptor { message ->
                logger.d(LogTags.NETWORK, message)
            }.apply {
                // BASIC/HEADERS logs status & timing without dumping raw passwords or JWT bodies
                level = HttpLoggingInterceptor.Level.HEADERS
                redactHeader(AuthInterceptor.HEADER_AUTHORIZATION)
            }
            okHttpBuilder.addInterceptor(loggingInterceptor)
        }

        val normalizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttpBuilder.build())
            .addConverterFactory(MoshiConverterFactory.create(moshi).withNullSerialization())
            .build()
            .create(SipSayaCatatApi::class.java)
    }
}
