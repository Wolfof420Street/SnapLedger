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

import kotlin.test.Test
import kotlin.test.assertEquals

class MoneyFormatterTest {
    @Test
    fun when_formatting_kes_usd_zero_negative_and_large_cents_then_formats_accurately() {
        assertEquals("KES 42,850.00", MoneyFormatter.formatCents(4_285_000L, "KES"))
        assertEquals("USD 12.34", MoneyFormatter.formatCents(1_234L, "USD"))
        assertEquals("KES 0.00", MoneyFormatter.formatCents(0L, "KES"))
        assertEquals("-KES 12.50", MoneyFormatter.formatCents(-1_250L, "KES"))
        assertEquals("USD 1,234,567.89", MoneyFormatter.formatCents(123_456_789L, "USD"))
    }

    @Test
    fun when_formatting_amount_input_then_omits_currency_and_separators() {
        assertEquals("42850.00", MoneyFormatter.formatAmountInput(4_285_000L))
        assertEquals("0.05", MoneyFormatter.formatAmountInput(5L))
    }
}
