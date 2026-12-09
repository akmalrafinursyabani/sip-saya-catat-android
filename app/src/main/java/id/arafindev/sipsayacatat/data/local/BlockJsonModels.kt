package id.arafindev.sipsayacatat.data.local

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan

/**
 * Moshi JSON models matching docs/api-contract.yaml (`Block` & `TextSpan`)
 * and RoboPOJOGenerator's `@Json` convention.
 */
@JsonClass(generateAdapter = true)
data class TextSpanJson(
    @param:Json(name = "text")
    val text: String,
    @param:Json(name = "styles")
    val styles: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BlockJson(
    @param:Json(name = "id")
    val id: String,
    @param:Json(name = "type")
    val type: String,
    @param:Json(name = "spans")
    val spans: List<TextSpanJson>
)

fun BlockJson.toDomain(): Block {
    val parsedSpans = spans
        .map { span ->
            TextSpan(
                text = span.text,
                styles = span.styles.mapNotNull { InlineStyle.fromApiValueOrNull(it) }.distinct()
            )
        }
        .ifEmpty { listOf(TextSpan(text = "")) }
    return Block(
        id = id,
        type = BlockType.fromApiValue(type),
        spans = parsedSpans
    )
}

fun Block.toJsonModel(): BlockJson {
    val normalizedSpans = spans
        .ifEmpty { listOf(TextSpan(text = "")) }
        .map { span ->
            TextSpanJson(
                text = span.text,
                styles = span.styles.map { it.apiValue }.distinct()
            )
        }
    return BlockJson(
        id = id,
        type = type.apiValue,
        spans = normalizedSpans
    )
}
