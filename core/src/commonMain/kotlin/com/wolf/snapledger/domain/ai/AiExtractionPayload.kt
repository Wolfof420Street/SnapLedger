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
import kotlinx.serialization.Serializable

/**
 * Structured JSON schema expected from AI receipt extraction providers.
 *
 * @property isReceipt Whether the submitted content is a valid receipt or payment confirmation.
 * @property merchant Extracted merchant or payee name.
 * @property amountCents Extracted total amount in 2-decimal minor units.
 * @property currency Three-letter uppercase ISO-4217 currency code.
 * @property category Suggested [ExpenseCategory] (defaults to [ExpenseCategory.OTHER]).
 * @property rawDateText Unparsed date substring from the receipt.
 * @property confidence Model self-reported confidence in `[0.0, 1.0]`.
 * @property rejectionReason Optional reason when [isReceipt] is `false`.
 */
@Serializable
data class AiExtractionPayload(
    val isReceipt: Boolean,
    val merchant: String? = null,
    val amountCents: Long? = null,
    val currency: String? = null,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val rawDateText: String? = null,
    val confidence: Float = 0f,
    val rejectionReason: String? = null,
)
