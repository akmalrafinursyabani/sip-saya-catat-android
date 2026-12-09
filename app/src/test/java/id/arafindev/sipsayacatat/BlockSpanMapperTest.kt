package id.arafindev.sipsayacatat

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import id.arafindev.sipsayacatat.data.local.BlocksTypeConverter
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.ui.editor.BlockSpanMapper
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockSpanMapperTest {

    @Test
    fun annotatedStringRoundTrip_preservesBoldItalicUnderlineCombinations() {
        val original = listOf(
            TextSpan("Plain "),
            TextSpan("Bold", listOf(InlineStyle.BOLD)),
            TextSpan(" "),
            TextSpan("AllThree", listOf(InlineStyle.BOLD, InlineStyle.ITALIC, InlineStyle.UNDERLINE)),
            TextSpan(" "),
            TextSpan("Italic", listOf(InlineStyle.ITALIC))
        )

        val annotated = BlockSpanMapper.toAnnotatedString(original)
        assertEquals("Plain Bold AllThree Italic", annotated.text)

        val allThreeRange = annotated.spanStyles.first { it.start == 11 && it.end == 19 }
        assertEquals(FontWeight.Bold, allThreeRange.item.fontWeight)
        assertEquals(FontStyle.Italic, allThreeRange.item.fontStyle)
        assertEquals(TextDecoration.Underline, allThreeRange.item.textDecoration)

        val restored = BlockSpanMapper.fromAnnotatedString(annotated)
        assertEquals(original, restored)
    }

    @Test
    fun emptyBlock_roundTripsCleanly() {
        val empty = listOf(TextSpan(""))
        val annotated = BlockSpanMapper.toAnnotatedString(empty)
        assertEquals("", annotated.text)
        assertEquals(empty, BlockSpanMapper.fromAnnotatedString(annotated))
    }

    @Test
    fun fullPipeline_moshiJsonToDomainToAnnotatedStringAndBack() {
        val converter = BlocksTypeConverter()
        val originalBlock = Block(
            id = "blk_1",
            type = BlockType.H3,
            spans = listOf(
                TextSpan("Action: "),
                TextSpan("Ship Sprint 1", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE))
            )
        )

        val json = converter.fromBlocks(listOf(originalBlock))
        val fromJson = converter.toBlocks(json).first()
        val annotated = BlockSpanMapper.toAnnotatedString(fromJson.spans)
        val backToSpans = BlockSpanMapper.fromAnnotatedString(annotated)

        assertEquals(originalBlock.spans, backToSpans)
    }

    @Test
    fun blockTypeToTextStyle_mapsH1ThroughBodyHierarchy() {
        val h1 = BlockSpanMapper.toTextStyle(BlockType.H1, SipSayaCatatTypography)
        val h2 = BlockSpanMapper.toTextStyle(BlockType.H2, SipSayaCatatTypography)
        val h3 = BlockSpanMapper.toTextStyle(BlockType.H3, SipSayaCatatTypography)
        val body = BlockSpanMapper.toTextStyle(BlockType.BODY, SipSayaCatatTypography)

        assertTrue(h1.fontSize.value > h2.fontSize.value)
        assertTrue(h2.fontSize.value > h3.fontSize.value)
        assertTrue(h3.fontSize.value > body.fontSize.value)
    }
}
