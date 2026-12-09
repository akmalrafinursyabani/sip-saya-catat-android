package id.arafindev.sipsayacatat.domain.search

/**
 * Pure Kotlin (KMP-ready) search matcher and contextual snippet builder.
 * When a search match occurs deep in a note body, centers a clean word-boundary snippet
 * around the match (e.g., "… such as fried egg …") with exact highlight ranges.
 */
data class HighlightRange(val start: Int, val end: Int)

data class SnippetResult(val text: String, val highlightRanges: List<HighlightRange> = emptyList())

object SearchHighlighter {

    private val multiWhitespaceRegex = Regex("\\s+")

    fun matchesNote(title: String, fullBodyText: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return title.contains(trimmed, ignoreCase = true) ||
            fullBodyText.contains(trimmed, ignoreCase = true)
    }

    fun findMatchRanges(text: String, query: String): List<HighlightRange> {
        val needle = query.trim()
        if (needle.isEmpty() || text.isEmpty()) return emptyList()

        val ranges = mutableListOf<HighlightRange>()
        var searchFrom = 0
        while (searchFrom < text.length) {
            val found = text.indexOf(needle, startIndex = searchFrom, ignoreCase = true)
            if (found < 0) break
            ranges.add(HighlightRange(start = found, end = found + needle.length))
            searchFrom = found + needle.length
        }
        return ranges
    }

    fun buildBodySnippet(
        fullBodyText: String,
        query: String,
        maxLength: Int = 120,
        leadingContextChars: Int = 28
    ): SnippetResult {
        val collapsed = fullBodyText.replace(multiWhitespaceRegex, " ").trim()
        if (collapsed.isEmpty()) return SnippetResult(text = "")

        val needle = query.trim()
        if (needle.isEmpty()) {
            val preview = truncateTail(collapsed, maxLength)
            return SnippetResult(text = preview, highlightRanges = emptyList())
        }

        val firstMatch = collapsed.indexOf(needle, ignoreCase = true)
        if (firstMatch < 0) {
            return SnippetResult(text = truncateTail(collapsed, maxLength), highlightRanges = emptyList())
        }

        val matchEnd = firstMatch + needle.length
        val fitsFromStart = matchEnd <= maxLength - 8
        if (fitsFromStart) {
            val snippet = truncateTail(collapsed, maxLength)
            return SnippetResult(text = snippet, highlightRanges = findMatchRanges(snippet, needle))
        }

        // Match is deep in the body: build a centered word-boundary window with leading & trailing ellipses.
        val rawStart = (firstMatch - leadingContextChars).coerceAtLeast(0)
        val windowStart = snapStartToWordBoundary(collapsed, rawStart, firstMatch)
        val rawEnd = (windowStart + maxLength).coerceAtMost(collapsed.length)
        val windowEnd = snapEndToWordBoundary(collapsed, rawEnd, matchEnd)

        val prefix = if (windowStart > 0) "… " else ""
        val suffix = if (windowEnd < collapsed.length) " …" else ""
        val core = collapsed.substring(windowStart, windowEnd).trim()
        val finalSnippet = "$prefix$core$suffix"

        return SnippetResult(
            text = finalSnippet,
            highlightRanges = findMatchRanges(finalSnippet, needle)
        )
    }

    private fun truncateTail(text: String, maxLength: Int): String {
        if (text.length <= maxLength) return text
        val cut = text.lastIndexOf(' ', startIndex = maxLength)
        val endIndex = if (cut > maxLength / 2) cut else maxLength
        return text.substring(0, endIndex).trimEnd() + "…"
    }

    private fun snapStartToWordBoundary(text: String, rawStart: Int, matchStart: Int): Int {
        if (rawStart == 0) return 0
        if (text[rawStart - 1] == ' ') return rawStart
        val nextSpace = text.indexOf(' ', startIndex = rawStart)
        return if (nextSpace in (rawStart + 1) until matchStart) nextSpace + 1 else rawStart
    }

    private fun snapEndToWordBoundary(text: String, rawEnd: Int, matchEnd: Int): Int {
        if (rawEnd >= text.length) return text.length
        if (text[rawEnd] == ' ') return rawEnd
        val prevSpace = text.lastIndexOf(' ', startIndex = rawEnd)
        return if (prevSpace >= matchEnd) prevSpace else rawEnd
    }
}
