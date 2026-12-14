package id.arafindev.sipsayacatat.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import id.arafindev.sipsayacatat.domain.model.AuthUser

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    @param:Json(name = "status")
    val status: String,
    @param:Json(name = "timestamp")
    val timestamp: String
)

@JsonClass(generateAdapter = true)
data class RegisterRequestDto(
    @param:Json(name = "email")
    val email: String,
    @param:Json(name = "password")
    val password: String
)

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    @param:Json(name = "email")
    val email: String,
    @param:Json(name = "password")
    val password: String
)

@JsonClass(generateAdapter = true)
data class UserDto(
    @param:Json(name = "id")
    val id: String,
    @param:Json(name = "email")
    val email: String,
    @param:Json(name = "createdAt")
    val createdAt: String
) {
    fun toDomain(): AuthUser = AuthUser(
        id = id,
        email = email,
        createdAt = createdAt
    )
}

@JsonClass(generateAdapter = true)
data class AuthResponseDto(
    @param:Json(name = "token")
    val token: String,
    @param:Json(name = "user")
    val user: UserDto
)

@JsonClass(generateAdapter = true)
data class MeResponseDto(
    @param:Json(name = "user")
    val user: UserDto
)
