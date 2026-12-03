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
package com.wolf.snapledger.domain.ai

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.ParsedReceipt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReceiptOutputValidatorTest {
    @Test
    fun when_is_receipt_is_false_then_returns_not_a_receipt() {
        val json = """{"isReceipt":false,"rejectionReason":"Selfie"}"""
        val result = ReceiptOutputValidator.validate(json, "Gemini", isImageInput = true)
        assertIs<ExtractionFailure.NotAReceipt>(result.exceptionOrNull())
    }

    @Test
    fun when_json_or_fields_are_invalid_then_returns_validation_failed() {
        assertIs<ExtractionFailure.ValidationFailed>(
            ReceiptOutputValidator.validate("not-json", "Gemini", isImageInput = false).exceptionOrNull(),
        )
        assertIs<ExtractionFailure.ValidationFailed>(
            ReceiptOutputValidator
                .validate(
                    """{"isReceipt":true,"merchant":"Cafe","amountCents":0,"currency":"KES"}""",
                    "Gemini",
                    isImageInput = false,
                ).exceptionOrNull(),
        )
        assertIs<ExtractionFailure.ValidationFailed>(
            ReceiptOutputValidator
                .validate(
                    """{"isReceipt":true,"merchant":"Cafe","amountCents":100,"currency":"EURO"}""",
                    "Gemini",
                    isImageInput = false,
                ).exceptionOrNull(),
        )
        assertIs<ExtractionFailure.ValidationFailed>(
            ReceiptOutputValidator
                .validate(
                    """{"isReceipt":true,"merchant":"  ","amountCents":100,"currency":"KES"}""",
                    "Gemini",
                    isImageInput = false,
                ).exceptionOrNull(),
        )
    }

    @Test
    fun when_merchant_has_formula_prefix_or_control_chars_then_sanitizes_and_clamps_confidence() {
        val longName = "=+\u0007" + "A".repeat(150)
        val json =
            """{"isReceipt":true,"merchant":"$longName","amountCents":500,"currency":"usd",""" +
                """"category":"MEALS","confidence":1.7}"""
        val result = ReceiptOutputValidator.validate(json, "Gemini", isImageInput = false).getOrThrow()

        assertEquals("A".repeat(ReceiptOutputValidator.MAX_MERCHANT_LENGTH), result.parsedReceipt.merchant)
        assertEquals("USD", result.parsedReceipt.currency)
        assertEquals(ExpenseCategory.MEALS, result.category)
        assertEquals(1.0f, result.parsedReceipt.confidence)
        assertFalse(result.needsAmountReview)
    }

    @Test
    fun when_image_input_then_needs_amount_review_is_true() {
        val json =
            """{"isReceipt":true,"merchant":"Java House","amountCents":145000,"currency":"KES","confidence":0.95}"""
        val result = ReceiptOutputValidator.validate(json, "Gemini", isImageInput = true).getOrThrow()
        assertTrue(result.needsAmountReview)
        assertEquals("Gemini", result.sourceLabel)
    }

    @Test
    fun when_text_amount_mismatches_offline_fallback_then_caps_confidence_and_flags_review() {
        val json =
            """{"isReceipt":true,"merchant":"Java House","amountCents":150000,"currency":"KES","confidence":0.95}"""
        val fallback =
            ParsedReceipt(
                merchant = "Java House",
                amountCents = 145000L,
                currency = "KES",
                confidence = 0.8f,
            )

        val result =
            ReceiptOutputValidator
                .validate(
                    rawJsonText = json,
                    sourceLabel = "Gemini",
                    isImageInput = false,
                    offlineFallback = fallback,
                ).getOrThrow()
        assertTrue(result.needsAmountReview)
        assertEquals(0.5f, result.parsedReceipt.confidence)
    }
}
