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
import kotlin.test.assertNull

class MoneyParserTest {
    @Test
    fun when_parsing_valid_amounts_then_returns_expected_cents() {
        assertEquals(4_285_000L, MoneyParser.parseToCents("42850"))
        assertEquals(4_285_050L, MoneyParser.parseToCents("42850.5"))
        assertEquals(4_285_050L, MoneyParser.parseToCents("42,850.50"))
        assertEquals(50L, MoneyParser.parseToCents("0.50"))
    }

    @Test
    fun when_parsing_blank_zero_negative_garbage_or_too_long_then_returns_null() {
        assertNull(MoneyParser.parseToCents(""))
        assertNull(MoneyParser.parseToCents("   "))
        assertNull(MoneyParser.parseToCents("0"))
        assertNull(MoneyParser.parseToCents("0.00"))
        assertNull(MoneyParser.parseToCents("-10.00"))
        assertNull(MoneyParser.parseToCents("abc"))
        assertNull(MoneyParser.parseToCents("12.345"))
        assertNull(MoneyParser.parseToCents("9999999999999"))
    }
}
