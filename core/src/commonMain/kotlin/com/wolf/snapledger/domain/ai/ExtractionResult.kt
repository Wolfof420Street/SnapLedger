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

/**
 * Validated receipt extraction outcome returned by [ReceiptExtractor].
 *
 * @property parsedReceipt Extracted merchant, amount, currency, date, and confidence.
 * @property category Suggested [ExpenseCategory].
 * @property sourceLabel Human-readable source name (e.g., `"Offline Parser"` or provider display name).
 * @property needsAmountReview Whether the user should verify the extracted amount before saving.
 */
data class ExtractionResult(
    val parsedReceipt: ParsedReceipt,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val sourceLabel: String,
    val needsAmountReview: Boolean,
)
