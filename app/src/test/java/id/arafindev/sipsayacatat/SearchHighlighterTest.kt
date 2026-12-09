package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.search.SearchHighlighter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHighlighterTest {

    @Test
    fun matchesNote_matchesCaseInsensitivelyInTitleOrBody() {
        assertTrue(SearchHighlighter.matchesNote("Breakfast", "toast and coffee", "break"))
        assertTrue(SearchHighlighter.matchesNote("Breakfast", "such as fried egg", "FRIED"))
        assertFalse(SearchHighlighter.matchesNote("Breakfast", "toast and coffee", "pancake"))
    }

    @Test
    fun buildBodySnippet_deepMatchProducesContextualEllipsisAndExactHighlightRange() {
        val longBody =
            "Sunday morning brunch planning list with friends and family including sourdough bread, " +
                "fresh orange juice, seasonal fruit salad, brewed coffee, and warm sides such as fried egg " +
                "with avocado toast and chili flakes on the side."

        val result = SearchHighlighter.buildBodySnippet(
            fullBodyText = longBody,
            query = "fried",
            maxLength = 60,
            leadingContextChars = 15
        )

        assertTrue("Expected leading ellipsis in '${result.text}'", result.text.startsWith("… "))
        assertTrue("Expected trailing ellipsis in '${result.text}'", result.text.endsWith(" …"))
        assertEquals(1, result.highlightRanges.size)

        val range = result.highlightRanges.first()
        assertEquals("fried", result.text.substring(range.start, range.end))
        assertTrue(result.text.contains("such as fried egg"))
    }

    @Test
    fun buildBodySnippet_nearStartMatchHasNoLeadingEllipsis() {
        val body = "Fried egg and toast for a quick weekday breakfast."
        val result = SearchHighlighter.buildBodySnippet(fullBodyText = body, query = "fried")

        assertFalse(result.text.startsWith("…"))
        assertEquals(1, result.highlightRanges.size)
        val range = result.highlightRanges.first()
        assertEquals("Fried", result.text.substring(range.start, range.end))
    }

    @Test
    fun findMatchRanges_findsAllOccurrences() {
        val ranges = SearchHighlighter.findMatchRanges("Egg salad and fried egg", "egg")
        assertEquals(2, ranges.size)
        assertEquals(0, ranges[0].start)
        assertEquals(3, ranges[0].end)
        assertEquals(20, ranges[1].start)
        assertEquals(23, ranges[1].end)
    }
}
