package id.arafindev.sipsayacatat.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiErrorEnvelopeDto(
    @param:Json(name = "error")
    val error: ApiErrorDto?
)

@JsonClass(generateAdapter = true)
data class ApiErrorDto(
    @param:Json(name = "code")
    val code: String? = null,
    @param:Json(name = "message")
    val message: String? = null,
    @param:Json(name = "action")
    val action: ApiErrorActionDto? = null,
    @param:Json(name = "details")
    val details: List<ApiErrorDetailDto>? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorActionDto(
    @param:Json(name = "type")
    val type: String? = null,
    @param:Json(name = "label")
    val label: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorDetailDto(
    @param:Json(name = "path")
    val path: String? = null,
    @param:Json(name = "message")
    val message: String? = null
)
