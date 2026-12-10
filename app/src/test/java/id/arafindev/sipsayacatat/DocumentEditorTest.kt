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
    fun typingDashSpace_convertsToIndentedBulletContinuesOnEnterAndExitsCleanly() {
        var nextId = 2
        val initial = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("-"))))

        // User types space after "-" -> "- " becomes indented BULLET_LIST ("  •  ")
        val converted = DocumentEditor.applyDocumentEdit(
            blocks = initial,
            newText = "- ",
            selectionStart = 2,
            selectionEnd = 2,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(BlockType.BULLET_LIST, converted.blocks.first().type)
        assertEquals("  •  ", DocumentEditor.plainText(converted.blocks))
        assertEquals(5, converted.selectionStart)
        assertTrue(converted.didAdjustSelection)

        // User types "Telur 2kg" after "  •  " -> stored cleanly without prefix
        val typed = DocumentEditor.applyDocumentEdit(
            blocks = converted.blocks,
            newText = "  •  Telur 2kg",
            selectionStart = 14,
            selectionEnd = 14,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(listOf(TextSpan("Telur 2kg")), typed.blocks.first().spans)

        // Press Enter -> automatically creates second bullet line with cursor after "  •  "
        val nextLine = DocumentEditor.applyDocumentEdit(
            blocks = typed.blocks,
            newText = "  •  Telur 2kg\n",
            selectionStart = 15,
            selectionEnd = 15,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(2, nextLine.blocks.size)
        assertEquals(BlockType.BULLET_LIST, nextLine.blocks[1].type)
        assertEquals("  •  Telur 2kg\n  •  ", DocumentEditor.plainText(nextLine.blocks))
        assertEquals(20, nextLine.selectionStart)

        // Press Enter again on empty bullet -> exits bullet list cleanly back to BODY
        val exited = DocumentEditor.applyDocumentEdit(
            blocks = nextLine.blocks,
            newText = "  •  Telur 2kg\n  •  \n",
            selectionStart = 21,
            selectionEnd = 21,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(2, exited.blocks.size)
        assertEquals(BlockType.BODY, exited.blocks[1].type)
        assertEquals("  •  Telur 2kg\n", DocumentEditor.plainText(exited.blocks))
        assertEquals(15, exited.selectionStart)
    }

    @Test
    fun typingOneDotSpace_convertsToNumberedListAutoIncrementsAndExitsOnBackspace() {
        var nextId = 2
        val initial = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("1."))))

        // User types space after "1." -> "1. " becomes indented NUMBERED_LIST ("  1. ")
        val converted = DocumentEditor.applyDocumentEdit(
            blocks = initial,
            newText = "1. ",
            selectionStart = 3,
            selectionEnd = 3,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(BlockType.NUMBERED_LIST, converted.blocks.first().type)
        assertEquals("  1. ", DocumentEditor.plainText(converted.blocks))
        assertEquals(5, converted.selectionStart)

        // Type "Indomaret" and press Enter -> auto-numbers "  2. "
        val typed = DocumentEditor.applyDocumentEdit(
            blocks = converted.blocks,
            newText = "  1. Indomaret",
            selectionStart = 14,
            selectionEnd = 14,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        val secondItem = DocumentEditor.applyDocumentEdit(
            blocks = typed.blocks,
            newText = "  1. Indomaret\n",
            selectionStart = 15,
            selectionEnd = 15,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(2, secondItem.blocks.size)
        assertEquals(BlockType.NUMBERED_LIST, secondItem.blocks[1].type)
        assertEquals("  1. Indomaret\n  2. ", DocumentEditor.plainText(secondItem.blocks))
        assertEquals(20, secondItem.selectionStart)

        // Backspace into "  2. " prefix -> exits numbered list back to BODY
        val backspaced = DocumentEditor.applyDocumentEdit(
            blocks = secondItem.blocks,
            newText = "  1. Indomaret\n  2.",
            selectionStart = 19,
            selectionEnd = 19,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(BlockType.BODY, backspaced.blocks[1].type)
        assertEquals("  1. Indomaret\n", DocumentEditor.plainText(backspaced.blocks))
        assertEquals(15, backspaced.selectionStart)
    }

    @Test
    fun typingADotSpace_convertsToAlphaListIncrementsABAndTogglesFromToolbar() {
        var nextId = 2
        val initial = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("a."))))

        // Type space after "a." -> converts to indented ALPHA_LIST ("  a. ")
        val converted = DocumentEditor.applyDocumentEdit(
            blocks = initial,
            newText = "a. ",
            selectionStart = 3,
            selectionEnd = 3,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(BlockType.ALPHA_LIST, converted.blocks.first().type)
        assertEquals("  a. ", DocumentEditor.plainText(converted.blocks))
        assertEquals(5, converted.selectionStart)

        // Type "Apel" and press Enter -> auto-letters "  b. "
        val typed = DocumentEditor.applyDocumentEdit(
            blocks = converted.blocks,
            newText = "  a. Apel",
            selectionStart = 9,
            selectionEnd = 9,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        val secondItem = DocumentEditor.applyDocumentEdit(
            blocks = typed.blocks,
            newText = "  a. Apel\n",
            selectionStart = 10,
            selectionEnd = 10,
            blockIdGenerator = { "blk_${nextId++}" }
        )
        assertEquals(2, secondItem.blocks.size)
        assertEquals(BlockType.ALPHA_LIST, secondItem.blocks[1].type)
        assertEquals("  a. Apel\n  b. ", DocumentEditor.plainText(secondItem.blocks))
        assertEquals(15, secondItem.selectionStart)

        // Tapping active ALPHA_LIST button in toolbar toggles that line back to BODY
        val toggledOff = DocumentEditor.toggleOrSetBlockTypeWithSelection(
            blocks = secondItem.blocks,
            selectionStart = 15,
            selectionEnd = 15,
            targetType = BlockType.ALPHA_LIST
        )
        assertEquals(BlockType.BODY, toggledOff.blocks[1].type)
        assertEquals("  a. Apel\n", DocumentEditor.plainText(toggledOff.blocks))
    }

    @Test
    fun toggleStyleAcrossMultipleLines_stylesBothBlocksCleanly() {
        val blocks = listOf(
            Block(id = "blk_1", type = BlockType.H2, spans = listOf(TextSpan("Hello"))),
            Block(id = "blk_2", type = BlockType.BODY, spans = listOf(TextSpan("World")))
        )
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
        val updated = DocumentEditor.changeBlockType(blocks, 8, 8, BlockType.H3)

        assertEquals(BlockType.BODY, updated[0].type)
        assertEquals(BlockType.H3, updated[1].type)
        assertEquals(BlockType.H3, DocumentEditor.activeBlockTypeAt(updated, 8, 8))
    }

    @Test
    fun toDocumentAnnotatedString_usesNoParagraphStylesAndRendersListPrefixesCleanly() {
        val blocks = listOf(
            Block(id = "blk_1", type = BlockType.H1, spans = listOf(TextSpan("Heading"))),
            Block(id = "blk_2", type = BlockType.BULLET_LIST, spans = listOf(TextSpan("Telur"))),
            Block(id = "blk_3", type = BlockType.NUMBERED_LIST, spans = listOf(TextSpan("Daging")))
        )

        val annotated = BlockSpanMapper.toDocumentAnnotatedString(blocks, SipSayaCatatTypography)
        assertEquals("Heading\n  •  Telur\n  1. Daging", annotated.text)
        // Zero ParagraphStyle ranges prevents Compose double-newline gaps and reopen cursor offsets
        assertTrue(annotated.paragraphStyles.isEmpty())
        assertTrue(annotated.spanStyles.any { it.start == 0 && it.end == 7 && it.item.fontSize.value == 28f })
    }
}
