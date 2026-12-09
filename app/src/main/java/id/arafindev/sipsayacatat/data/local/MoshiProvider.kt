package id.arafindev.sipsayacatat.data.local

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Shared Moshi instance reused across Room `BlocksTypeConverter`
 * and Retrofit `MoshiConverterFactory` (Sprint 2).
 */
object MoshiProvider {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
}
