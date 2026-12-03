/*
 * Copyright (c) 2026 Bill Odida
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.wolf.snapledger.domain.parser

import com.wolf.snapledger.domain.model.ParsedReceipt

/**
 * Deterministic, pure-Kotlin parser that extracts merchant, total amount, currency,
 * and raw date text from OCR receipt text or mobile-money confirmation messages.
 */
class ReceiptTextParser {
    /**
     * Parses [rawText] into a [ParsedReceipt] with an associated confidence score.
     */
    fun parse(rawText: String): ParsedReceipt {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ParsedReceipt(confidence = 0f)

        if (isMpesaMessage(trimmed)) {
            return parseMpesaMessage(trimmed)
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val currency = detectCurrency(trimmed)
        val rawDate = extractDateText(trimmed)
        val merchant = extractMerchant(lines)
        val (amountCents, hasExplicitTotal) = extractBestAmount(lines)
        val confidence =
            computeConfidence(
                merchant = merchant,
                amountCents = amountCents,
                currency = currency,
                rawDate = rawDate,
                hasExplicitTotal = hasExplicitTotal,
            )

        return ParsedReceipt(
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            rawDateText = rawDate,
            confidence = confidence,
        )
    }

    private fun isMpesaMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("confirmed.") && (lower.contains("paid to") || lower.contains("sent to"))
    }

    private fun parseMpesaMessage(text: String): ParsedReceipt {
        val amountMatch = MPESA_AMOUNT_REGEX.find(text)
        val amountCents = amountMatch?.groupValues?.getOrNull(1)?.let(::parseAmountToCents)
        val currency = detectCurrency(text) ?: "KES"
        val merchant =
            MPESA_MERCHANT_REGEX
                .find(text)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
        val rawDate =
            MPESA_DATE_REGEX
                .find(text)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?: extractDateText(text)
        val confidence =
            computeConfidence(
                merchant = merchant,
                amountCents = amountCents,
                currency = currency,
                rawDate = rawDate,
                hasExplicitTotal = amountCents != null,
            )
        return ParsedReceipt(
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            rawDateText = rawDate,
            confidence = confidence,
        )
    }

    private fun extractBestAmount(lines: List<String>): Pair<Long?, Boolean> {
        val candidates =
            lines
                .filterNot(::isIgnoredAmountLine)
                .mapNotNull { line ->
                    extractLastAmountOnLine(line)?.let { amount -> totalLinePriority(line) to amount }
                }

        val bestTotal =
            candidates
                .filter { (priority, _) -> priority > 0 }
                .maxByOrNull { (priority, _) -> priority }
                ?.second

        return if (bestTotal != null) {
            bestTotal to true
        } else {
            val fallbackMax = candidates.maxOfOrNull { (_, amount) -> amount }
            fallbackMax to false
        }
    }

    private fun isIgnoredAmountLine(line: String): Boolean = IGNORED_LINE_REGEX.containsMatchIn(line)

    private fun totalLinePriority(line: String): Int {
        val upper = line.uppercase()
        return when {
            upper.contains("GRAND TOTAL") -> PRIORITY_GRAND_TOTAL
            DUE_TOTAL_KEYWORDS.any { upper.contains(it) } -> PRIORITY_DUE_TOTAL
            upper.contains("TOTAL") -> PRIORITY_TOTAL
            else -> 0
        }
    }

    private fun extractLastAmountOnLine(line: String): Long? {
        val matches = AMOUNT_TOKEN_REGEX.findAll(line).toList()
        if (matches.isEmpty()) return null
        return parseAmountToCents(matches.last().value)
    }

    private fun parseAmountToCents(rawToken: String): Long? {
        val cleaned = rawToken.trim()
        val lastSep = maxOf(cleaned.lastIndexOf('.'), cleaned.lastIndexOf(','))
        return when {
            lastSep == -1 -> cleaned.toLongOrNull()?.times(CENTS_PER_UNIT)
            isDecimalSeparator(cleaned, lastSep) -> parseDecimalAmount(cleaned, lastSep)
            else -> cleaned.filter { it.isDigit() }.toLongOrNull()?.times(CENTS_PER_UNIT)
        }
    }

    private fun isDecimalSeparator(
        cleaned: String,
        sepIndex: Int,
    ): Boolean {
        val fractional = cleaned.substring(sepIndex + 1)
        return fractional.length in 1..2 && fractional.all { it.isDigit() }
    }

    private fun parseDecimalAmount(
        cleaned: String,
        sepIndex: Int,
    ): Long? {
        val wholeDigits = cleaned.substring(0, sepIndex).filter { it.isDigit() }
        val whole = if (wholeDigits.isEmpty()) 0L else wholeDigits.toLongOrNull()
        val cents = cleaned.substring(sepIndex + 1).padEnd(2, '0').toLongOrNull()
        return if (whole != null && cents != null) whole * CENTS_PER_UNIT + cents else null
    }

    private fun detectCurrency(text: String): String? =
        CURRENCY_PATTERNS
            .firstOrNull { (regex, _) ->
                regex.containsMatchIn(text)
            }?.second

    private fun extractMerchant(lines: List<String>): String? =
        lines.firstOrNull { line ->
            line.length >= 2 &&
                line.any { it.isLetter() } &&
                !DATE_ONLY_REGEX.matches(line) &&
                !isIgnoredAmountLine(line) &&
                totalLinePriority(line) == 0
        }

    private fun extractDateText(text: String): String? = DATE_SEARCH_REGEX.find(text)?.value

    private fun computeConfidence(
        merchant: String?,
        amountCents: Long?,
        currency: String?,
        rawDate: String?,
        hasExplicitTotal: Boolean,
    ): Float {
        if (amountCents == null && merchant == null) return 0f
        var score = 0f
        if (amountCents != null) score += if (hasExplicitTotal) WEIGHT_EXPLICIT_TOTAL else WEIGHT_FALLBACK_TOTAL
        if (merchant != null) score += WEIGHT_MERCHANT
        if (currency != null) score += WEIGHT_CURRENCY
        if (rawDate != null) score += WEIGHT_DATE
        return score.coerceIn(0f, 1f)
    }

    /** Constants for deterministic receipt parsing. */
    companion object {
        private const val CENTS_PER_UNIT = 100L
        private const val PRIORITY_GRAND_TOTAL = 3
        private const val PRIORITY_DUE_TOTAL = 2
        private const val PRIORITY_TOTAL = 1

        private const val WEIGHT_EXPLICIT_TOTAL = 0.50f
        private const val WEIGHT_FALLBACK_TOTAL = 0.25f
        private const val WEIGHT_MERCHANT = 0.25f
        private const val WEIGHT_CURRENCY = 0.15f
        private const val WEIGHT_DATE = 0.10f

        private val IGNORED_LINE_REGEX =
            Regex(
                """\b(?:SUB(?:TOTAL)?|TAX|VAT|SAVINGS|DISCOUNT|CHANGE|CASH|TENDER)\b""",
                RegexOption.IGNORE_CASE,
            )
        private val DUE_TOTAL_KEYWORDS = listOf("TOTAL DUE", "AMOUNT DUE", "BALANCE DUE")
        private val CURRENCY_PATTERNS =
            listOf(
                Regex("""(?<![A-Za-z])(?:KES|KSH)(?![A-Za-z])""", RegexOption.IGNORE_CASE) to "KES",
                Regex("""\u20AC|\bEUR\b""", RegexOption.IGNORE_CASE) to "EUR",
                Regex("""\u00A3|\bGBP\b""", RegexOption.IGNORE_CASE) to "GBP",
                Regex("""\$|\bUSD\b""", RegexOption.IGNORE_CASE) to "USD",
            )

        private val AMOUNT_TOKEN_REGEX = Regex("""\d[\d.,]*\d|\d+""")
        private val DATE_SEARCH_REGEX =
            Regex(
                """\b(\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/]\d{1,2}[-/]\d{2,4})\b""",
            )
        private val DATE_ONLY_REGEX = Regex("""^\s*(\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/]\d{1,2}[-/]\d{2,4})\s*$""")

        private val MPESA_AMOUNT_REGEX = Regex("""(?:Ksh|KES)\s*([\d.,]+)""", RegexOption.IGNORE_CASE)
        private val MPESA_MERCHANT_REGEX =
            Regex(
                """(?:paid|sent)\s+to\s+(.+?)\s+on\s+\d""",
                RegexOption.IGNORE_CASE,
            )
        private val MPESA_DATE_REGEX =
            Regex(
                """\bon\s+(\d{1,2}[-/]\d{1,2}[-/]\d{2,4})""",
                RegexOption.IGNORE_CASE,
            )
    }
}
