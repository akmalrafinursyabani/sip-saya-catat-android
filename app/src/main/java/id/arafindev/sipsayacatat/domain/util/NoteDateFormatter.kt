package id.arafindev.sipsayacatat.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Locale-aware note date formatter:
 * - English (en): "December, 12 2026"
 * - Bahasa Indonesia (id/in): "12 Desember 2026"
 */
object NoteDateFormatter {

    private val indonesianLocale: Locale = Locale.forLanguageTag("id-ID")
    private val englishFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM, d yyyy", Locale.ENGLISH)
    private val indonesianFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", indonesianLocale)

    fun format(isoTimestamp: String, languageTag: String, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val isIndonesian = languageTag.startsWith("in", ignoreCase = true) ||
            languageTag.startsWith("id", ignoreCase = true)
        return format(isoTimestamp = isoTimestamp, isIndonesian = isIndonesian, zoneId = zoneId)
    }

    fun format(isoTimestamp: String, isIndonesian: Boolean, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = parseLocalDate(isoTimestamp, zoneId) ?: return isoTimestamp.take(10)
        val formatter = if (isIndonesian) indonesianFormatter else englishFormatter
        return date.format(formatter)
    }

    private fun parseLocalDate(isoTimestamp: String, zoneId: ZoneId): LocalDate? {
        val trimmed = isoTimestamp.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { Instant.parse(trimmed).atZone(zoneId).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(trimmed.take(10)) }.getOrNull()
    }
}
