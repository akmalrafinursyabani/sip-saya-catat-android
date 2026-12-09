package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.domain.util.NoteDateFormatter
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteDateFormatterTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun format_englishLocale_formatsAsMonthCommaDayYear() {
        val formatted = NoteDateFormatter.format(
            isoTimestamp = "2026-12-12T10:15:00Z",
            languageTag = "en",
            zoneId = utc
        )
        assertEquals("December, 12 2026", formatted)
    }

    @Test
    fun format_indonesianLocale_formatsAsDayMonthYearInBahasa() {
        val formattedIn = NoteDateFormatter.format(
            isoTimestamp = "2026-12-12T10:15:00Z",
            languageTag = "in",
            zoneId = utc
        )
        val formattedId = NoteDateFormatter.format(
            isoTimestamp = "2026-08-17T08:00:00Z",
            languageTag = "id",
            zoneId = utc
        )
        assertEquals("12 Desember 2026", formattedIn)
        assertEquals("17 Agustus 2026", formattedId)
    }

    @Test
    fun format_invalidTimestamp_fallsBackSafely() {
        assertEquals("not-a-date", NoteDateFormatter.format("not-a-date-extra", "en", utc))
    }
}
