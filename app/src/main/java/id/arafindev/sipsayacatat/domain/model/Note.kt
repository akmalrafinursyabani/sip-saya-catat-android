package id.arafindev.sipsayacatat.domain.model

/**
 * Pure Kotlin (KMP-ready) domain models mirroring docs/api-contract.yaml 1:1.
 * Zero Android framework imports so this layer can be extracted to a KMP :shared module later.
 */
enum class BlockType(val apiValue: String) {
    H1("h1"),
    H2("h2"),
    H3("h3"),
    BODY("body");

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
    fun fullPlainText(): String = blocks
        .map { block -> block.spans.joinToString(separator = "") { it.text }.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(separator = " ")

    fun plainTextPreview(maxLength: Int = 140): String {
        val raw = blocks
            .map { block -> block.spans.joinToString(separator = "") { it.text }.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(separator = " • ")
        return if (raw.length <= maxLength) raw else raw.take(maxLength).trimEnd() + "…"
    }

    companion object {
        fun defaultEmptyBlocks(blockId: String = "blk_1"): List<Block> =
            listOf(Block(id = blockId, type = BlockType.BODY, spans = listOf(TextSpan(text = ""))))
    }
}
