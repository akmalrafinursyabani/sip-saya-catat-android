package id.arafindev.sipsayacatat.domain.richtext

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan

/**
 * Pure Kotlin (KMP-ready, zero Android/Compose imports) rich-text span manipulation engine.
 * Guarantees every block stays normalized according to docs/api-contract.yaml.
 */
object SpanStyleEditor {

    private val canonicalOrder = listOf(
        InlineStyle.BOLD,
        InlineStyle.ITALIC,
        InlineStyle.UNDERLINE
    )

    fun plainText(spans: List<TextSpan>): String = spans.joinToString(separator = "") { it.text }

    fun normalize(spans: List<TextSpan>): List<TextSpan> = fromStyledChars(toStyledChars(spans))

    /**
     * Returns styles active at a cursor or covering an entire non-empty selection [start, end).
     * Mirrors Notion / Google Docs toolbar behavior.
     */
    fun activeStylesAt(spans: List<TextSpan>, start: Int, end: Int): Set<InlineStyle> {
        val chars = toStyledChars(spans)
        if (chars.isEmpty()) return emptySet()

        val rangeStart = minOf(start, end).coerceIn(0, chars.size)
        val rangeEnd = maxOf(start, end).coerceIn(0, chars.size)

        if (rangeStart == rangeEnd) {
            val probeIndex = if (rangeStart > 0) rangeStart - 1 else 0
            return chars[probeIndex].styles
        }

        val selectedSlice = chars.subList(rangeStart, rangeEnd)
        return canonicalOrder
            .filter { style -> selectedSlice.all { style in it.styles } }
            .toSet()
    }

    /**
     * Toggles [style] across [start, end):
     * - If every character in the selection already has [style], removes it.
     * - Otherwise applies [style] to the whole selection.
     */
    fun toggleStyle(spans: List<TextSpan>, start: Int, end: Int, style: InlineStyle): List<TextSpan> {
        val chars = toStyledChars(spans).toMutableList()
        if (chars.isEmpty()) return listOf(TextSpan(text = ""))

        val rangeStart = minOf(start, end).coerceIn(0, chars.size)
        val rangeEnd = maxOf(start, end).coerceIn(0, chars.size)
        if (rangeStart == rangeEnd) return fromStyledChars(chars)

        val shouldRemove = (rangeStart until rangeEnd).all { style in chars[it].styles }
        for (i in rangeStart until rangeEnd) {
            val updatedStyles = if (shouldRemove) {
                chars[i].styles - style
            } else {
                chars[i].styles + style
            }
            chars[i] = chars[i].copy(styles = updatedStyles)
        }
        return fromStyledChars(chars)
    }

    /**
     * Applies a plain-text edit (typing, pasting, autocorrect, backspace) while preserving
     * existing inline styles on untouched prefix/suffix text and applying [activeTypingStyles]
     * to newly inserted characters.
     */
    fun applyTextDiff(
        spans: List<TextSpan>,
        newText: String,
        activeTypingStyles: Set<InlineStyle> = emptySet()
    ): List<TextSpan> {
        val oldChars = toStyledChars(spans)
        val oldText = oldChars.map { it.char }.joinToString(separator = "")
        if (oldText == newText) return fromStyledChars(oldChars)

        val minLen = minOf(oldText.length, newText.length)
        var prefixLen = 0
        while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
            prefixLen++
        }

        val maxSuffix = minOf(oldText.length - prefixLen, newText.length - prefixLen)
        var suffixLen = 0
        while (
            suffixLen < maxSuffix &&
            oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
        ) {
            suffixLen++
        }

        val result = ArrayList<StyledChar>(newText.length)
        result.addAll(oldChars.subList(0, prefixLen))

        val inserted = newText.substring(prefixLen, newText.length - suffixLen)
        inserted.forEach { ch ->
            result.add(StyledChar(char = ch, styles = activeTypingStyles))
        }

        result.addAll(oldChars.subList(oldChars.size - suffixLen, oldChars.size))
        return fromStyledChars(result)
    }

    fun changeBlockType(block: Block, newType: BlockType): Block = block.copy(type = newType)

    /**
     * Splits a block at [cursorIndex] (e.g., when pressing Enter).
     * Splitting a heading creates a BODY block below it (Notion-like flow).
     */
    fun splitBlockAt(block: Block, cursorIndex: Int, newBlockId: String): Pair<Block, Block> {
        val chars = toStyledChars(block.spans)
        val splitPos = cursorIndex.coerceIn(0, chars.size)

        val firstSpans = fromStyledChars(chars.subList(0, splitPos))
        val secondSpans = fromStyledChars(chars.subList(splitPos, chars.size))
        val nextType = if (block.type == BlockType.BODY) BlockType.BODY else BlockType.BODY

        val firstBlock = block.copy(spans = firstSpans)
        val secondBlock = Block(id = newBlockId, type = nextType, spans = secondSpans)
        return firstBlock to secondBlock
    }

    /**
     * Merges [second] into the end of [first] (e.g., when pressing Backspace at index 0).
     */
    fun mergeBlocks(first: Block, second: Block): Block {
        val combined = toStyledChars(first.spans) + toStyledChars(second.spans)
        return first.copy(spans = fromStyledChars(combined))
    }

    private data class StyledChar(val char: Char, val styles: Set<InlineStyle>)

    private fun toStyledChars(spans: List<TextSpan>): List<StyledChar> {
        val result = ArrayList<StyledChar>()
        spans.forEach { span ->
            val styleSet = span.styles.toSet()
            span.text.forEach { ch ->
                result.add(StyledChar(char = ch, styles = styleSet))
            }
        }
        return result
    }

    private fun fromStyledChars(chars: List<StyledChar>): List<TextSpan> {
        if (chars.isEmpty()) return listOf(TextSpan(text = "", styles = emptyList()))

        val spans = ArrayList<TextSpan>()
        var currentStyles = chars.first().styles
        val buffer = StringBuilder()

        chars.forEach { sc ->
            if (sc.styles == currentStyles) {
                buffer.append(sc.char)
            } else {
                spans.add(TextSpan(text = buffer.toString(), styles = orderStyles(currentStyles)))
                buffer.clear()
                buffer.append(sc.char)
                currentStyles = sc.styles
            }
        }
        if (buffer.isNotEmpty()) {
            spans.add(TextSpan(text = buffer.toString(), styles = orderStyles(currentStyles)))
        }
        return spans.ifEmpty { listOf(TextSpan(text = "", styles = emptyList())) }
    }

    private fun orderStyles(styles: Set<InlineStyle>): List<InlineStyle> = canonicalOrder.filter { it in styles }
}
