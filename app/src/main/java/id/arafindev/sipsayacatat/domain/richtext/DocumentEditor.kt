package id.arafindev.sipsayacatat.domain.richtext

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.TextSpan

/**
 * Pure Kotlin (KMP-ready, zero Android/Compose imports) document-level editor engine.
 * Lets the UI edit an entire note inside ONE seamless multi-line text field while keeping
 * every paragraph stored cleanly as a Structured JSON `Block` (`h1 | h2 | h3 | body` + `spans[]`).
 */
object DocumentEditor {

    private val canonicalOrder = listOf(
        InlineStyle.BOLD,
        InlineStyle.ITALIC,
        InlineStyle.UNDERLINE
    )

    fun plainText(blocks: List<Block>): String {
        val safeBlocks = ensureNonEmpty(blocks)
        return safeBlocks.joinToString(separator = "\n") { SpanStyleEditor.plainText(it.spans) }
    }

    fun activeBlockTypeAt(blocks: List<Block>, selectionStart: Int, selectionEnd: Int): BlockType {
        val safeBlocks = ensureNonEmpty(blocks)
        val cursor = minOf(selectionStart, selectionEnd).coerceAtLeast(0)
        return blockIndexAt(safeBlocks, cursor).let { safeBlocks[it].type }
    }

    fun activeStylesAt(blocks: List<Block>, selectionStart: Int, selectionEnd: Int): Set<InlineStyle> {
        val units = toDocUnits(ensureNonEmpty(blocks))
        if (units.isEmpty()) return emptySet()

        val start = minOf(selectionStart, selectionEnd).coerceIn(0, units.size)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, units.size)

        if (start == end) {
            if (start == 0) {
                return if (units[0].isNewline) emptySet() else units[0].styles
            }
            val before = units[start - 1]
            return if (before.isNewline) emptySet() else before.styles
        }

        val selectedTextChars = units.subList(start, end).filterNot { it.isNewline }
        if (selectedTextChars.isEmpty()) return emptySet()

        return canonicalOrder
            .filter { style -> selectedTextChars.all { style in it.styles } }
            .toSet()
    }

    /**
     * Changes the BlockType (`H1`, `H2`, `H3`, `BODY`) for every block touched by `[selectionStart, selectionEnd]`.
     */
    fun changeBlockType(blocks: List<Block>, selectionStart: Int, selectionEnd: Int, newType: BlockType): List<Block> {
        val safeBlocks = ensureNonEmpty(blocks)
        val start = minOf(selectionStart, selectionEnd).coerceAtLeast(0)
        val end = maxOf(selectionStart, selectionEnd).coerceAtLeast(0)

        val firstIndex = blockIndexAt(safeBlocks, start)
        val lastIndex = blockIndexAt(safeBlocks, end)

        return safeBlocks.mapIndexed { index, block ->
            if (index in firstIndex..lastIndex) {
                block.copy(type = newType)
            } else {
                block
            }
        }
    }

    /**
     * Toggles [style] across all non-newline characters in `[selectionStart, selectionEnd)`.
     * Works seamlessly across single-line and multi-line selections.
     */
    fun toggleStyle(blocks: List<Block>, selectionStart: Int, selectionEnd: Int, style: InlineStyle): List<Block> {
        val safeBlocks = ensureNonEmpty(blocks)
        val units = toDocUnits(safeBlocks).toMutableList()
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, units.size)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, units.size)
        if (start == end) return safeBlocks

        val targetIndices = (start until end).filterNot { units[it].isNewline }
        if (targetIndices.isEmpty()) return safeBlocks

        val shouldRemove = targetIndices.all { style in units[it].styles }
        targetIndices.forEach { idx ->
            val current = units[idx]
            val updatedStyles = if (shouldRemove) current.styles - style else current.styles + style
            units[idx] = current.copy(styles = updatedStyles)
        }

        return fromDocUnits(
            units = units,
            firstBlockId = safeBlocks.first().id,
            firstBlockType = safeBlocks.first().type
        )
    }

    /**
     * Applies any single-field edit (typing, pasting, Enter for new block, Backspace to merge blocks)
     * while preserving existing block types and inline styles on untouched text.
     */
    fun applyDocumentDiff(
        blocks: List<Block>,
        newText: String,
        activeTypingStyles: Set<InlineStyle> = emptySet(),
        blockIdGenerator: () -> String
    ): List<Block> {
        val safeBlocks = ensureNonEmpty(blocks)
        val oldUnits = toDocUnits(safeBlocks)
        val oldText = oldUnits.map { it.char }.joinToString(separator = "")
        if (oldText == newText) return safeBlocks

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

        val result = ArrayList<DocUnit>(newText.length)
        result.addAll(oldUnits.subList(0, prefixLen))

        val inserted = newText.substring(prefixLen, newText.length - suffixLen)
        inserted.forEach { ch ->
            if (ch == '\n') {
                result.add(
                    DocUnit(
                        char = '\n',
                        styles = emptySet(),
                        isNewline = true,
                        nextBlockId = blockIdGenerator(),
                        nextBlockType = BlockType.BODY
                    )
                )
            } else {
                result.add(
                    DocUnit(
                        char = ch,
                        styles = activeTypingStyles,
                        isNewline = false
                    )
                )
            }
        }

        result.addAll(oldUnits.subList(oldUnits.size - suffixLen, oldUnits.size))

        return fromDocUnits(
            units = result,
            firstBlockId = safeBlocks.first().id,
            firstBlockType = safeBlocks.first().type
        )
    }

    private data class DocUnit(
        val char: Char,
        val styles: Set<InlineStyle>,
        val isNewline: Boolean,
        val nextBlockId: String? = null,
        val nextBlockType: BlockType? = null
    )

    private fun ensureNonEmpty(blocks: List<Block>): List<Block> = blocks.ifEmpty { Note.defaultEmptyBlocks() }

    private fun blockIndexAt(blocks: List<Block>, offset: Int): Int {
        var cursor = 0
        blocks.forEachIndexed { index, block ->
            val len = SpanStyleEditor.plainText(block.spans).length
            val blockEnd = cursor + len
            if (offset <= blockEnd) return index
            cursor = blockEnd + 1 // +1 for '\n' separator
        }
        return blocks.lastIndex
    }

    private fun toDocUnits(blocks: List<Block>): List<DocUnit> {
        val result = ArrayList<DocUnit>()
        blocks.forEachIndexed { index, block ->
            block.spans.forEach { span ->
                val styleSet = span.styles.toSet()
                span.text.forEach { ch ->
                    result.add(DocUnit(char = ch, styles = styleSet, isNewline = false))
                }
            }
            if (index < blocks.lastIndex) {
                val nextBlock = blocks[index + 1]
                result.add(
                    DocUnit(
                        char = '\n',
                        styles = emptySet(),
                        isNewline = true,
                        nextBlockId = nextBlock.id,
                        nextBlockType = nextBlock.type
                    )
                )
            }
        }
        return result
    }

    private fun fromDocUnits(units: List<DocUnit>, firstBlockId: String, firstBlockType: BlockType): List<Block> {
        val blocks = ArrayList<Block>()
        var currentBlockId = firstBlockId
        var currentBlockType = firstBlockType
        val currentChars = ArrayList<DocUnit>()

        fun flushBlock() {
            val rawSpans = currentChars.map { unit ->
                TextSpan(text = unit.char.toString(), styles = unit.styles.toList())
            }
            blocks.add(
                Block(
                    id = currentBlockId,
                    type = currentBlockType,
                    spans = SpanStyleEditor.normalize(rawSpans)
                )
            )
            currentChars.clear()
        }

        units.forEach { unit ->
            if (unit.isNewline) {
                flushBlock()
                currentBlockId = unit.nextBlockId ?: "blk_${blocks.size + 1}"
                currentBlockType = unit.nextBlockType ?: BlockType.BODY
            } else {
                currentChars.add(unit)
            }
        }
        flushBlock()
        return blocks
    }
}
