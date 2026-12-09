package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.richtext.SpanStyleEditor
import org.junit.Assert.assertEquals
import org.junit.Test

class SpanStyleEditorTest {

    @Test
    fun normalize_mergesAdjacentIdenticalSpansAndStripsEmptyRuns() {
        val messy = listOf(
            TextSpan("", listOf(InlineStyle.BOLD)),
            TextSpan("Hello ", listOf(InlineStyle.ITALIC, InlineStyle.BOLD)),
            TextSpan("World", listOf(InlineStyle.BOLD, InlineStyle.ITALIC)),
            TextSpan("", emptyList())
        )

        val normalized = SpanStyleEditor.normalize(messy)
        assertEquals(
            listOf(TextSpan("Hello World", listOf(InlineStyle.BOLD, InlineStyle.ITALIC))),
            normalized
        )
    }

    @Test
    fun normalize_emptyInput_maintainsSingleEmptySpanInvariant() {
        assertEquals(listOf(TextSpan("", emptyList())), SpanStyleEditor.normalize(emptyList()))
        assertEquals(
            listOf(TextSpan("", emptyList())),
            SpanStyleEditor.normalize(listOf(TextSpan("", listOf(InlineStyle.BOLD))))
        )
    }

    @Test
    fun toggleStyle_appliesCombinesAndRemovesStylesAcrossSelection() {
        val initial = listOf(TextSpan("Finalize API contract"))

        // Apply BOLD to "API" (indices 9..12)
        val withBold = SpanStyleEditor.toggleStyle(initial, 9, 12, InlineStyle.BOLD)
        assertEquals(
            listOf(
                TextSpan("Finalize "),
                TextSpan("API", listOf(InlineStyle.BOLD)),
                TextSpan(" contract")
            ),
            withBold
        )

        // Apply UNDERLINE across "API contract" (9..21) -> "API" gets BOLD+UNDERLINE, " contract" gets UNDERLINE
        val withUnderline = SpanStyleEditor.toggleStyle(withBold, 9, 21, InlineStyle.UNDERLINE)
        assertEquals(
            listOf(
                TextSpan("Finalize "),
                TextSpan("API", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE)),
                TextSpan(" contract", listOf(InlineStyle.UNDERLINE))
            ),
            withUnderline
        )

        // Toggle BOLD across partially-bold range (9..21) -> extends BOLD to entire selection
        val allBoldAndUnderline = SpanStyleEditor.toggleStyle(withUnderline, 9, 21, InlineStyle.BOLD)
        assertEquals(
            listOf(
                TextSpan("Finalize "),
                TextSpan("API contract", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE))
            ),
            allBoldAndUnderline
        )

        // Toggle BOLD again on fully-bold range -> removes BOLD cleanly, keeping UNDERLINE
        val removedBold = SpanStyleEditor.toggleStyle(allBoldAndUnderline, 21, 9, InlineStyle.BOLD)
        assertEquals(
            listOf(
                TextSpan("Finalize "),
                TextSpan("API contract", listOf(InlineStyle.UNDERLINE))
            ),
            removedBold
        )
    }

    @Test
    fun activeStylesAt_detectsCursorAndFullSelectionCoverage() {
        val spans = listOf(
            TextSpan("Hello "),
            TextSpan("BoldItalic", listOf(InlineStyle.BOLD, InlineStyle.ITALIC)),
            TextSpan(" end")
        )

        // Cursor right after "BoldItalic" (index 16)
        assertEquals(
            setOf(InlineStyle.BOLD, InlineStyle.ITALIC),
            SpanStyleEditor.activeStylesAt(spans, 16, 16)
        )

        // Selection fully inside "BoldItalic" (6..16)
        assertEquals(
            setOf(InlineStyle.BOLD, InlineStyle.ITALIC),
            SpanStyleEditor.activeStylesAt(spans, 6, 16)
        )

        // Selection spanning plain + styled ("o Bold", 4..10) -> no style covers full selection
        assertEquals(
            emptySet<InlineStyle>(),
            SpanStyleEditor.activeStylesAt(spans, 4, 10)
        )
    }

    @Test
    fun applyTextDiff_preservesExistingStylesAndAppliesTypingStylesToNewText() {
        val spans = listOf(
            TextSpan("Hello "),
            TextSpan("World", listOf(InlineStyle.BOLD))
        )

        // Insert "Calm " at index 6 with ITALIC active
        val inserted = SpanStyleEditor.applyTextDiff(
            spans = spans,
            newText = "Hello Calm World",
            activeTypingStyles = setOf(InlineStyle.ITALIC)
        )
        assertEquals(
            listOf(
                TextSpan("Hello "),
                TextSpan("Calm ", listOf(InlineStyle.ITALIC)),
                TextSpan("World", listOf(InlineStyle.BOLD))
            ),
            inserted
        )

        // Delete "Calm " -> original spans restored cleanly
        val deleted = SpanStyleEditor.applyTextDiff(
            spans = inserted,
            newText = "Hello World"
        )
        assertEquals(spans, deleted)
    }

    @Test
    fun changeSplitAndMergeBlocks_preservesSpansAndHeadingFlow() {
        val heading = Block(
            id = "blk_1",
            type = BlockType.H1,
            spans = listOf(
                TextSpan("Kickoff "),
                TextSpan("Agenda", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE))
            )
        )

        val h2 = SpanStyleEditor.changeBlockType(heading, BlockType.H2)
        assertEquals(BlockType.H2, h2.type)

        val (first, second) = SpanStyleEditor.splitBlockAt(h2, cursorIndex = 8, newBlockId = "blk_2")
        assertEquals(BlockType.H2, first.type)
        assertEquals(listOf(TextSpan("Kickoff ")), first.spans)
        assertEquals(BlockType.BODY, second.type)
        assertEquals(listOf(TextSpan("Agenda", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE))), second.spans)

        val merged = SpanStyleEditor.mergeBlocks(first, second)
        assertEquals(h2, merged)
    }
}
