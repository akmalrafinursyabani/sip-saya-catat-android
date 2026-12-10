package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.local.BlocksTypeConverter
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksTypeConverterTest {

    private val converter = BlocksTypeConverter()

    @Test
    fun blocksRoundTrip_preservesHeadingsAndCombinedInlineStyles() {
        val original = listOf(
            Block(
                id = "blk_1",
                type = BlockType.H1,
                spans = listOf(TextSpan("Meeting Agenda"))
            ),
            Block(
                id = "blk_2",
                type = BlockType.BODY,
                spans = listOf(
                    TextSpan("Finalize "),
                    TextSpan("API contract", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE)),
                    TextSpan(" before "),
                    TextSpan("Day 2", listOf(InlineStyle.ITALIC))
                )
            ),
            Block(
                id = "blk_3",
                type = BlockType.BULLET_LIST,
                spans = listOf(TextSpan("Telur 2kg"))
            ),
            Block(
                id = "blk_4",
                type = BlockType.NUMBERED_LIST,
                spans = listOf(TextSpan("Daging sapi 5kg"))
            ),
            Block(
                id = "blk_5",
                type = BlockType.ALPHA_LIST,
                spans = listOf(TextSpan("Bumbu dapur"))
            )
        )

        val json = converter.fromBlocks(original)
        assertTrue(json.contains("\"type\":\"h1\""))
        assertTrue(json.contains("\"type\":\"bullet_list\""))
        assertTrue(json.contains("\"type\":\"numbered_list\""))
        assertTrue(json.contains("\"type\":\"alpha_list\""))
        assertTrue(json.contains("\"styles\":[\"bold\",\"underline\"]"))

        val restored = converter.toBlocks(json)
        assertEquals(original, restored)
    }

    @Test
    fun toBlocks_unknownFutureBlockType_fallsBackGracefullyToBody() {
        val futureJson =
            """[{"id":"blk_future","type":"checklist","spans":[{"text":"Buy coffee","styles":["bold","unknown"]}]}]"""

        val restored = converter.toBlocks(futureJson)
        assertEquals(1, restored.size)
        assertEquals(BlockType.BODY, restored.first().type)
        assertEquals(listOf(InlineStyle.BOLD), restored.first().spans.first().styles)
    }

    @Test
    fun toBlocks_blankOrMalformedJson_returnsEmptyListSafely() {
        assertEquals(emptyList<Block>(), converter.toBlocks(""))
        assertEquals(emptyList<Block>(), converter.toBlocks("{not valid json"))
    }

    @Test
    fun syncStatusRoundTrip_mapsAllStatusesAndDefaultsSafely() {
        SyncStatus.entries.forEach { status ->
            val encoded = converter.fromSyncStatus(status)
            assertEquals(status, converter.toSyncStatus(encoded))
        }
        assertEquals(SyncStatus.LOCAL_ONLY, converter.toSyncStatus("UNKNOWN_STATUS"))
    }
}
