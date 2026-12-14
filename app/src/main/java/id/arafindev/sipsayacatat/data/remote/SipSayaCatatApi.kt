package id.arafindev.sipsayacatat.data.remote

import id.arafindev.sipsayacatat.data.remote.dto.AuthResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.HealthResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.LoginRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.MeResponseDto
import id.arafindev.sipsayacatat.data.remote.dto.RegisterRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Retrofit contract strictly matching docs/api-contract.yaml.
 */
interface SipSayaCatatApi {

    @GET("health")
    suspend fun getHealth(): HealthResponseDto

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): AuthResponseDto

    @GET("auth/me")
    suspend fun getCurrentUser(): MeResponseDto

    @POST("notes/sync")
    suspend fun syncNotes(@Body body: SyncRequestDto): SyncResponseDto
}
