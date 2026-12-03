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
package com.wolf.snapledger.domain.util

/**
 * Pure integer-arithmetic parser converting user-entered amount strings into positive minor units (`cents`).
 */
object MoneyParser {
    private const val CENTS_PER_UNIT = 100L
    private const val MAX_WHOLE_DIGITS = 12
    private val VALID_AMOUNT_REGEX = Regex("""^\d+(?:,\d{3})*(?:\.\d{1,2})?$|^\d+(?:\.\d{1,2})?$""")

    /**
     * Parses [text] into positive minor units (`cents`), or returns `null` if [text] is blank,
     * zero, negative, malformed, or exceeds [MAX_WHOLE_DIGITS] whole digits.
     */
    fun parseToCents(text: String): Long? {
        val trimmed = text.trim()
        if (!VALID_AMOUNT_REGEX.matches(trimmed)) return null

        val normalized = trimmed.replace(",", "")
        val dotIndex = normalized.indexOf('.')
        val wholePart = if (dotIndex >= 0) normalized.substring(0, dotIndex) else normalized
        val whole = wholePart.takeIf { it.length <= MAX_WHOLE_DIGITS }?.toLongOrNull()
        val frac =
            if (dotIndex >= 0) {
                normalized.substring(dotIndex + 1).padEnd(2, '0').toLongOrNull()
            } else {
                0L
            }
        return if (whole != null && frac != null) {
            (whole * CENTS_PER_UNIT + frac).takeIf { it > 0L }
        } else {
            null
        }
    }
}
