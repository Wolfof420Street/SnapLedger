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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReceiptTextParserTest {
    private val parser = ReceiptTextParser()

    @Test
    fun when_us_usd_receipt_with_subtotal_and_tax_then_extracts_total_and_usd() {
        // Given
        val text =
            """
            ACME COFFEE ROASTERS
            Date: 2026-11-18
            Latte           $4.50
            SUBTOTAL        $4.50
            TAX             $0.40
            TOTAL           $4.90
            CASH            $10.00
            CHANGE          $5.10
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("ACME COFFEE ROASTERS", result.merchant)
        assertEquals(490L, result.amountCents)
        assertEquals("USD", result.currency)
        assertEquals("2026-11-18", result.rawDateText)
        assertTrue(result.confidence >= 0.8f)
    }

    @Test
    fun when_kes_ksh_receipt_then_extracts_kes_currency_and_amount() {
        // Given
        val text =
            """
            NAIVAS SUPERMARKET
            18/11/2026
            TOTAL KSh 2,450.50
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("NAIVAS SUPERMARKET", result.merchant)
        assertEquals(245050L, result.amountCents)
        assertEquals("KES", result.currency)
        assertEquals("18/11/2026", result.rawDateText)
    }

    @Test
    fun when_eur_receipt_with_comma_decimal_then_parses_1234_56() {
        // Given
        val text =
            """
            EURO RAILWAYS
            2026-10-05
            TOTAL EUR 1.234,56
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("EURO RAILWAYS", result.merchant)
        assertEquals(123456L, result.amountCents)
        assertEquals("EUR", result.currency)
    }

    @Test
    fun when_gbp_receipt_then_extracts_gbp_currency_and_amount() {
        // Given
        val text =
            """
            LONDON BOOKSHOP
            01/11/2026
            AMOUNT DUE £48.99
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("LONDON BOOKSHOP", result.merchant)
        assertEquals(4899L, result.amountCents)
        assertEquals("GBP", result.currency)
    }

    @Test
    fun when_amount_has_thousands_comma_only_then_parses_123400_cents() {
        // Given
        val text =
            """
            HARDWARE DEPOT
            TOTAL USD 1,234
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals(123400L, result.amountCents)
        assertEquals("USD", result.currency)
    }

    @Test
    fun when_large_total_with_separators_then_parses_accurately() {
        // Given
        val text =
            """
            CLOUD HOSTING CORP
            TOTAL DUE $12,345.67
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals(1234567L, result.amountCents)
        assertEquals("USD", result.currency)
    }

    @Test
    fun when_noisy_whitespace_and_missing_date_then_extracts_merchant_and_total() {
        // Given
        val text =
            """
            
            CITY TAXI CO   
            
            TOTAL    $19.50   
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("CITY TAXI CO", result.merchant)
        assertEquals(1950L, result.amountCents)
        assertNull(result.rawDateText)
    }

    @Test
    fun when_garbage_or_empty_input_then_returns_low_confidence() {
        // Given
        val emptyResult = parser.parse("   \n  ")
        val symbolsResult = parser.parse("--- === ### 12345 ---")

        // Then
        assertEquals(0f, emptyResult.confidence)
        assertNull(emptyResult.amountCents)
        assertTrue(symbolsResult.confidence <= 0.3f)
    }

    @Test
    fun when_grand_total_and_total_both_present_then_grand_total_wins() {
        // Given
        val text =
            """
            HOTEL METRO
            TOTAL $80.00
            GRAND TOTAL $95.50
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals(9550L, result.amountCents)
    }

    @Test
    fun when_mpesa_confirmation_message_then_extracts_merchant_amount_and_date() {
        // Given
        val sms =
            "UA90XYZ123 Confirmed. Ksh500.00 paid to JAVA HOUSE on 3/12/26 at 10:15 AM. New balance is Ksh1,200.00."

        // When
        val result = parser.parse(sms)

        // Then
        assertEquals("JAVA HOUSE", result.merchant)
        assertEquals(50000L, result.amountCents)
        assertEquals("KES", result.currency)
        assertEquals("3/12/26", result.rawDateText)
        assertTrue(result.confidence >= 0.8f)
    }

    @Test
    fun when_no_total_keyword_present_then_falls_back_to_largest_amount_with_reduced_confidence() {
        // Given
        val text =
            """
            CORNER BAKERY
            Croissant $3.25
            Coffee $4.75
            """.trimIndent()

        // When
        val result = parser.parse(text)

        // Then
        assertEquals("CORNER BAKERY", result.merchant)
        assertEquals(475L, result.amountCents)
        assertTrue(result.confidence < 0.75f)
    }
}
