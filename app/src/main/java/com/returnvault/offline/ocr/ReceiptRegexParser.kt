package com.returnvault.offline.ocr

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedReceiptFields(
    val retailerName: String? = null,
    val purchaseDate: LocalDate? = null,
    val totalAmountCents: Long? = null,
    val orderNumber: String? = null
)

/**
 * Lightweight, 100% offline regex parser for US retail receipts (Amazon, Costco, Target, Best Buy, Walmart).
 */
object ReceiptRegexParser {

    private val knownRetailers = listOf(
        "Best Buy" to listOf("best buy", "bestbuy", "geek squad"),
        "Target" to listOf("target", "super target"),
        "Costco" to listOf("costco"),
        "Amazon" to listOf("amazon", "amzn", "whole foods"),
        "Walmart" to listOf("walmart", "wal-mart")
    )

    private val totalRegex = Regex(
        """(?:grand\s*total|order\s*total|total\s*due|total)\s*[:$]?\s*\$?\s*(\d{1,5}(?:,\d{3})*\.\d{2})""",
        RegexOption.IGNORE_CASE
    )
    private val currencyFallbackRegex = Regex("""\$\s*(\d{1,5}(?:,\d{3})*\.\d{2})""")

    private val orderRegex = Regex(
        """(?:order|receipt|inv(?:oice)?|trans(?:action)?|ref)\s*(?:#|no\.?|number|id)?\s*[:\-]?\s*([A-Z0-9][A-Z0-9\-]{5,22})""",
        RegexOption.IGNORE_CASE
    )

    private val slashDateRegex = Regex("""\b(\d{1,2})/(\d{1,2})/(\d{2,4})\b""")
    private val isoDateRegex = Regex("""\b(20\d{2})-(\d{1,2})-(\d{1,2})\b""")
    private val monthNameDateRegex = Regex(
        """\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+(\d{1,2}),?\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String): ParsedReceiptFields {
        if (rawText.isBlank()) return ParsedReceiptFields()
        val lower = rawText.lowercase(Locale.US)

        val retailer = knownRetailers.firstOrNull { (_, keywords) ->
            keywords.any { lower.contains(it) }
        }?.first

        val totalCents = parseTotalCents(rawText)
        val orderNumber = orderRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()
        val purchaseDate = parseDate(rawText)

        return ParsedReceiptFields(
            retailerName = retailer,
            purchaseDate = purchaseDate,
            totalAmountCents = totalCents,
            orderNumber = orderNumber
        )
    }

    private fun parseTotalCents(text: String): Long? {
        val primary = totalRegex.findAll(text).lastOrNull()?.groupValues?.getOrNull(1)
        val candidate = primary ?: currencyFallbackRegex.findAll(text)
            .mapNotNull { it.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() }
            .maxOrNull()
            ?.let { String.format(Locale.US, "%.2f", it) }

        return candidate?.replace(",", "")?.toDoubleOrNull()?.let { Math.round(it * 100.0) }
    }

    private fun parseDate(text: String): LocalDate? {
        isoDateRegex.find(text)?.let { match ->
            val (y, m, d) = match.destructured
            return runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull()
        }

        slashDateRegex.find(text)?.let { match ->
            val (m, d, yRaw) = match.destructured
            val year = if (yRaw.length == 2) 2000 + yRaw.toInt() else yRaw.toInt()
            if (year in 2020..2035) {
                return runCatching { LocalDate.of(year, m.toInt(), d.toInt()) }.getOrNull()
            }
        }

        monthNameDateRegex.find(text)?.let { match ->
            val monthStr = match.groupValues[1].take(3)
                .replaceFirstChar { it.uppercaseChar() }
            val day = match.groupValues[2].toInt()
            val year = match.groupValues[3].toInt()
            val fmt = DateTimeFormatter.ofPattern("MMM d yyyy", Locale.US)
            return runCatching { LocalDate.parse("$monthStr $day $year", fmt) }.getOrNull()
        }

        return null
    }
}
