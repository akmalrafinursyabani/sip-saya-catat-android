package id.arafindev.sipsayacatat.domain.model

/**
 * Pure Kotlin (KMP-ready) domain models mirroring docs/api-contract.yaml 1:1.
 * Zero Android framework imports so this layer can be extracted to a KMP :shared module later.
 */
enum class BlockType(val apiValue: String) {
    H1("h1"),
    H2("h2"),
    H3("h3"),
    BODY("body"),
    BULLET_LIST("bullet_list"),
    NUMBERED_LIST("numbered_list"),
    ALPHA_LIST("alpha_list");

    val isList: Boolean
        get() = this == BULLET_LIST || this == NUMBERED_LIST || this == ALPHA_LIST

    companion object {
        fun fromApiValue(value: String): BlockType = entries.firstOrNull { it.apiValue == value } ?: BODY
    }
}

enum class InlineStyle(val apiValue: String) {
    BOLD("bold"),
    ITALIC("italic"),
    UNDERLINE("underline");

    companion object {
        fun fromApiValueOrNull(value: String): InlineStyle? = entries.firstOrNull { it.apiValue == value }
    }
}

data class TextSpan(val text: String, val styles: List<InlineStyle> = emptyList())

data class Block(
    val id: String,
    val type: BlockType = BlockType.BODY,
    val spans: List<TextSpan> = listOf(TextSpan(text = ""))
)

data class Note(
    val id: String,
    val title: String,
    val blocks: List<Block>,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
) {
    fun fullPlainText(): String {
        var numberedIndex = 0
        var alphaIndex = 0
        return blocks
            .mapNotNull { block ->
                val text = block.spans.joinToString(separator = "") { it.text }.trim()
                if (block.type == BlockType.NUMBERED_LIST) {
                    numberedIndex++
                } else {
                    numberedIndex = 0
                }
                if (block.type == BlockType.ALPHA_LIST) {
                    alphaIndex++
                } else {
                    alphaIndex = 0
                }
                if (text.isEmpty()) {
                    null
                } else {
                    when (block.type) {
                        BlockType.BULLET_LIST -> "• $text"
                        BlockType.NUMBERED_LIST -> "$numberedIndex. $text"
                        BlockType.ALPHA_LIST -> "${toAlphaLabel(alphaIndex)}. $text"
                        else -> text
                    }
                }
            }
            .joinToString(separator = " ")
    }

    fun plainTextPreview(maxLength: Int = 140): String {
        val raw = fullPlainText()
        return if (raw.length <= maxLength) raw else raw.take(maxLength).trimEnd() + "…"
    }

    companion object {
        fun defaultEmptyBlocks(blockId: String = "blk_1"): List<Block> =
            listOf(Block(id = blockId, type = BlockType.BODY, spans = listOf(TextSpan(text = ""))))

        /** Converts 1-based index to spreadsheet-style lowercase letters: 1->a, 2->b, 26->z, 27->aa. */
        fun toAlphaLabel(oneBasedIndex: Int): String {
            var n = oneBasedIndex.coerceAtLeast(1)
            val sb = StringBuilder()
            while (n > 0) {
                n--
                sb.append(('a' + (n % 26)))
                n /= 26
            }
            return sb.reverse().toString()
        }
    }
}
