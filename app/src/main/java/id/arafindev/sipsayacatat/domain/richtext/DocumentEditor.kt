package id.arafindev.sipsayacatat.domain.richtext

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.TextSpan

/**
 * Result of applying a single-field document edit, including the exact adjusted cursor position
 * when Google Docs-style list auto-formatting (`- `, `1. `, Enter continuation/exit, Backspace)
 * modifies line prefixes.
 */
data class DocumentEditResult(
    val blocks: List<Block>,
    val selectionStart: Int,
    val selectionEnd: Int,
    val didAdjustSelection: Boolean = false
)

/**
 * Pure Kotlin (KMP-ready, zero Android/Compose imports) document-level editor engine.
 * Lets the UI edit an entire note inside ONE seamless multi-line text field while keeping
 * every paragraph stored cleanly as a Structured JSON `Block`
 * (`h1 | h2 | h3 | body | bullet_list | numbered_list` + `spans[]`).
 */
object DocumentEditor {

    const val BULLET_PREFIX = "  •  "
    private const val NUMBERED_INDENT = "  "

    private val canonicalOrder = listOf(
        InlineStyle.BOLD,
        InlineStyle.ITALIC,
        InlineStyle.UNDERLINE
    )

    fun prefixForBlock(blocks: List<Block>, index: Int): String {
        val block = blocks.getOrNull(index) ?: return ""
        return when (block.type) {
            BlockType.BULLET_LIST -> BULLET_PREFIX
            BlockType.NUMBERED_LIST -> {
                var num = 1
                var cursor = index - 1
                while (cursor >= 0 && blocks[cursor].type == BlockType.NUMBERED_LIST) {
                    num++
                    cursor--
                }
                "$NUMBERED_INDENT$num. "
            }
            BlockType.ALPHA_LIST -> {
                var num = 1
                var cursor = index - 1
                while (cursor >= 0 && blocks[cursor].type == BlockType.ALPHA_LIST) {
                    num++
                    cursor--
                }
                "$NUMBERED_INDENT${Note.toAlphaLabel(num)}. "
            }
            else -> ""
        }
    }

    /**
     * Returns the rendered text shown inside the unified BasicTextField
     * (including indented `"  •  "` and `"  1. "` visual prefixes for list blocks).
     */
    fun plainText(blocks: List<Block>): String {
        val safeBlocks = ensureNonEmpty(blocks)
        return safeBlocks.mapIndexed { index, block ->
            prefixForBlock(safeBlocks, index) + SpanStyleEditor.plainText(block.spans)
        }.joinToString(separator = "\n")
    }

    fun activeBlockTypeAt(blocks: List<Block>, selectionStart: Int, selectionEnd: Int): BlockType {
        val safeBlocks = ensureNonEmpty(blocks)
        val cursor = minOf(selectionStart, selectionEnd).coerceAtLeast(0)
        return blockIndexAt(safeBlocks, cursor).let { safeBlocks[it].type }
    }

    fun activeStylesAt(blocks: List<Block>, selectionStart: Int, selectionEnd: Int): Set<InlineStyle> {
        val safeBlocks = ensureNonEmpty(blocks)
        val start = minOf(selectionStart, selectionEnd).coerceAtLeast(0)
        val end = maxOf(selectionStart, selectionEnd).coerceAtLeast(0)

        // Fast zero-allocation path for cursor-only checks (most frequent event while typing/tapping)
        if (start == end) {
            return stylesAtCursorOffset(safeBlocks, start)
        }

        val units = toDocUnits(safeBlocks)
        if (units.isEmpty()) return emptySet()

        val clampedStart = start.coerceIn(0, units.size)
        val clampedEnd = end.coerceIn(0, units.size)
        val selectedTextChars = units.subList(clampedStart, clampedEnd).filterNot { it.isStructural }
        if (selectedTextChars.isEmpty()) return emptySet()

        return canonicalOrder
            .filter { style -> selectedTextChars.all { style in it.styles } }
            .toSet()
    }

    private fun stylesAtCursorOffset(blocks: List<Block>, offset: Int): Set<InlineStyle> {
        var lineStart = 0
        blocks.forEachIndexed { index, block ->
            val prefixLen = prefixForBlock(blocks, index).length
            val contentStart = lineStart + prefixLen
            var contentCursor = contentStart
            val contentLen = SpanStyleEditor.plainText(block.spans).length
            val lineEnd = contentStart + contentLen

            if (offset <= lineEnd) {
                if (contentLen == 0 || offset < contentStart) return emptySet()
                val probe = if (offset > contentStart) offset - 1 else contentStart
                block.spans.forEach { span ->
                    val spanEnd = contentCursor + span.text.length
                    if (span.text.isNotEmpty() && probe in contentCursor until spanEnd) {
                        return span.styles.toSet()
                    }
                    contentCursor = spanEnd
                }
                return emptySet()
            }
            lineStart = lineEnd + 1
        }
        return emptySet()
    }

    /**
     * Changes the BlockType (`H1`, `H2`, `H3`, `BODY`, `BULLET_LIST`, `NUMBERED_LIST`)
     * for every block touched by `[selectionStart, selectionEnd]` and adjusts the cursor
     * if list prefixes were added or removed.
     */
    fun toggleOrSetBlockTypeWithSelection(
        blocks: List<Block>,
        selectionStart: Int,
        selectionEnd: Int,
        targetType: BlockType
    ): DocumentEditResult {
        val safeBlocks = ensureNonEmpty(blocks)
        val currentType = activeBlockTypeAt(safeBlocks, selectionStart, selectionEnd)
        val resolvedType = if (targetType.isList && currentType == targetType) {
            BlockType.BODY
        } else {
            targetType
        }
        return changeBlockTypeWithSelection(safeBlocks, selectionStart, selectionEnd, resolvedType)
    }

    fun changeBlockTypeWithSelection(
        blocks: List<Block>,
        selectionStart: Int,
        selectionEnd: Int,
        newType: BlockType
    ): DocumentEditResult {
        val safeBlocks = ensureNonEmpty(blocks)
        val start = minOf(selectionStart, selectionEnd).coerceAtLeast(0)
        val end = maxOf(selectionStart, selectionEnd).coerceAtLeast(0)

        val firstIndex = blockIndexAt(safeBlocks, start)
        val lastIndex = blockIndexAt(safeBlocks, end)

        val oldPrefixBeforeStart = totalPrefixLengthUpTo(safeBlocks, firstIndex)
        val updated = safeBlocks.mapIndexed { index, block ->
            if (index in firstIndex..lastIndex) block.copy(type = newType) else block
        }
        val newPrefixBeforeStart = totalPrefixLengthUpTo(updated, firstIndex)
        val delta = newPrefixBeforeStart - oldPrefixBeforeStart

        val maxLen = plainText(updated).length
        val nextStart = (selectionStart + delta).coerceIn(0, maxLen)
        val nextEnd = (selectionEnd + delta).coerceIn(0, maxLen)
        return DocumentEditResult(
            blocks = updated,
            selectionStart = nextStart,
            selectionEnd = nextEnd,
            didAdjustSelection = delta != 0
        )
    }

    fun changeBlockType(blocks: List<Block>, selectionStart: Int, selectionEnd: Int, newType: BlockType): List<Block> =
        changeBlockTypeWithSelection(blocks, selectionStart, selectionEnd, newType).blocks

    /**
     * Toggles [style] across all editable (non-prefix, non-newline) characters in `[selectionStart, selectionEnd)`.
     */
    fun toggleStyle(blocks: List<Block>, selectionStart: Int, selectionEnd: Int, style: InlineStyle): List<Block> {
        val safeBlocks = ensureNonEmpty(blocks)
        val units = toDocUnits(safeBlocks).toMutableList()
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, units.size)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, units.size)
        if (start == end) return safeBlocks

        val targetIndices = (start until end).filterNot { units[it].isStructural }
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
     * Applies any single-field edit with full Google Docs-style list intelligence:
     * 1. Typing `"- "` or `"* "` at the start of a BODY line -> converts to indented `BULLET_LIST` (`  •  `).
     * 2. Typing `"1. "` at the start of a BODY line -> converts to indented `NUMBERED_LIST` (`  1. `).
     * 3. Pressing Enter on a non-empty list item -> continues the list (`  •  ` or auto-incremented `  2. `).
     * 4. Pressing Enter on an empty list item -> exits the list cleanly back to `BODY`.
     * 5. Backspacing into a list prefix (`  •  ` or `  1. `) -> exits the list back to `BODY` keeping content.
     */
    fun applyDocumentEdit(
        blocks: List<Block>,
        newText: String,
        selectionStart: Int,
        selectionEnd: Int,
        activeTypingStyles: Set<InlineStyle> = emptySet(),
        blockIdGenerator: () -> String
    ): DocumentEditResult {
        val safeBlocks = ensureNonEmpty(blocks)
        val oldUnits = toDocUnits(safeBlocks)
        val oldText = oldUnits.map { it.char }.joinToString(separator = "")
        if (oldText == newText) {
            return DocumentEditResult(safeBlocks, selectionStart, selectionEnd, didAdjustSelection = false)
        }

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

        val deletedCount = oldText.length - prefixLen - suffixLen
        val inserted = newText.substring(prefixLen, newText.length - suffixLen)

        // 1) Backspace into a list prefix -> exit list cleanly back to BODY, keeping line text.
        if (deletedCount > 0 && inserted.isEmpty()) {
            val deletedRange = prefixLen until (prefixLen + deletedCount)
            val touchedPrefixUnit = deletedRange.firstOrNull { oldUnits[it].isPrefix }
            if (touchedPrefixUnit != null) {
                val targetBlockIndex = blockIndexAt(safeBlocks, touchedPrefixUnit)
                val updatedBlocks = safeBlocks.mapIndexed { idx, block ->
                    if (idx == targetBlockIndex) block.copy(type = BlockType.BODY) else block
                }
                val newCursor = lineStartOffset(updatedBlocks, targetBlockIndex)
                return DocumentEditResult(
                    blocks = updatedBlocks,
                    selectionStart = newCursor,
                    selectionEnd = newCursor,
                    didAdjustSelection = true
                )
            }
        }

        // 2) Single Enter pressed on a list block -> exit if empty, or continue list with next prefix.
        if (inserted == "\n" && deletedCount == 0) {
            val currentBlockIndex = blockIndexAt(safeBlocks, prefixLen)
            val currentBlock = safeBlocks[currentBlockIndex]
            if (currentBlock.type.isList) {
                val contentText = SpanStyleEditor.plainText(currentBlock.spans)
                if (contentText.isEmpty()) {
                    // Empty list item + Enter -> exit list cleanly back to BODY on the same line
                    val exitedBlocks = safeBlocks.mapIndexed { idx, block ->
                        if (idx == currentBlockIndex) block.copy(type = BlockType.BODY) else block
                    }
                    val cursor = lineStartOffset(exitedBlocks, currentBlockIndex)
                    return DocumentEditResult(
                        blocks = exitedBlocks,
                        selectionStart = cursor,
                        selectionEnd = cursor,
                        didAdjustSelection = true
                    )
                }

                // Non-empty list item + Enter -> split and continue the same list type below
                val resultUnits = ArrayList<DocUnit>(newText.length)
                resultUnits.addAll(oldUnits.subList(0, prefixLen))
                resultUnits.add(
                    DocUnit(
                        char = '\n',
                        styles = emptySet(),
                        isNewline = true,
                        isPrefix = false,
                        nextBlockId = blockIdGenerator(),
                        nextBlockType = currentBlock.type
                    )
                )
                resultUnits.addAll(oldUnits.subList(oldUnits.size - suffixLen, oldUnits.size))

                val nextBlocks = fromDocUnits(
                    units = resultUnits,
                    firstBlockId = safeBlocks.first().id,
                    firstBlockType = safeBlocks.first().type
                )
                val newBlockIndex = currentBlockIndex + 1
                val newCursor = lineStartOffset(nextBlocks, newBlockIndex) +
                    prefixForBlock(nextBlocks, newBlockIndex).length
                return DocumentEditResult(
                    blocks = nextBlocks,
                    selectionStart = newCursor,
                    selectionEnd = newCursor,
                    didAdjustSelection = true
                )
            }
        }

        // 3) Standard document diff (preserving untouched styles & block types)
        val resultUnits = ArrayList<DocUnit>(newText.length)
        resultUnits.addAll(oldUnits.subList(0, prefixLen))

        inserted.forEach { ch ->
            if (ch == '\n') {
                resultUnits.add(
                    DocUnit(
                        char = '\n',
                        styles = emptySet(),
                        isNewline = true,
                        isPrefix = false,
                        nextBlockId = blockIdGenerator(),
                        nextBlockType = BlockType.BODY
                    )
                )
            } else {
                resultUnits.add(
                    DocUnit(
                        char = ch,
                        styles = activeTypingStyles,
                        isNewline = false,
                        isPrefix = false
                    )
                )
            }
        }

        resultUnits.addAll(oldUnits.subList(oldUnits.size - suffixLen, oldUnits.size))

        val diffedBlocks = fromDocUnits(
            units = resultUnits,
            firstBlockId = safeBlocks.first().id,
            firstBlockType = safeBlocks.first().type
        )

        // 4) Google Docs auto-list detection on the active BODY line when user types "- " or "1. "
        if (inserted.isNotEmpty() && selectionStart == selectionEnd) {
            val activeIdx = blockIndexAt(diffedBlocks, selectionStart)
            val activeBlock = diffedBlocks[activeIdx]
            if (activeBlock.type == BlockType.BODY) {
                val blockPlain = SpanStyleEditor.plainText(activeBlock.spans)
                val lineStart = lineStartOffset(diffedBlocks, activeIdx)
                val localCursor = (selectionStart - lineStart).coerceIn(0, blockPlain.length)

                if ((blockPlain.startsWith("- ") || blockPlain.startsWith("* ")) && localCursor >= 2) {
                    val strippedSpans = SpanStyleEditor.applyTextDiff(
                        spans = activeBlock.spans,
                        newText = blockPlain.removeRange(0, 2)
                    )
                    val converted = diffedBlocks.mapIndexed { idx, block ->
                        if (idx == activeIdx) {
                            block.copy(type = BlockType.BULLET_LIST, spans = strippedSpans)
                        } else {
                            block
                        }
                    }
                    val newPrefixLen = prefixForBlock(converted, activeIdx).length
                    val adjustedCursor = lineStart + newPrefixLen + (localCursor - 2)
                    return DocumentEditResult(
                        blocks = converted,
                        selectionStart = adjustedCursor,
                        selectionEnd = adjustedCursor,
                        didAdjustSelection = true
                    )
                }

                if (blockPlain.startsWith("1. ") && localCursor >= 3) {
                    val strippedSpans = SpanStyleEditor.applyTextDiff(
                        spans = activeBlock.spans,
                        newText = blockPlain.removeRange(0, 3)
                    )
                    val converted = diffedBlocks.mapIndexed { idx, block ->
                        if (idx == activeIdx) {
                            block.copy(type = BlockType.NUMBERED_LIST, spans = strippedSpans)
                        } else {
                            block
                        }
                    }
                    val newPrefixLen = prefixForBlock(converted, activeIdx).length
                    val adjustedCursor = lineStart + newPrefixLen + (localCursor - 3)
                    return DocumentEditResult(
                        blocks = converted,
                        selectionStart = adjustedCursor,
                        selectionEnd = adjustedCursor,
                        didAdjustSelection = true
                    )
                }

                if (blockPlain.startsWith("a. ") && localCursor >= 3) {
                    val strippedSpans = SpanStyleEditor.applyTextDiff(
                        spans = activeBlock.spans,
                        newText = blockPlain.removeRange(0, 3)
                    )
                    val converted = diffedBlocks.mapIndexed { idx, block ->
                        if (idx == activeIdx) {
                            block.copy(type = BlockType.ALPHA_LIST, spans = strippedSpans)
                        } else {
                            block
                        }
                    }
                    val newPrefixLen = prefixForBlock(converted, activeIdx).length
                    val adjustedCursor = lineStart + newPrefixLen + (localCursor - 3)
                    return DocumentEditResult(
                        blocks = converted,
                        selectionStart = adjustedCursor,
                        selectionEnd = adjustedCursor,
                        didAdjustSelection = true
                    )
                }
            }
        }

        val maxLen = plainText(diffedBlocks).length
        val clampedStart = selectionStart.coerceIn(0, maxLen)
        val clampedEnd = selectionEnd.coerceIn(0, maxLen)
        return DocumentEditResult(
            blocks = diffedBlocks,
            selectionStart = clampedStart,
            selectionEnd = clampedEnd,
            didAdjustSelection = false
        )
    }

    fun applyDocumentDiff(
        blocks: List<Block>,
        newText: String,
        activeTypingStyles: Set<InlineStyle> = emptySet(),
        blockIdGenerator: () -> String
    ): List<Block> = applyDocumentEdit(
        blocks = blocks,
        newText = newText,
        selectionStart = newText.length,
        selectionEnd = newText.length,
        activeTypingStyles = activeTypingStyles,
        blockIdGenerator = blockIdGenerator
    ).blocks

    private data class DocUnit(
        val char: Char,
        val styles: Set<InlineStyle>,
        val isNewline: Boolean,
        val isPrefix: Boolean,
        val nextBlockId: String? = null,
        val nextBlockType: BlockType? = null
    ) {
        val isStructural: Boolean
            get() = isNewline || isPrefix
    }

    private fun ensureNonEmpty(blocks: List<Block>): List<Block> = blocks.ifEmpty { Note.defaultEmptyBlocks() }

    private fun lineStartOffset(blocks: List<Block>, targetIndex: Int): Int {
        var cursor = 0
        for (i in 0 until targetIndex.coerceAtMost(blocks.size)) {
            val lineLen = prefixForBlock(blocks, i).length + SpanStyleEditor.plainText(blocks[i].spans).length
            cursor += lineLen + 1 // +1 for '\n'
        }
        return cursor
    }

    private fun totalPrefixLengthUpTo(blocks: List<Block>, targetIndex: Int): Int {
        var total = 0
        for (i in 0..targetIndex.coerceAtMost(blocks.lastIndex)) {
            total += prefixForBlock(blocks, i).length
        }
        return total
    }

    private fun blockIndexAt(blocks: List<Block>, offset: Int): Int {
        var cursor = 0
        blocks.forEachIndexed { index, block ->
            val len = prefixForBlock(blocks, index).length + SpanStyleEditor.plainText(block.spans).length
            val blockEnd = cursor + len
            if (offset <= blockEnd) return index
            cursor = blockEnd + 1 // +1 for '\n' separator
        }
        return blocks.lastIndex
    }

    private fun toDocUnits(blocks: List<Block>): List<DocUnit> {
        val result = ArrayList<DocUnit>()
        blocks.forEachIndexed { index, block ->
            val prefix = prefixForBlock(blocks, index)
            prefix.forEach { ch ->
                result.add(DocUnit(char = ch, styles = emptySet(), isNewline = false, isPrefix = true))
            }
            block.spans.forEach { span ->
                val styleSet = span.styles.toSet()
                span.text.forEach { ch ->
                    result.add(DocUnit(char = ch, styles = styleSet, isNewline = false, isPrefix = false))
                }
            }
            if (index < blocks.lastIndex) {
                val nextBlock = blocks[index + 1]
                result.add(
                    DocUnit(
                        char = '\n',
                        styles = emptySet(),
                        isNewline = true,
                        isPrefix = false,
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
        val currentSpans = ArrayList<TextSpan>()
        var runStyles: Set<InlineStyle>? = null
        val runBuffer = StringBuilder()

        fun flushRun() {
            if (runBuffer.isNotEmpty()) {
                val ordered = canonicalOrder.filter { it in (runStyles ?: emptySet()) }
                currentSpans.add(TextSpan(text = runBuffer.toString(), styles = ordered))
                runBuffer.clear()
            }
            runStyles = null
        }

        fun flushBlock() {
            flushRun()
            val spans = if (currentSpans.isEmpty()) {
                listOf(TextSpan(text = "", styles = emptyList()))
            } else {
                currentSpans.toList()
            }
            blocks.add(Block(id = currentBlockId, type = currentBlockType, spans = spans))
            currentSpans.clear()
        }

        units.forEach { unit ->
            if (unit.isNewline) {
                flushBlock()
                currentBlockId = unit.nextBlockId ?: "blk_${blocks.size + 1}"
                currentBlockType = unit.nextBlockType ?: BlockType.BODY
            } else if (!unit.isPrefix) {
                if (runStyles == null) {
                    runStyles = unit.styles
                    runBuffer.append(unit.char)
                } else if (unit.styles == runStyles) {
                    runBuffer.append(unit.char)
                } else {
                    flushRun()
                    runStyles = unit.styles
                    runBuffer.append(unit.char)
                }
            }
        }
        flushBlock()
        return blocks
    }
}
