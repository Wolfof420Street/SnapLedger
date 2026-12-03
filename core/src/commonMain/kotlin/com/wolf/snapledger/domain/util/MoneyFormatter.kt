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

import kotlin.math.abs

/**
 * Pure integer-arithmetic formatter for 2-decimal currency minor units (`cents`).
 */
object MoneyFormatter {
    private const val CENTS_PER_UNIT = 100L
    private const val GROUP_SIZE = 3

    /**
     * Formats [cents] with [currency] and thousands separators (e.g., `"KES 42,850.00"`).
     * Negative values are prefixed with `"-"` before the currency code.
     */
    fun formatCents(
        cents: Long,
        currency: String,
    ): String {
        val sign = if (cents < 0L) "-" else ""
        val absCents = abs(cents)
        val whole = absCents / CENTS_PER_UNIT
        val frac = (absCents % CENTS_PER_UNIT).toString().padStart(2, '0')
        val groupedWhole = insertThousandsSeparators(whole.toString())
        return "$sign$currency $groupedWhole.$frac"
    }

    /**
     * Formats [cents] without currency code or thousands separators for editable input fields
     * (e.g., `"42850.00"`).
     */
    fun formatAmountInput(cents: Long): String {
        val sign = if (cents < 0L) "-" else ""
        val absCents = abs(cents)
        val whole = absCents / CENTS_PER_UNIT
        val frac = (absCents % CENTS_PER_UNIT).toString().padStart(2, '0')
        return "$sign$whole.$frac"
    }

    private fun insertThousandsSeparators(digits: String): String {
        if (digits.length <= GROUP_SIZE) return digits
        val sb = StringBuilder(digits.length + digits.length / GROUP_SIZE)
        var remaining = digits.length
        for (ch in digits) {
            sb.append(ch)
            remaining--
            if (remaining > 0 && remaining % GROUP_SIZE == 0) {
                sb.append(',')
            }
        }
        return sb.toString()
    }
}
