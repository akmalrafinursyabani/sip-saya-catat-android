package id.arafindev.sipsayacatat.ui.editor

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.richtext.DocumentEditor
import id.arafindev.sipsayacatat.domain.richtext.SpanStyleEditor

/**
 * Maps pure-Kotlin domain blocks & spans to Jetpack Compose AnnotatedString and Material 3 styles.
 * Uses SpanStyle only (no ParagraphStyle ranges) inside BasicTextField so Compose renders crisp
 * single-line paragraph breaks with zero phantom blank lines or cursor-offset glitches.
 */
object BlockSpanMapper {

    fun toDocumentAnnotatedString(
        blocks: List<Block>,
        typography: Typography,
        listMarkerColor: Color = Color.Unspecified
    ): AnnotatedString {
        if (blocks.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            blocks.forEachIndexed { index, block ->
                val blockStyle = toTextStyle(block.type, typography)
                val baseSpanStyle = SpanStyle(
                    fontFamily = blockStyle.fontFamily,
                    fontSize = blockStyle.fontSize,
                    fontWeight = blockStyle.fontWeight,
                    letterSpacing = blockStyle.letterSpacing
                )

                val prefix = DocumentEditor.prefixForBlock(blocks, index)
                if (prefix.isNotEmpty()) {
                    val markerStyle = baseSpanStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = listMarkerColor
                    )
                    withStyle(style = markerStyle) {
                        append(prefix)
                    }
                }

                val normalizedSpans = SpanStyleEditor.normalize(block.spans)
                normalizedSpans.forEach { span ->
                    if (span.text.isEmpty()) return@forEach
                    val inlineStyle = span.styles.toComposeSpanStyle()
                    val merged = if (inlineStyle != null) baseSpanStyle.merge(inlineStyle) else baseSpanStyle
                    withStyle(style = merged) {
                        append(span.text)
                    }
                }

                if (index < blocks.lastIndex) {
                    withStyle(style = baseSpanStyle) {
                        append("\n")
                    }
                }
            }
        }
    }

    fun toAnnotatedString(spans: List<TextSpan>): AnnotatedString {
        val normalized = SpanStyleEditor.normalize(spans)
        return buildAnnotatedString {
            normalized.forEach { span ->
                if (span.text.isEmpty()) return@forEach
                val composeStyle = span.styles.toComposeSpanStyle()
                if (composeStyle != null) {
                    withStyle(style = composeStyle) {
                        append(span.text)
                    }
                } else {
                    append(span.text)
                }
            }
        }
    }

    fun fromAnnotatedString(annotatedString: AnnotatedString): List<TextSpan> {
        val text = annotatedString.text
        if (text.isEmpty()) return listOf(TextSpan(text = "", styles = emptyList()))

        val perCharStyles = Array(text.length) { mutableSetOf<InlineStyle>() }
        annotatedString.spanStyles.forEach { range ->
            val start = range.start.coerceIn(0, text.length)
            val end = range.end.coerceIn(0, text.length)
            if (start >= end) return@forEach

            val styles = range.item.toInlineStyles()
            for (i in start until end) {
                perCharStyles[i].addAll(styles)
            }
        }

        val rawSpans = perCharStyles.mapIndexed { index, styleSet ->
            TextSpan(text = text[index].toString(), styles = styleSet.toList())
        }
        return SpanStyleEditor.normalize(rawSpans)
    }

    fun toTextStyle(blockType: BlockType, typography: Typography): TextStyle = when (blockType) {
        BlockType.H1 -> typography.headlineLarge
        BlockType.H2 -> typography.headlineMedium
        BlockType.H3 -> typography.headlineSmall
        BlockType.BODY,
        BlockType.BULLET_LIST,
        BlockType.NUMBERED_LIST,
        BlockType.ALPHA_LIST -> typography.bodyLarge
    }

    private fun List<InlineStyle>.toComposeSpanStyle(): SpanStyle? {
        if (isEmpty()) return null
        val styleSet = toSet()
        return SpanStyle(
            fontWeight = if (InlineStyle.BOLD in styleSet) FontWeight.Bold else null,
            fontStyle = if (InlineStyle.ITALIC in styleSet) FontStyle.Italic else null,
            textDecoration = if (InlineStyle.UNDERLINE in styleSet) TextDecoration.Underline else null
        )
    }

    private fun SpanStyle.toInlineStyles(): Set<InlineStyle> = buildSet {
        if (fontWeight == FontWeight.Bold || fontWeight == FontWeight.SemiBold) {
            add(InlineStyle.BOLD)
        }
        if (fontStyle == FontStyle.Italic) {
            add(InlineStyle.ITALIC)
        }
        if (textDecoration == TextDecoration.Underline) {
            add(InlineStyle.UNDERLINE)
        }
    }
}
