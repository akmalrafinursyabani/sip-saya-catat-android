package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.richtext.DocumentEditor
import id.arafindev.sipsayacatat.ui.editor.BlockSpanMapper
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentEditorTest {

    @Test
    fun applyDocumentDiff_enterSplitsHeadingIntoBodyAndBackspaceMergesBack() {
        var nextId = 2
        val initial = listOf(
            Block(id = "blk_1", type = BlockType.H1, spans = listOf(TextSpan("Meeting Notes")))
        )

        // Press Enter at end and type body line
        val withNewLine = DocumentEditor.applyDocumentDiff(
            blocks = initial,
            newText = "Meeting Notes\nAction items",
            activeTypingStyles = setOf(InlineStyle.BOLD),
            blockIdGenerator = { "blk_${nextId++}" }
        )

        assertEquals(2, withNewLine.size)
        assertEquals(BlockType.H1, withNewLine[0].type)
        assertEquals(listOf(TextSpan("Meeting Notes")), withNewLine[0].spans)
        assertEquals(BlockType.BODY, withNewLine[1].type)
        assertEquals(listOf(TextSpan("Action items", listOf(InlineStyle.BOLD))), withNewLine[1].spans)

        // Backspace removing newline merges styled body into H1 preserving BOLD span
        val merged = DocumentEditor.applyDocumentDiff(
            blocks = withNewLine,
            newText = "Meeting NotesAction items",
            blockIdGenerator = { "blk_${nextId++}" }
        )

        assertEquals(1, merged.size)
        assertEquals(BlockType.H1, merged[0].type)
        assertEquals(
            listOf(
                TextSpan("Meeting Notes"),
                TextSpan("Action items", listOf(InlineStyle.BOLD))
            ),
            merged[0].spans
        )
    }

    @Test
    fun toggleStyleAcrossMultipleLines_stylesBothBlocksCleanly() {
        val blocks = listOf(
            Block(id = "blk_1", type = BlockType.H2, spans = listOf(TextSpan("Hello"))),
            Block(id = "blk_2", type = BlockType.BODY, spans = listOf(TextSpan("World")))
        )
        // Full text is "Hello\nWorld" (indices 0..11). Select "llo\nWo" (2..8)
        val styled = DocumentEditor.toggleStyle(blocks, 2, 8, InlineStyle.ITALIC)

        assertEquals(
            listOf(TextSpan("He"), TextSpan("llo", listOf(InlineStyle.ITALIC))),
            styled[0].spans
        )
        assertEquals(
            listOf(TextSpan("Wo", listOf(InlineStyle.ITALIC)), TextSpan("rld")),
            styled[1].spans
        )
        assertEquals(setOf(InlineStyle.ITALIC), DocumentEditor.activeStylesAt(styled, 2, 8))
    }

    @Test
    fun changeBlockType_updatesOnlyTargetedLineInUnifiedDocument() {
        val blocks = listOf(
            Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("Line 1"))),
            Block(id = "blk_2", type = BlockType.BODY, spans = listOf(TextSpan("Line 2")))
        )
        // Cursor on Line 2 (offset 8)
        val updated = DocumentEditor.changeBlockType(blocks, 8, 8, BlockType.H3)

        assertEquals(BlockType.BODY, updated[0].type)
        assertEquals(BlockType.H3, updated[1].type)
        assertEquals(BlockType.H3, DocumentEditor.activeBlockTypeAt(updated, 8, 8))
    }

    @Test
    fun toDocumentAnnotatedString_combinesBlockTypographyAndInlineStyles() {
        val blocks = listOf(
            Block(id = "blk_1", type = BlockType.H1, spans = listOf(TextSpan("Heading"))),
            Block(
                id = "blk_2",
                type = BlockType.BODY,
                spans = listOf(TextSpan("Bold", listOf(InlineStyle.BOLD)))
            )
        )

        val annotated = BlockSpanMapper.toDocumentAnnotatedString(blocks, SipSayaCatatTypography)
        assertEquals("Heading\nBold", annotated.text)
        assertTrue(annotated.paragraphStyles.size == 2)
        assertTrue(annotated.spanStyles.any { it.start == 0 && it.end == 7 && it.item.fontSize.value == 28f })
        assertTrue(annotated.spanStyles.any { it.start == 8 && it.end == 12 && it.item.fontSize.value == 16f })
    }
}
